package com.zenkit.gallery.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.gallery.data.MediaImageLoader
import com.zenkit.gallery.domain.MediaFormatter
import com.zenkit.gallery.ui.theme.GalleryMotion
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
            .background(Color(0x99000000), GalleryShapes.Badge)
            .padding(horizontal = 6.dp, vertical = 2.5.dp),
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

/** 类型角标：黑色半透明胶囊 + 短文字（GIF / 实况）。 */
@Composable
fun TypeBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .background(Color(0x99000000), GalleryShapes.Badge)
            .padding(horizontal = 6.dp, vertical = 2.5.dp),
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
    )
}

/** 缩略图左上角的已收藏小爱心。 */
@Composable
fun FavoriteMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .background(Color(0x66000000), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = GalleryIcons.HeartFilled,
            contentDescription = "已收藏",
            modifier = Modifier.size(12.dp),
            tint = Color(0xFFFF6B81),
        )
    }
}

/** 多选模式右上角的选择圈：选中时橙色填充 + 对勾弹入，取消时回弹变回白边空圈。 */
@Composable
fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    val background by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) palette.accent else Color(0x59000000),
        animationSpec = GalleryMotion.mediumTween(),
        label = "markBackground",
    )
    val ringColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) Color.Transparent else Color.White,
        animationSpec = GalleryMotion.fastTween(),
        label = "markRing",
    )
    val pop by animateFloatAsState(
        targetValue = if (selected) 1f else 0.86f,
        animationSpec = GalleryMotion.BounceSpring,
        label = "markPop",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.3f,
        animationSpec = GalleryMotion.BounceSpring,
        label = "checkScale",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = GalleryMotion.fastTween(),
        label = "checkAlpha",
    )
    Box(
        modifier = modifier
            .size(24.dp)
            .graphicsLayer {
                scaleX = pop
                scaleY = pop
            }
            .background(background, CircleShape)
            .border(1.8.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = GalleryIcons.Check,
            contentDescription = if (selected) "已选中" else null,
            modifier = Modifier
                .size(14.dp)
                .graphicsLayer {
                    scaleX = checkScale
                    scaleY = checkScale
                    alpha = checkAlpha
                },
            tint = palette.onAccent,
        )
    }
}

/** 空状态：双层强调底色圆环 + 图标 + 标题 + 说明，出现时轻微弹入。 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val alpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = GalleryMotion.mediumTween(),
        label = "emptyAlpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.92f,
        animationSpec = GalleryMotion.SettleSpring,
        label = "emptyScale",
    )
    Column(
        modifier = modifier
            .padding(horizontal = 40.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(108.dp)
                .background(palette.accentSoft.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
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
        }
        Spacer(Modifier.height(22.dp))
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
            modifier = Modifier.widthIn(max = 280.dp),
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
            .padding(vertical = 11.dp)
            .semantics(mergeDescendants = true) {},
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

/** 部分访问提示条：仅授权了所选照片时显示，右侧「管理」可重新唤起系统的照片选择器。 */
@Composable
fun PartialAccessBanner(onManage: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressBounce(interactionSource, pressedScale = 0.97f)
            .clip(GalleryShapes.Pill)
            .background(palette.accentSoft)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.onAccentSoft.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onManage()
                },
            )
            .semantics {
                contentDescription = "仅可访问你选择的照片和视频，点按管理"
            }
            .padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "仅可访问所选照片",
            style = MaterialTheme.typography.labelMedium,
            color = palette.onAccentSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(GalleryShapes.Pill)
                .background(palette.accent)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "管理",
                style = MaterialTheme.typography.labelSmall,
                color = palette.onAccent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** 胶囊筛选按钮：选中态颜色渐变 + 轻微抬升 + 按压缩放。 */
@Composable
fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val container by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) palette.accent else palette.surface,
        animationSpec = GalleryMotion.mediumTween(),
        label = "pillContainer",
    )
    val content by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) palette.onAccent else palette.text,
        animationSpec = GalleryMotion.mediumTween(),
        label = "pillContent",
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) Color.Transparent else palette.hairline,
        animationSpec = GalleryMotion.mediumTween(),
        label = "pillBorder",
    )
    val elevation by animateDpAsState(
        targetValue = if (selected) 6.dp else 0.dp,
        animationSpec = GalleryMotion.mediumTween(),
        label = "pillElevation",
    )
    Box(
        modifier = modifier
            .pressBounce(interactionSource, pressedScale = 0.92f)
            .shadow(
                elevation = elevation,
                shape = GalleryShapes.Pill,
                clip = false,
                ambientColor = palette.accent.copy(alpha = 0.45f),
                spotColor = palette.accent.copy(alpha = 0.5f),
            )
            .clip(GalleryShapes.Pill)
            .background(container)
            .border(1.dp, borderColor, GalleryShapes.Pill)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = if (selected) palette.onAccent.copy(alpha = 0.18f) else palette.accent.copy(alpha = 0.2f)),
                role = Role.Tab,
                onClick = {
                    if (!selected) haptics.tick()
                    onClick()
                },
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** 顶栏圆形图标按钮：默认使用 surface 底 + 细描边，带按压回弹与水波纹；spinning 用于刷新图标旋转。 */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    background: Color? = null,
    bordered: Boolean = true,
    spinning: Boolean = false,
) {
    val palette = LocalGalleryPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val spin = rememberInfiniteTransition(label = "spinning")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
        label = "spinAngle",
    )
    Box(
        modifier = modifier
            .size(42.dp)
            .pressBounce(interactionSource, pressedScale = 0.86f)
            .clip(CircleShape)
            .background(background ?: palette.surface)
            .then(
                if (bordered && background == null) Modifier.border(1.dp, palette.hairline, CircleShape)
                else Modifier,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = (tint ?: palette.text).copy(alpha = 0.16f)),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer { rotationZ = if (spinning) angle else 0f },
            tint = tint ?: palette.text,
        )
    }
}

/** 居中的加载指示 + 文案。 */
@Composable
fun LoadingBlock(text: String, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.5.dp,
            color = palette.accent,
        )
        Spacer(Modifier.height(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.muted)
    }
}

/** 日期分组头：日期标题 + 当天项数。 */
@Composable
fun DayHeader(title: String, count: Int = 0, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    Row(
        modifier = modifier
            .padding(top = 18.dp, bottom = 10.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, letterSpacing = 0.sp),
            color = palette.text,
        )
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$count 项",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                modifier = Modifier.padding(bottom = 1.dp),
            )
        }
    }
}

/** 缩略图加载中的闪光占位块（斜向高光扫过）。 */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = RectangleShape) {
    val palette = LocalGalleryPalette.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1300, easing = LinearEasing)),
        label = "shimmerProgress",
    )
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                drawRect(color = palette.thumbPlaceholder)
                val span = maxOf(size.width, size.height).coerceAtLeast(1f) * 1.25f
                val startX = -span + progress * (size.width + span)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.thumbPlaceholder,
                            palette.thumbHighlight,
                            palette.thumbPlaceholder,
                        ),
                        start = Offset(startX, 0f),
                        end = Offset(startX + span, span * 0.6f),
                    ),
                )
            },
    )
}

/** 内容区底部留白（避免被导航栏遮挡）。 */
@Composable
fun BottomSpacer(modifier: Modifier = Modifier) {
    Spacer(modifier.height(16.dp))
}
