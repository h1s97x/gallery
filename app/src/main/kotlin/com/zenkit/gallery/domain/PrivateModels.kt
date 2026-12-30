package com.zenkit.gallery.domain

/** 私密图集里的一条记录（文件只在应用私有目录中加密保存）。 */
data class PrivateEntry(
    val id: String,
    val sourceId: Long,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val addedAtSec: Long,
)

/**
 * 私密图集存储抽象：只操作应用私有目录，使用 AES/GCM 加密保存；
 * 不向系统媒体库写回任何内容，移入私密图集后原始媒体需由系统删除弹窗移除。
 */
interface PrivateVault {
    suspend fun list(): List<PrivateEntry>

    /** 把媒体加密复制进私有目录，返回成功条目。 */
    suspend fun add(items: List<MediaItem>): List<PrivateEntry>

    /** 永久删除私密副本。 */
    suspend fun remove(entryIds: Set<String>)

    /**
     * 解密并写回系统媒体库（Pictures / Movies 下的 GalleryRestore 目录），
     * 成功写回的条目从私密图集移除；返回成功移出的条目 id。
     */
    suspend fun restore(entryIds: Set<String>): Set<String> = emptySet()

    /** 解密读取完整字节（图片展示用）。 */
    suspend fun readBytes(entry: PrivateEntry): ByteArray?

    /** 解密到缓存文件（视频播放用），失败返回 null。 */
    suspend fun exportForPlayback(entry: PrivateEntry): java.io.File?

    /** 解密到分享专用临时目录（供 FileProvider 授权给目标应用），失败返回 null。 */
    suspend fun exportForShare(entry: PrivateEntry): java.io.File? = exportForPlayback(entry)

    /** 清理播放缓存文件（不清理分享临时目录，避免打断正在进行的分享读取）。 */
    fun clearCache()

    /** 清理分享临时目录。 */
    fun clearShareCache() {}
}
