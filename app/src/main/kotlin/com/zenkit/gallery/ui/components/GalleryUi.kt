package com.zenkit.gallery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.gallery.data.MediaImageLoader
import com.zenkit.gallery.domain.MediaFormatter
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

/** 全局图片加载器。 */
val LocalImageLoader = staticCompositionLocalOf<MediaImageLoader> {
    error("LocalImageLoader 未提供")
}

/** 视频时长角标：黑色半透明胶囊 + 播放三角 + m:ss。 */
@Composable
fun VideoBadge(durationMs: Long, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(Color(0x8C000000), GalleryShapes.Badge)
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = GalleryIcons.Play,
            contentDescription = null,
            modifier = Modifier.size(9.dp),
            tint = Color.White,
        )
        if (durationMs > 0L) {
            Spacer(Modifier.width(3.dp))
            Text(
                text = MediaFormatter.formatDuration(durationMs),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

/** 缩略图左上角的已收藏小爱心。 */
@Composable
fun FavoriteMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .background(Color(0x59000000), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = GalleryIcons.HeartFilled,
            contentDescription = "已收藏",
            modifier = Modifier.size(13.dp),
            tint = Color.White,
        )
    }
}

/** 多选模式右上角的选择圈。 */
@Composable
fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    Box(
        modifier = modifier
            .size(22.dp)
            .background(if (selected) palette.accent else Color(0x4D000000), CircleShape)
            .then(
                if (selected) Modifier
                else Modifier.border(1.6.dp, Color.White, CircleShape),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = GalleryIcons.Check,
                contentDescription = "已选中",
                modifier = Modifier.size(14.dp),
                tint = palette.onAccent,
            )
        }
    }
}

/** 空状态：大图标 + 标题 + 说明。 */
@Composable
fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    Column(
        modifier = modifier.padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .background(palette.accentSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(38.dp),
                tint = palette.onAccentSoft,
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )
    }
}

/** 信息页的「标签 : 值」行。 */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            modifier = Modifier.width(78.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 胶囊筛选按钮。 */
@Composable
fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    Box(
        modifier = modifier
            .clip(GalleryShapes.Pill)
            .background(if (selected) palette.accent else palette.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.onAccent else palette.text,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

/** 顶栏圆形图标按钮（普通界面）。 */
@Composable
fun RoundIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    background: Color? = null,
) {
    val palette = LocalGalleryPalette.current
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(background ?: Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp),
            tint = tint ?: palette.text,
        )
    }
}

/** 居中的加载指示 + 文案。 */
@Composable
fun LoadingBlock(text: String, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.5.dp,
            color = palette.accent,
        )
        Spacer(Modifier.height(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.muted)
    }
}

/** 日期分组头。 */
@Composable
fun DayHeader(title: String, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = palette.text,
        modifier = modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp),
    )
}

/** 内容区底部留白（避免被导航栏遮挡）。 */
@Composable
fun BottomSpacer(modifier: Modifier = Modifier) {
    Spacer(modifier.height(16.dp))
}
