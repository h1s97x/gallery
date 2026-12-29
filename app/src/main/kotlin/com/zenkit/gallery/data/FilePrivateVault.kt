package com.zenkit.gallery.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.PrivateEntry
import com.zenkit.gallery.domain.PrivateVault
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 私密图集的本地实现：只在应用私有目录 filesDir/private_album/ 内读写，
 * 每个文件使用 AES-256-GCM 加密（12 字节随机 IV 前置），文件名为随机 UUID，
 * 不写入系统媒体库、不保留原始文件名。密钥保存在应用私有 SharedPreferences 中
 * （仅本应用可访问；root / 系统备份可能读到，详见文档中的风险说明）。
 */
class FilePrivateVault(
    context: Context,
    private val resolver: ContentResolver,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val clockSec: () -> Long = { System.currentTimeMillis() / 1000L },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : PrivateVault {

    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }
    private val cacheDir = File(appContext.cacheDir, CACHE_DIR_NAME)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    private val keyBytes: ByteArray by lazy {
        val stored = prefs.getString(KEY_SECRET, null)
        if (stored != null) {
            runCatching { Base64.decode(stored, Base64.NO_WRAP) }.getOrNull()
                ?.takeIf { it.size == KEY_BYTES }
                ?: generateKey()
        } else {
            generateKey()
        }
    }

    private fun generateKey(): ByteArray {
        val bytes = ByteArray(KEY_BYTES)
        SecureRandom().nextBytes(bytes)
        prefs.edit().putString(KEY_SECRET, Base64.encodeToString(bytes, Base64.NO_WRAP)).apply()
        return bytes
    }

    override suspend fun list(): List<PrivateEntry> = withContext(io) {
        mutex.withLock {
            loadEntries().map { it.entry }.sortedByDescending { it.addedAtSec }
        }
    }

    override suspend fun add(items: List<MediaItem>): List<PrivateEntry> = withContext(io) {
        mutex.withLock {
            val created = ArrayList<PrivateEntry>()
            val entries = loadEntries().toMutableList()
            val now = clockSec()
            for (item in items) {
                val id = UUID.randomUUID().toString()
                val target = File(dir, "$id.enc")
                val ok = runCatching {
                    val plain = resolver.openInputStream(Uri.parse(item.contentUri))?.use { it.readBytes() } ?: return@runCatching false
                    target.writeBytes(encrypt(plain))
                    true
                }.getOrDefault(false)
                if (!ok) {
                    target.delete()
                    continue
                }
                val entry = PrivateEntry(
                    id = id,
                    sourceId = item.id,
                    displayName = item.displayName,
                    mimeType = item.mimeType,
                    isVideo = item.isVideo,
                    width = item.width,
                    height = item.height,
                    durationMs = item.durationMs,
                    sizeBytes = item.sizeBytes,
                    addedAtSec = now,
                )
                entries += StoredPrivate(entry, target.name)
                created += entry
            }
            if (created.isNotEmpty()) saveEntries(entries)
            created
        }
    }

    override suspend fun remove(entryIds: Set<String>) {
        if (entryIds.isEmpty()) return
        withContext(io) {
            mutex.withLock {
                val entries = loadEntries()
                entries.filter { it.entry.id in entryIds }.forEach { stored ->
                    runCatching { File(dir, stored.fileName).delete() }
                    runCatching { File(cacheDir, stored.entry.id).delete() }
                }
                saveEntries(entries.filterNot { it.entry.id in entryIds })
            }
        }
    }

    override suspend fun restore(entryIds: Set<String>): Set<String> {
        if (entryIds.isEmpty()) return emptySet()
        return withContext(io) {
            mutex.withLock {
                val entries = loadEntries()
                val restored = LinkedHashSet<String>()
                for (stored in entries) {
                    if (stored.entry.id !in entryIds) continue
                    val ok = runCatching { restoreToMediaStore(stored) }.getOrDefault(false)
                    if (ok) restored += stored.entry.id
                }
                if (restored.isNotEmpty()) {
                    saveEntries(entries.filterNot { it.entry.id in restored })
                    entries.filter { it.entry.id in restored }.forEach { stored ->
                        runCatching { File(dir, stored.fileName).delete() }
                        runCatching { File(cacheDir, stored.entry.id).delete() }
                    }
                }
                restored
            }
        }
    }

    private fun restoreToMediaStore(stored: StoredPrivate): Boolean {
        val entry = stored.entry
        val source = File(dir, stored.fileName)
        if (!source.exists() || source.length() <= IV_BYTES) return false
        val plain = decrypt(source.readBytes())
        val collection = if (entry.isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val name = entry.displayName.ifBlank { "restored_${entry.id}" }
        val mime = entry.mimeType.ifBlank { if (entry.isVideo) "video/mp4" else "image/jpeg" }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (sdkInt >= 29) {
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    if (entry.isVideo) "Movies/GalleryRestore/" else "Pictures/GalleryRestore/",
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri: Uri = resolver.insert(collection, values) ?: return false
        return try {
            resolver.openOutputStream(uri)?.use { it.write(plain) } ?: throw IllegalStateException("无法写入媒体库")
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

    override suspend fun readBytes(entry: PrivateEntry): ByteArray? = withContext(io) {
        val stored = mutex.withLock { loadEntries().firstOrNull { it.entry.id == entry.id } } ?: return@withContext null
        val file = File(dir, stored.fileName)
        if (!file.exists()) return@withContext null
        runCatching { decrypt(file.readBytes()) }.getOrNull()
    }

    override suspend fun exportForPlayback(entry: PrivateEntry): File? = withContext(io) {
        val bytes = readBytes(entry) ?: return@withContext null
        runCatching {
            cacheDir.mkdirs()
            val target = File(cacheDir, entry.id)
            target.writeBytes(bytes)
            target
        }.getOrNull()
    }

    override fun clearCache() {
        runCatching { cacheDir.listFiles()?.forEach { it.delete() } }
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val iv = ByteArray(IV_BYTES)
        SecureRandom().nextBytes(iv)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
        val encrypted = cipher.doFinal(plain)
        return iv + encrypted
    }

    private fun decrypt(data: ByteArray): ByteArray {
        if (data.size <= IV_BYTES) throw IllegalArgumentException("密文损坏")
        val iv = data.copyOfRange(0, IV_BYTES)
        val body = data.copyOfRange(IV_BYTES, data.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(body)
    }

    private fun loadEntries(): List<StoredPrivate> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank()) continue
                    add(
                        StoredPrivate(
                            entry = PrivateEntry(
                                id = id,
                                sourceId = obj.optLong("sourceId"),
                                displayName = obj.optString("displayName"),
                                mimeType = obj.optString("mimeType"),
                                isVideo = obj.optBoolean("isVideo"),
                                width = obj.optInt("width"),
                                height = obj.optInt("height"),
                                durationMs = obj.optLong("durationMs"),
                                sizeBytes = obj.optLong("sizeBytes"),
                                addedAtSec = obj.optLong("addedAtSec"),
                            ),
                            fileName = obj.optString("fileName").ifBlank { "$id.enc" },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveEntries(entries: List<StoredPrivate>) {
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
                    .put("addedAtSec", e.addedAtSec)
                    .put("fileName", stored.fileName),
            )
        }
        prefs.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    private data class StoredPrivate(val entry: PrivateEntry, val fileName: String)

    companion object {
        const val DIR_NAME = "private_album"
        const val CACHE_DIR_NAME = "private_playback"
        const val PREFS_NAME = "gallery_private_vault"
        const val KEY_ENTRIES = "entries"
        const val KEY_SECRET = "vault_key"
        private const val KEY_BYTES = 32
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
