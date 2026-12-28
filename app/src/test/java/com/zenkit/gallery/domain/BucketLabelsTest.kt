package com.zenkit.gallery.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class BucketLabelsTest {

    @Test
    fun mapsCommonEnglishFolderNames() {
        assertEquals("相机", BucketLabels.displayName("Camera"))
        assertEquals("相机", BucketLabels.displayName("DCIM"))
        assertEquals("截图", BucketLabels.displayName("Screenshots"))
        assertEquals("截图", BucketLabels.displayName("Screenshot_2026"))
        assertEquals("录屏", BucketLabels.displayName("ScreenRecorder"))
        assertEquals("录屏", BucketLabels.displayName("screen_record"))
        assertEquals("微信", BucketLabels.displayName("WeiXin"))
        assertEquals("微信", BucketLabels.displayName("MicroMsg"))
        assertEquals("图片", BucketLabels.displayName("Pictures"))
        assertEquals("视频", BucketLabels.displayName("Movies"))
        assertEquals("下载", BucketLabels.displayName("Download"))
        assertEquals("QQ", BucketLabels.displayName("QQ_Images"))
        assertEquals("Telegram", BucketLabels.displayName("Telegram"))
        assertEquals("抖音", BucketLabels.displayName("aweme"))
        assertEquals("哔哩哔哩", BucketLabels.displayName("bilibili"))
    }

    @Test
    fun keepsUnknownChineseNames() {
        assertEquals("我的收藏", BucketLabels.displayName("我的收藏"))
        assertEquals("Family", BucketLabels.displayName("Family"))
    }

    @Test
    fun blankFallsBackToOther() {
        assertEquals("其他", BucketLabels.displayName(""))
        assertEquals("其他", BucketLabels.displayName("   "))
    }

    @Test
    fun trimsWhitespaceAroundKnownNames() {
        assertEquals("相机", BucketLabels.displayName("  Camera  "))
    }
}
