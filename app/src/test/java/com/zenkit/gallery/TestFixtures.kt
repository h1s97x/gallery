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
): MediaItem = MediaItem(
    id = id,
    isVideo = isVideo,
    displayName = name,
    mimeType = if (isVideo) "video/mp4" else "image/jpeg",
    dateAddedSec = dateAddedSec,
    dateModifiedSec = dateAddedSec,
    sizeBytes = 1024L * id,
    width = 4000,
    height = 3000,
    durationMs = durationMs,
    bucketId = bucketId,
    bucketName = bucketName,
    relativePath = "DCIM/$bucketName/",
    dateTakenMs = dateTakenMs,
)
