package com.zenkit.gallery.domain

import java.io.InputStream
import java.io.OutputStream

/**
 * 从动态照片文件流中截取嵌入的视频字节（纯 Kotlin IO，可单测）。
 * 只复制 [MotionVideoRange] 指定长度，不会把整张原图读入内存。
 */
object MotionPhotoExtractor {

    private const val BUFFER_SIZE = 16 * 1024
    private const val SKIP_BUFFER_SIZE = 8 * 1024

    fun extract(
        input: InputStream,
        output: OutputStream,
        fileSize: Long,
        info: MotionPhotoInfo,
    ): Boolean {
        val range = MotionPhotoParser.videoRange(fileSize, info) ?: return false
        if (!skipFully(input, range.startOffset)) return false
        var remaining = range.length
        val buffer = ByteArray(BUFFER_SIZE)
        while (remaining > 0L) {
            val want = minOf(remaining, buffer.size.toLong()).toInt()
            val read = input.read(buffer, 0, want)
            if (read <= 0) return false
            output.write(buffer, 0, read)
            remaining -= read.toLong()
        }
        output.flush()
        return true
    }

    private fun skipFully(input: InputStream, count: Long): Boolean {
        var remaining = count
        var fallback: ByteArray? = null
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
                continue
            }
            // 部分输入流（如网络 / 管道流）不实现 skip，退化为逐块读取丢弃
            val buffer = fallback ?: ByteArray(SKIP_BUFFER_SIZE).also { fallback = it }
            val want = minOf(remaining, buffer.size.toLong()).toInt()
            val read = input.read(buffer, 0, want)
            if (read <= 0) return false
            remaining -= read.toLong()
        }
        return true
    }
}
