package com.zenkit.gallery.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 手写矢量图标（24dp 视口，1.9 描边 / 纯填充两种风格）。
 * 不依赖 material-icons 扩展包，保持依赖精简；着色统一走 Icon(tint = ...)。
 */
object GalleryIcons {

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun fillIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathBuilder = block,
            )
        }.build()

    private fun PathBuilder.heart() {
        moveTo(12f, 20f)
        curveTo(7f, 16.2f, 3.5f, 13f, 3.5f, 9f)
        curveTo(3.5f, 6.5f, 5.5f, 4.5f, 8f, 4.5f)
        curveTo(9.6f, 4.5f, 11.1f, 5.3f, 12f, 6.7f)
        curveTo(12.9f, 5.3f, 14.4f, 4.5f, 16f, 4.5f)
        curveTo(18.5f, 4.5f, 20.5f, 6.5f, 20.5f, 9f)
        curveTo(20.5f, 13f, 17f, 16.2f, 12f, 20f)
        close()
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back") {
            moveTo(15f, 5f)
            lineTo(8f, 12f)
            lineTo(15f, 19f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            moveTo(5f, 12.5f)
            lineTo(10f, 17.5f)
            lineTo(19f, 7f)
        }
    }

    /** 空心爱心（未收藏）。 */
    val Heart: ImageVector by lazy {
        strokeIcon("Heart") { heart() }
    }

    /** 实心爱心（已收藏）。 */
    val HeartFilled: ImageVector by lazy {
        fillIcon("HeartFilled") { heart() }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info") {
            moveTo(12f, 3f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 21f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 3f)
            close()
            moveTo(12f, 11f)
            lineTo(12f, 16.5f)
            moveTo(12f, 7.5f)
            lineTo(12f, 7.7f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(9f, 7f)
            lineTo(9f, 4.5f)
            lineTo(15f, 4.5f)
            lineTo(15f, 7f)
            moveTo(6f, 7f)
            lineTo(7f, 20f)
            lineTo(17f, 20f)
            lineTo(18f, 7f)
            moveTo(10f, 11f)
            lineTo(10f, 16.5f)
            moveTo(14f, 11f)
            lineTo(14f, 16.5f)
        }
    }

    val Play: ImageVector by lazy {
        fillIcon("Play") {
            moveTo(8f, 5f)
            lineTo(19f, 12f)
            lineTo(8f, 19f)
            close()
        }
    }

    val Pause: ImageVector by lazy {
        fillIcon("Pause") {
            moveTo(7f, 5f)
            lineTo(10.4f, 5f)
            lineTo(10.4f, 19f)
            lineTo(7f, 19f)
            close()
            moveTo(13.6f, 5f)
            lineTo(17f, 5f)
            lineTo(17f, 19f)
            lineTo(13.6f, 19f)
            close()
        }
    }

    /** 2×2 方格：网格密度入口。 */
    val Grid: ImageVector by lazy {
        strokeIcon("Grid") {
            moveTo(4f, 4f)
            lineTo(10.5f, 4f)
            lineTo(10.5f, 10.5f)
            lineTo(4f, 10.5f)
            close()
            moveTo(13.5f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 10.5f)
            lineTo(13.5f, 10.5f)
            close()
            moveTo(4f, 13.5f)
            lineTo(10.5f, 13.5f)
            lineTo(10.5f, 20f)
            lineTo(4f, 20f)
            close()
            moveTo(13.5f, 13.5f)
            lineTo(20f, 13.5f)
            lineTo(20f, 20f)
            lineTo(13.5f, 20f)
            close()
        }
    }

    /** 三条递减横线：排序入口。 */
    val Sort: ImageVector by lazy {
        strokeIcon("Sort") {
            moveTo(4f, 6.5f)
            lineTo(20f, 6.5f)
            moveTo(4f, 12f)
            lineTo(14.5f, 12f)
            moveTo(4f, 17.5f)
            lineTo(9f, 17.5f)
        }
    }

    /** 顺时针环形箭头：刷新。 */
    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            // 以 (12,12) 为圆心、半径 7.5 的 270° 圆弧，缺口留在右上
            moveTo(17.3f, 17.3f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.3f, 6.7f)
            // 箭头
            moveTo(13.6f, 6.2f)
            lineTo(17.3f, 6.7f)
            lineTo(17.0f, 10.4f)
        }
    }

    /** 扬声器 + 声波：视频声音已开启。 */
    val Volume: ImageVector by lazy {
        strokeIcon("Volume") {
            moveTo(4f, 9.5f)
            lineTo(7.5f, 9.5f)
            lineTo(11.5f, 6f)
            lineTo(11.5f, 18f)
            lineTo(7.5f, 14.5f)
            lineTo(4f, 14.5f)
            close()
            moveTo(14.8f, 9.2f)
            curveTo(15.9f, 10.4f, 15.9f, 13.6f, 14.8f, 14.8f)
            moveTo(17.4f, 6.8f)
            curveTo(19.6f, 9.6f, 19.6f, 14.4f, 17.4f, 17.2f)
        }
    }

    /** 扬声器 + 叉：视频已静音。 */
    val VolumeOff: ImageVector by lazy {
        strokeIcon("VolumeOff") {
            moveTo(4f, 9.5f)
            lineTo(7.5f, 9.5f)
            lineTo(11.5f, 6f)
            lineTo(11.5f, 18f)
            lineTo(7.5f, 14.5f)
            lineTo(4f, 14.5f)
            close()
            moveTo(15f, 9.5f)
            lineTo(19.5f, 14.5f)
            moveTo(19.5f, 9.5f)
            lineTo(15f, 14.5f)
        }
    }

    /** 双向循环箭头：视频循环播放。 */
    val Repeat: ImageVector by lazy {
        strokeIcon("Repeat") {
            moveTo(4f, 12f)
            lineTo(4f, 9.5f)
            curveTo(4f, 7.6f, 5.6f, 6f, 7.5f, 6f)
            lineTo(17f, 6f)
            moveTo(14.5f, 3.5f)
            lineTo(17f, 6f)
            lineTo(14.5f, 8.5f)
            moveTo(20f, 12f)
            lineTo(20f, 14.5f)
            curveTo(20f, 16.4f, 18.4f, 18f, 16.5f, 18f)
            lineTo(7f, 18f)
            moveTo(9.5f, 15.5f)
            lineTo(7f, 18f)
            lineTo(9.5f, 20.5f)
        }
    }

    /** 图片页签：圆角相框 + 山形 + 太阳。 */
    val PhotosTab: ImageVector by lazy {
        strokeIcon("PhotosTab") {
            moveTo(7f, 5f)
            lineTo(17f, 5f)
            curveTo(18.4f, 5f, 19.5f, 6.1f, 19.5f, 7.5f)
            lineTo(19.5f, 16.5f)
            curveTo(19.5f, 17.9f, 18.4f, 19f, 17f, 19f)
            lineTo(7f, 19f)
            curveTo(5.6f, 19f, 4.5f, 17.9f, 4.5f, 16.5f)
            lineTo(4.5f, 7.5f)
            curveTo(4.5f, 6.1f, 5.6f, 5f, 7f, 5f)
            close()
            moveTo(4.8f, 15.6f)
            lineTo(9.2f, 11.2f)
            lineTo(12.6f, 14.6f)
            lineTo(15f, 12.2f)
            lineTo(19.2f, 16.4f)
            // 小太阳
            moveTo(13.6f, 9f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.4f, 9f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 13.6f, 9f)
            close()
        }
    }

    /** 相册页签：叠放的两张卡片。 */
    val AlbumsTab: ImageVector by lazy {
        strokeIcon("AlbumsTab") {
            moveTo(8.5f, 4.5f)
            lineTo(17f, 4.5f)
            curveTo(18.1f, 4.5f, 19f, 5.4f, 19f, 6.5f)
            lineTo(19f, 14f)
            moveTo(7f, 7.5f)
            lineTo(13.5f, 7.5f)
            curveTo(14.6f, 7.5f, 15.5f, 8.4f, 15.5f, 9.5f)
            lineTo(15.5f, 17f)
            curveTo(15.5f, 18.1f, 14.6f, 19f, 13.5f, 19f)
            lineTo(7f, 19f)
            curveTo(5.9f, 19f, 5f, 18.1f, 5f, 17f)
            lineTo(5f, 9.5f)
            curveTo(5f, 8.4f, 5.9f, 7.5f, 7f, 7.5f)
            close()
        }
    }

    /** 横向三个圆点：更多菜单。 */
    val More: ImageVector by lazy {
        fillIcon("More") {
            moveTo(12f, 10.6f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 13.4f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 10.6f)
            close()
            moveTo(5.5f, 10.6f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.5f, 13.4f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.5f, 10.6f)
            close()
            moveTo(18.5f, 10.6f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.5f, 13.4f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.5f, 10.6f)
            close()
        }
    }

    /** 右尖括号：列表行进入箭头。 */
    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            moveTo(9.5f, 5.5f)
            lineTo(16f, 12f)
            lineTo(9.5f, 18.5f)
        }
    }

    /** 挂锁：私密图集。 */
    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            moveTo(6f, 11f)
            lineTo(18f, 11f)
            lineTo(18f, 19.5f)
            lineTo(6f, 19.5f)
            close()
            moveTo(8.5f, 11f)
            lineTo(8.5f, 8f)
            curveTo(8.5f, 6.1f, 10.1f, 4.5f, 12f, 4.5f)
            curveTo(13.9f, 4.5f, 15.5f, 6.1f, 15.5f, 8f)
            lineTo(15.5f, 11f)
        }
    }

    /** 带逆时针箭头的时钟：最近删除 / 恢复。 */
    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            moveTo(12f, 15f)
            lineTo(12f, 4f)
            moveTo(8f, 8f)
            lineTo(12f, 4f)
            lineTo(16f, 8f)
            moveTo(6f, 12f)
            lineTo(6f, 19f)
            lineTo(18f, 19f)
            lineTo(18f, 12f)
        }
    }

    val History: ImageVector by lazy {
        strokeIcon("History") {
            moveTo(5.5f, 12f)
            arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8.2f, 17.3f)
            moveTo(3.5f, 9.5f)
            lineTo(5.5f, 12f)
            lineTo(8f, 10f)
            moveTo(12f, 8.5f)
            lineTo(12f, 12f)
            lineTo(14.8f, 13.6f)
        }
    }

    /** 水滴形地图定位针。 */
    val Pin: ImageVector by lazy {
        strokeIcon("Pin") {
            moveTo(12f, 21f)
            curveTo(8f, 17f, 5.5f, 14f, 5.5f, 10.5f)
            curveTo(5.5f, 6.9f, 8.4f, 4f, 12f, 4f)
            curveTo(15.6f, 4f, 18.5f, 6.9f, 18.5f, 10.5f)
            curveTo(18.5f, 14f, 16f, 17f, 12f, 21f)
            close()
            moveTo(12f, 8.6f)
            arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 13f)
            arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 8.6f)
            close()
        }
    }

    /** 四角星：清理建议。 */
    val Clean: ImageVector by lazy {
        strokeIcon("Clean") {
            moveTo(11f, 4f)
            lineTo(12.8f, 9.2f)
            lineTo(18f, 11f)
            lineTo(12.8f, 12.8f)
            lineTo(11f, 18f)
            lineTo(9.2f, 12.8f)
            lineTo(4f, 11f)
            lineTo(9.2f, 9.2f)
            close()
            moveTo(18.5f, 15.5f)
            lineTo(19.4f, 17.6f)
            lineTo(21.5f, 18.5f)
            lineTo(19.4f, 19.4f)
            lineTo(18.5f, 21.5f)
            lineTo(17.6f, 19.4f)
            lineTo(15.5f, 18.5f)
            lineTo(17.6f, 17.6f)
            close()
        }
    }

    /** 同心圆：实况照片。 */
    val Live: ImageVector by lazy {
        strokeIcon("Live") {
            moveTo(12f, 3.5f)
            arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 20.5f)
            arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 3.5f)
            close()
            moveTo(12f, 8.2f)
            arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 15.8f)
            arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 8.2f)
            close()
            moveTo(12f, 11.2f)
            lineTo(12f, 12.8f)
        }
    }

    /** 宽幅矩形：全景。 */
    val Panorama: ImageVector by lazy {
        strokeIcon("Panorama") {
            moveTo(3f, 7f)
            lineTo(21f, 5.5f)
            lineTo(21f, 18.5f)
            lineTo(3f, 17f)
            close()
            moveTo(5f, 14.6f)
            lineTo(9f, 11f)
            lineTo(13f, 14f)
            lineTo(16.5f, 11.5f)
            lineTo(19.5f, 14.6f)
        }
    }

    /** 圆角框内播放：GIF / 动图。 */
    val Gif: ImageVector by lazy {
        strokeIcon("Gif") {
            moveTo(5f, 5.5f)
            lineTo(19f, 5.5f)
            curveTo(20.1f, 5.5f, 21f, 6.4f, 21f, 7.5f)
            lineTo(21f, 16.5f)
            curveTo(21f, 17.6f, 20.1f, 18.5f, 19f, 18.5f)
            lineTo(5f, 18.5f)
            curveTo(3.9f, 18.5f, 3f, 17.6f, 3f, 16.5f)
            lineTo(3f, 7.5f)
            curveTo(3f, 6.4f, 3.9f, 5.5f, 5f, 5.5f)
            close()
            moveTo(10f, 9.5f)
            lineTo(15f, 12f)
            lineTo(10f, 14.5f)
            close()
        }
    }

    /** 两条滑杆：调整置顶顺序。 */
    val Tune: ImageVector by lazy {
        strokeIcon("Tune") {
            moveTo(4f, 7.5f)
            lineTo(20f, 7.5f)
            moveTo(4f, 16.5f)
            lineTo(20f, 16.5f)
            moveTo(9f, 5.5f)
            lineTo(9f, 9.5f)
            moveTo(15f, 14.5f)
            lineTo(15f, 18.5f)
        }
    }

    /** 加号：新建相册。 */
    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            moveTo(12f, 5f)
            lineTo(12f, 19f)
            moveTo(5f, 12f)
            lineTo(19f, 12f)
        }
    }

    /** 铅笔：重命名。 */
    val Edit: ImageVector by lazy {
        strokeIcon("Edit") {
            moveTo(4.5f, 19.5f)
            lineTo(5.2f, 15.3f)
            lineTo(15.8f, 4.7f)
            lineTo(19.3f, 8.2f)
            lineTo(8.7f, 18.8f)
            close()
            moveTo(13.6f, 6.9f)
            lineTo(17.1f, 10.4f)
        }
    }

    /** 放大镜：本地搜索。 */
    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            moveTo(10.5f, 4.5f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.5f, 16.5f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.5f, 4.5f)
            close()
            moveTo(15f, 15f)
            lineTo(20f, 20f)
        }
    }

    /** 日历：按日期定位。 */
    val Calendar: ImageVector by lazy {
        strokeIcon("Calendar") {
            moveTo(4f, 6.5f)
            lineTo(20f, 6.5f)
            lineTo(20f, 19.5f)
            lineTo(4f, 19.5f)
            close()
            moveTo(4f, 10.5f)
            lineTo(20f, 10.5f)
            moveTo(8f, 4f)
            lineTo(8f, 8f)
            moveTo(16f, 4f)
            lineTo(16f, 8f)
            moveTo(8.5f, 14.5f)
            lineTo(8.7f, 14.5f)
            moveTo(12f, 14.5f)
            lineTo(12.2f, 14.5f)
            moveTo(15.5f, 14.5f)
            lineTo(15.7f, 14.5f)
        }
    }

    /** 文件夹：移动到相册。 */
    val Folder: ImageVector by lazy {
        strokeIcon("Folder") {
            moveTo(3.5f, 7f)
            curveTo(3.5f, 6.2f, 4.2f, 5.5f, 5f, 5.5f)
            lineTo(9.5f, 5.5f)
            lineTo(11.3f, 7.5f)
            lineTo(19f, 7.5f)
            curveTo(19.8f, 7.5f, 20.5f, 8.2f, 20.5f, 9f)
            lineTo(20.5f, 17f)
            curveTo(20.5f, 17.8f, 19.8f, 18.5f, 19f, 18.5f)
            lineTo(5f, 18.5f)
            curveTo(4.2f, 18.5f, 3.5f, 17.8f, 3.5f, 17f)
            close()
        }
    }
}
