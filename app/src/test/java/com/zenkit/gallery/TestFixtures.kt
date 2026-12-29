package com.zenkit.gallery

import com.zenkit.gallery.domain.MediaItem

/** 测试共用的媒体条目工厂。 */
fun sampleItem(
    id: Long,
    isVideo: Boolean = false,
    dateAddedSec: Long = 1_700_000_000L + id,
    bucketId: Long = 100L,
    bucketName: String = "Camera",
    durationMs: Long = if (isVideo) 65_000L else 0L,
    name: String = if (isVideo) "VID_$id.mp4" else "IMG_$id.jpg",
    dateTakenMs: Long = 0L,
    mimeType: String = if (isVideo) "video/mp4" else "image/jpeg",
    sizeBytes: Long = 1024L * id,
    width: Int = 4000,
    height: Int = 3000,
    relativePath: String = "DCIM/$bucketName/",
    isMotionPhoto: Boolean = false,
): MediaItem = MediaItem(
    id = id,
    isVideo = isVideo,
    displayName = name,
    mimeType = mimeType,
    dateAddedSec = dateAddedSec,
    dateModifiedSec = dateAddedSec,
    sizeBytes = sizeBytes,
    width = width,
    height = height,
    durationMs = durationMs,
    bucketId = bucketId,
    bucketName = bucketName,
    relativePath = relativePath,
    dateTakenMs = dateTakenMs,
    isMotionPhoto = isMotionPhoto,
)
