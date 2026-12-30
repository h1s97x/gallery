package com.zenkit.gallery.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.TrashEntry
import com.zenkit.gallery.domain.TrashPolicy
import com.zenkit.gallery.domain.TrashStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * 最近删除的本地实现：
 * 1. 系统删除弹窗确认前，先把文件复制到应用私有目录 filesDir/trash/（不改动原文件）；
 * 2. 用户在系统弹窗点取消时 discard 刚建的副本，点确认后保留副本 30 天；
 * 3. 恢复时优先写回原 relativePath 目录（API 29+），失败或缺失时回退到 GalleryRestore，
 *    并尽量还原原始拍摄/入库/修改时间；
 * 4. 永久删除或超过 30 天后清理副本。
 * 索引以 JSON 保存在应用私有 SharedPreferences 中，不依赖网络与第三方库。
 */
class FileTrashStore(
    context: Context,
    private val resolver: ContentResolver,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val clockSec: () -> Long = { System.currentTimeMillis() / 1000L },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : TrashStore {

    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    override suspend fun snapshot(items: List<MediaItem>): List<String> = withContext(io) {
        mutex.withLock {
            val created = ArrayList<String>()
            val entries = loadEntries().toMutableList()
            val now = clockSec()
            for (item in items) {
                val id = UUID.randomUUID().toString()
                val file = File(dir, "$id.bin")
                val ok = runCatching {
                    resolver.openInputStream(Uri.parse(item.contentUri))?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                        true
                    } ?: false
                }.getOrDefault(false)
                if (!ok) {
                    file.delete()
                    continue
                }
                val copiedBytes = file.length().takeIf { it > 0L } ?: item.sizeBytes
                entries += StoredTrash(
                    entry = TrashEntry(
                        id = id,
                        sourceId = item.id,
                        displayName = item.displayName,
                        mimeType = item.mimeType,
                        isVideo = item.isVideo,
                        width = item.width,
                        height = item.height,
                        durationMs = item.durationMs,
                        sizeBytes = copiedBytes,
                        deletedAtSec = now,
                        relativePath = item.relativePath,
                        dateTakenMs = item.dateTakenMs,
                        dateAddedSec = item.dateAddedSec,
                        dateModifiedSec = item.dateModifiedSec,
                    ),
                    fileName = file.name,
                )
                created += id
            }
            if (created.isNotEmpty()) saveEntries(entries)
            created
        }
    }

    override suspend fun discard(entryIds: List<String>) {
        if (entryIds.isEmpty()) return
        withContext(io) {
            mutex.withLock {
                val entries = loadEntries().filterNot { it.entry.id in entryIds }
                saveEntries(entries)
                entryIds.forEach { id -> runCatching { File(dir, "$id.bin").delete() } }
            }
        }
    }

    override suspend fun list(): List<TrashEntry> = withContext(io) {
        mutex.withLock {
            val now = clockSec()
            val (expired, alive) = loadEntries().partition { now - it.entry.deletedAtSec > RETENTION_SEC }
            if (expired.isNotEmpty()) {
                expired.forEach { runCatching { File(dir, it.fileName).delete() } }
                saveEntries(alive)
            }
            alive.map { it.entry }.sortedByDescending { it.deletedAtSec }
        }
    }

    override suspend fun delete(entryIds: Set<String>) {
        if (entryIds.isEmpty()) return
        withContext(io) {
            mutex.withLock {
                val entries = loadEntries()
                entries.filter { it.entry.id in entryIds }.forEach { runCatching { File(dir, it.fileName).delete() } }
                saveEntries(entries.filterNot { it.entry.id in entryIds })
            }
        }
    }

    override suspend fun restore(entryIds: Set<String>): Set<String> = withContext(io) {
        mutex.withLock {
            val entries = loadEntries()
            val restored = LinkedHashSet<String>()
            val takenByTarget = HashMap<String, MutableSet<String>>()
            for (stored in entries) {
                if (stored.entry.id !in entryIds) continue
                val entry = stored.entry
                val collection = if (entry.isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val preferred = TrashPolicy.restoreRelativePath(entry.relativePath, entry.isVideo, sdkInt)
                val fallback = TrashPolicy.fallbackRelativePath(entry.isVideo)
                val ok = runCatching {
                    restoreAttempt(stored, collection, preferred, takenByTarget) ||
                        (preferred != fallback && restoreAttempt(stored, collection, fallback, takenByTarget))
                }.getOrDefault(false)
                if (ok) restored += entry.id
            }
            if (restored.isNotEmpty()) {
                val remaining = entries.filterNot { it.entry.id in restored }
                saveEntries(remaining)
                entries.filter { it.entry.id in restored }.forEach { runCatching { File(dir, it.fileName).delete() } }
            }
            restored
        }
    }

    private fun restoreAttempt(
        stored: StoredTrash,
        collection: Uri,
        relativePath: String,
        takenByTarget: MutableMap<String, MutableSet<String>>,
    ): Boolean {
        val key = "$collection:$relativePath"
        val taken = takenByTarget.getOrPut(key) {
            existingDisplayNames(collection, relativePath)
        }
        val ok = restoreToMediaStore(stored, collection, relativePath, taken)
        if (ok) {
            val entry = stored.entry
            taken += TrashPolicy.uniqueRestoreName(entry, taken)
        }
        return ok
    }

    private fun existingDisplayNames(collection: Uri, relativePath: String): MutableSet<String> {
        val names = HashSet<String>()
        if (sdkInt < 29) return names
        runCatching {
            resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
                arrayOf(relativePath),
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    cursor.getString(0)?.let { names += it }
                }
            }
        }
        return names
    }

    private fun restoreToMediaStore(
        stored: StoredTrash,
        collection: Uri,
        relativePath: String,
        taken: MutableSet<String>,
    ): Boolean {
        val entry = stored.entry
        val file = File(dir, stored.fileName)
        if (!file.exists() || file.length() <= 0L) return false
        val name = TrashPolicy.uniqueRestoreName(entry, taken)
        val mime = entry.mimeType.ifBlank { if (entry.isVideo) "video/mp4" else "image/jpeg" }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (entry.dateTakenMs > 0L) {
                put(
                    if (entry.isVideo) MediaStore.Video.VideoColumns.DATE_TAKEN else MediaStore.Images.ImageColumns.DATE_TAKEN,
                    entry.dateTakenMs,
                )
            }
            if (entry.dateAddedSec > 0L) put(MediaStore.MediaColumns.DATE_ADDED, entry.dateAddedSec)
            if (entry.dateModifiedSec > 0L) put(MediaStore.MediaColumns.DATE_MODIFIED, entry.dateModifiedSec)
            if (sdkInt >= 29) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri: Uri = resolver.insert(collection, values) ?: return false
        return try {
            resolver.openOutputStream(uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("无法写入媒体库")
            if (sdkInt >= 29) {
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            true
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    }

    private fun loadEntries(): List<StoredTrash> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank()) continue
                    add(
                        StoredTrash(
                            entry = TrashEntry(
                                id = id,
                                sourceId = obj.optLong("sourceId"),
                                displayName = obj.optString("displayName"),
                                mimeType = obj.optString("mimeType"),
                                isVideo = obj.optBoolean("isVideo"),
                                width = obj.optInt("width"),
                                height = obj.optInt("height"),
                                durationMs = obj.optLong("durationMs"),
                                sizeBytes = obj.optLong("sizeBytes"),
                                deletedAtSec = obj.optLong("deletedAtSec"),
                                relativePath = obj.optString("relativePath"),
                                dateTakenMs = obj.optLong("dateTakenMs"),
                                dateAddedSec = obj.optLong("dateAddedSec"),
                                dateModifiedSec = obj.optLong("dateModifiedSec"),
                            ),
                            fileName = obj.optString("fileName").ifBlank { "$id.bin" },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveEntries(entries: List<StoredTrash>) {
        val array = JSONArray()
        entries.forEach { stored ->
            val e = stored.entry
            array.put(
                JSONObject()
                    .put("id", e.id)
                    .put("sourceId", e.sourceId)
                    .put("displayName", e.displayName)
                    .put("mimeType", e.mimeType)
                    .put("isVideo", e.isVideo)
                    .put("width", e.width)
                    .put("height", e.height)
                    .put("durationMs", e.durationMs)
                    .put("sizeBytes", e.sizeBytes)
                    .put("deletedAtSec", e.deletedAtSec)
                    .put("relativePath", e.relativePath)
                    .put("dateTakenMs", e.dateTakenMs)
                    .put("dateAddedSec", e.dateAddedSec)
                    .put("dateModifiedSec", e.dateModifiedSec)
                    .put("fileName", stored.fileName),
            )
        }
        prefs.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    private data class StoredTrash(val entry: TrashEntry, val fileName: String)

    companion object {
        const val DIR_NAME = "trash"
        const val PREFS_NAME = "gallery_trash_index"
        const val KEY_ENTRIES = "entries"
        const val RETENTION_SEC = 30L * 24L * 60L * 60L
    }
}
