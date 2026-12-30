package com.zenkit.gallery.domain

/** 最近删除里的一条记录（原文件已由系统删除，这里保留应用私有目录中的副本）。 */
data class TrashEntry(
    val id: String,
    val sourceId: Long,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val deletedAtSec: Long,
    val relativePath: String,
    /** 原媒体拍摄时间（毫秒），未知时为 0。 */
    val dateTakenMs: Long = 0L,
    /** 原媒体入库时间（秒），未知时为 0。 */
    val dateAddedSec: Long = 0L,
    /** 原媒体修改时间（秒），未知时为 0。 */
    val dateModifiedSec: Long = 0L,
)

/**
 * 最近删除存储抽象：系统确认删除前把文件复制到应用私有目录；确认后保留，
 * 取消时回滚。30 天后过期自动清理，恢复时通过 MediaStore 写回媒体库。
 */
interface TrashStore {
    /** 删除前为这些媒体创建副本，返回新建条目的 id（失败时对应项不包含在结果里）。 */
    suspend fun snapshot(items: List<MediaItem>): List<String>

    /** 用户取消系统删除弹窗时丢弃刚创建的副本。 */
    suspend fun discard(entryIds: List<String>)

    /** 列出未过期的最近删除条目（顺带清理过期条目）。 */
    suspend fun list(): List<TrashEntry>

    /** 永久删除副本。 */
    suspend fun delete(entryIds: Set<String>)

    /** 尝试把副本恢复到媒体库，返回恢复成功的条目 id。 */
    suspend fun restore(entryIds: Set<String>): Set<String>
}
