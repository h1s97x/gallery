package com.zenkit.gallery.domain

import com.zenkit.gallery.sampleItem
import kotlin.test.Test
import kotlin.test.assertEquals

class CleanupAdvisorTest {

    @Test
    fun bigFilesSortedBySizeAndThreshold() {
        val big = sampleItem(1, sizeBytes = 30L * 1024 * 1024, name = "big1.mp4", isVideo = true)
        val bigger = sampleItem(2, sizeBytes = 50L * 1024 * 1024, name = "big2.mp4", isVideo = true)
        val edge = sampleItem(3, sizeBytes = CleanupAdvisor.BIG_FILE_BYTES, name = "edge.jpg")
        val small = sampleItem(4, sizeBytes = 1024L, name = "small.jpg")
        val result = CleanupAdvisor.analyze(listOf(big, bigger, edge, small))
        assertEquals(listOf(2L, 1L, 3L), result.bigFiles.map { it.id })
        assertEquals(50L * 1024 * 1024 + 30L * 1024 * 1024 + CleanupAdvisor.BIG_FILE_BYTES, result.bigFileBytes)
    }

    @Test
    fun duplicatesKeepNewestAndSkipZeroSize() {
        val old = sampleItem(1, sizeBytes = 5000L, dateAddedSec = 100L)
        val new = sampleItem(2, sizeBytes = 5000L, dateAddedSec = 300L)
        val mid = sampleItem(3, sizeBytes = 5000L, dateAddedSec = 200L)
        val diffRes = sampleItem(4, sizeBytes = 5000L, width = 1000, height = 1000)
        val zeroA = sampleItem(5, sizeBytes = 0L)
        val zeroB = sampleItem(6, sizeBytes = 0L)
        val result = CleanupAdvisor.analyze(listOf(old, new, mid, diffRes, zeroA, zeroB))
        assertEquals(1, result.duplicateGroups.size)
        val group = result.duplicateGroups.first()
        assertEquals(listOf(2L, 3L, 1L), group.items.map { it.id })
        assertEquals(listOf(3L, 1L), group.removable.map { it.id })
        assertEquals(10_000L, group.reclaimableBytes)
        assertEquals(10_000L, result.duplicateReclaimableBytes)
        assertEquals(listOf(3L, 1L), result.duplicateRemovable.map { it.id })
    }

    @Test
    fun videoDuplicatesIncludeDurationSeconds() {
        val a = sampleItem(1, isVideo = true, sizeBytes = 9000L, durationMs = 5000L, dateAddedSec = 10L)
        val b = sampleItem(2, isVideo = true, sizeBytes = 9000L, durationMs = 5100L, dateAddedSec = 20L) // 同秒
        val c = sampleItem(3, isVideo = true, sizeBytes = 9000L, durationMs = 9000L, dateAddedSec = 30L)
        val result = CleanupAdvisor.analyze(listOf(a, b, c))
        assertEquals(1, result.duplicateGroups.size)
        assertEquals(listOf(2L, 1L), result.duplicateGroups.first().items.map { it.id })
    }

    @Test
    fun screenshotsAndEmptyInput() {
        val shot = sampleItem(1, bucketName = "Screenshots", sizeBytes = 1000L)
        val normal = sampleItem(2, bucketName = "Camera", sizeBytes = 2000L)
        val result = CleanupAdvisor.analyze(listOf(shot, normal))
        assertEquals(listOf(1L), result.screenshots.map { it.id })
        assertEquals(1000L, result.screenshotBytes)
        assertEquals(CleanupSuggestions(), CleanupAdvisor.analyze(emptyList()))
    }

    @Test
    fun videoAndImageWithSameSizeAreNotDuplicates() {
        val image = sampleItem(1, sizeBytes = 4096L, width = 100, height = 100)
        val video = sampleItem(2, isVideo = true, sizeBytes = 4096L, width = 100, height = 100, durationMs = 0L)
        val result = CleanupAdvisor.analyze(listOf(image, video))
        assertEquals(emptyList(), result.duplicateGroups)
        assertEquals(0L, result.duplicateReclaimableBytes)
    }

    @Test
    fun duplicateGroupsSortByReclaimableBytesDescending() {
        val a1 = sampleItem(1, sizeBytes = 3000L, dateAddedSec = 10L)
        val a2 = sampleItem(2, sizeBytes = 3000L, dateAddedSec = 20L)
        val a3 = sampleItem(3, sizeBytes = 3000L, dateAddedSec = 30L)
        val b1 = sampleItem(4, sizeBytes = 10000L, dateAddedSec = 40L)
        val b2 = sampleItem(5, sizeBytes = 10000L, dateAddedSec = 50L)
        val result = CleanupAdvisor.analyze(listOf(a1, a2, a3, b1, b2))
        assertEquals(2, result.duplicateGroups.size)
        assertEquals(10_000L, result.duplicateGroups.first().reclaimableBytes, "单份 10MB 的重复组排在 2 份 3KB 前")
        assertEquals(listOf(4L), result.duplicateGroups.first().removable.map { it.id })
        assertEquals(16_000L, result.duplicateReclaimableBytes)
        assertEquals(listOf(4L, 2L, 1L), result.duplicateRemovable.map { it.id })
    }

    @Test
    fun sha256GroupsOnlySameSizeAndSameContent() {
        val a1 = sampleItem(1, sizeBytes = 5000L, dateAddedSec = 10L)
        val a2 = sampleItem(2, sizeBytes = 5000L, dateAddedSec = 20L)
        val other = sampleItem(3, sizeBytes = 5000L, dateAddedSec = 30L)
        val b1 = sampleItem(4, sizeBytes = 9000L, dateAddedSec = 40L)
        val b2 = sampleItem(5, sizeBytes = 9000L, dateAddedSec = 50L)
        val fingerprints = mapOf(
            1L to MediaFingerprint(sha256 = "hash-a"),
            2L to MediaFingerprint(sha256 = "hash-a"),
            3L to MediaFingerprint(sha256 = "hash-b"),
            4L to MediaFingerprint(sha256 = "hash-b"),
            5L to MediaFingerprint(sha256 = "hash-b"),
        )
        val result = CleanupAdvisor.analyze(listOf(a1, a2, other, b1, b2), fingerprints)
        assertEquals(2, result.duplicateGroups.size)
        val groupA = result.duplicateGroups.first { it.items.any { it.id == 1L } }
        assertEquals(listOf(2L, 1L), groupA.items.map { it.id })
        assertEquals(listOf(1L), groupA.removable.map { it.id })
        val groupB = result.duplicateGroups.first { it.items.any { it.id == 4L } }
        assertEquals(listOf(5L, 4L), groupB.items.map { it.id })
    }

    @Test
    fun missingFingerprintsAreSkippedInsteadOfFallingBackToMetadata() {
        val a = sampleItem(1, sizeBytes = 5000L)
        val b = sampleItem(2, sizeBytes = 5000L)
        val partial = CleanupAdvisor.analyze(
            listOf(a, b),
            mapOf(1L to MediaFingerprint(sha256 = "hash-a")),
        )
        assertEquals(emptyList(), partial.duplicateGroups)
        val blank = CleanupAdvisor.analyze(
            listOf(a, b),
            mapOf(1L to MediaFingerprint(sha256 = " "), 2L to MediaFingerprint(sha256 = "hash-b")),
        )
        assertEquals(emptyList(), blank.duplicateGroups)
    }

    @Test
    fun similarPhotosClusterAndKeepHighestResolution() {
        val small = sampleItem(1, width = 100, height = 100, sizeBytes = 1000L, dateAddedSec = 400L)
        val medium = sampleItem(2, width = 800, height = 600, sizeBytes = 2000L, dateAddedSec = 300L)
        val best = sampleItem(3, width = 1200, height = 900, sizeBytes = 1500L, dateAddedSec = 100L)
        val far = sampleItem(4, width = 4000, height = 3000, sizeBytes = 3000L, dateAddedSec = 500L)
        val video = sampleItem(5, isVideo = true, width = 4000, height = 3000, sizeBytes = 4000L)
        val fingerprints = mapOf(
            1L to MediaFingerprint(perceptualHash = 0L),
            2L to MediaFingerprint(perceptualHash = 0b11L),
            3L to MediaFingerprint(perceptualHash = 0b1111L),
            4L to MediaFingerprint(perceptualHash = 0xFFFFL),
            5L to MediaFingerprint(perceptualHash = 0L),
        )
        val result = CleanupAdvisor.analyze(listOf(small, medium, best, far, video), fingerprints)
        assertEquals(emptyList(), result.duplicateGroups)
        assertEquals(1, result.similarGroups.size)
        val group = result.similarGroups.first()
        assertEquals(listOf(3L, 2L, 1L), group.items.map { it.id })
        assertEquals(listOf(2L, 1L), group.removable.map { it.id })
        assertEquals(3000L, group.reclaimableBytes)
        assertEquals(3000L, result.similarReclaimableBytes)
        assertEquals(listOf(2L, 1L), result.similarRemovable.map { it.id })
    }

    @Test
    fun similarPhotosExcludeExactDuplicates() {
        val a = sampleItem(1, sizeBytes = 5000L, dateAddedSec = 20L)
        val b = sampleItem(2, sizeBytes = 5000L, dateAddedSec = 10L)
        val fingerprints = mapOf(
            1L to MediaFingerprint(sha256 = "same", perceptualHash = 0L),
            2L to MediaFingerprint(sha256 = "same", perceptualHash = 0L),
        )
        val result = CleanupAdvisor.analyze(listOf(a, b), fingerprints)
        assertEquals(1, result.duplicateGroups.size)
        assertEquals(listOf(2L), result.duplicateRemovable.map { it.id })
        assertEquals(emptyList(), result.similarGroups)
    }

    @Test
    fun similarityThresholdControlsClusteringAndUnionIsTransitive() {
        val a = sampleItem(1, width = 300, height = 200, sizeBytes = 1000L)
        val b = sampleItem(2, width = 200, height = 200, sizeBytes = 1000L)
        val c = sampleItem(3, width = 100, height = 100, sizeBytes = 1000L)
        val fingerprints = mapOf(
            1L to MediaFingerprint(perceptualHash = 0L),
            2L to MediaFingerprint(perceptualHash = 0b1111L),
            3L to MediaFingerprint(perceptualHash = 0b1111_1111L),
        )
        val items = listOf(a, b, c)
        assertEquals(emptyList(), CleanupAdvisor.analyze(items, fingerprints, similarityThreshold = 3).similarGroups)
        val grouped = CleanupAdvisor.analyze(items, fingerprints, similarityThreshold = 4)
        assertEquals(1, grouped.similarGroups.size)
        assertEquals(listOf(1L, 2L, 3L), grouped.similarGroups.first().items.map { it.id })
        assertEquals(emptyList(), CleanupAdvisor.analyze(items, fingerprints, similarityThreshold = -1).similarGroups)
    }
}
