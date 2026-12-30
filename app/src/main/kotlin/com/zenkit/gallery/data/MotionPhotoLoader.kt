package com.zenkit.gallery.data

import android.content.Context
import android.net.Uri
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.MotionPhotoExtractor
import com.zenkit.gallery.domain.MotionPhotoInfo
import com.zenkit.gallery.domain.MotionPhotoParser
import java.io.File

/**
 * 动态照片嵌入视频的缓存提取器：
 * 按需把原文件尾部的 MP4 字节复制到 cacheDir，供 VideoView 播放；失败或信息不全时返回 null。
 */
object MotionPhotoLoader {

    fun ensureVideoFile(context: Context, item: MediaItem): File? {
        if (!item.isMotionPhoto) return null
        val info = MotionPhotoInfo(
            isMotionPhoto = true,
            videoOffsetFromEnd = item.motionVideoOffset,
            videoLength = item.motionVideoLength,
        )
        val range = MotionPhotoParser.videoRange(item.sizeBytes, info) ?: return null
        val target = File(context.cacheDir, "motion_${item.id}_${range.startOffset}_${range.length}.mp4")
        if (target.exists() && target.length() == range.length) return target
        val temp = File(context.cacheDir, "${target.name}.tmp")
        val copied = runCatching {
            val input = context.contentResolver.openInputStream(Uri.parse(item.contentUri))
                ?: return@runCatching false
            input.use { source ->
                temp.outputStream().use { sink ->
                    MotionPhotoExtractor.extract(source, sink, item.sizeBytes, info)
                }
            }
        }.getOrDefault(false)
        if (!copied || temp.length() != range.length) {
            temp.delete()
            return null
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            return null
        }
        return target
    }
}
