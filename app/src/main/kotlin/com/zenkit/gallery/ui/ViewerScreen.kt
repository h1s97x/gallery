package com.zenkit.gallery.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.ImageView
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import com.zenkit.gallery.data.MotionPhotoLoader
import com.zenkit.gallery.domain.DateRangeFormatter
import com.zenkit.gallery.domain.MediaClassifier
import com.zenkit.gallery.domain.MediaFormatter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.domain.MotionPhotoInfo
import com.zenkit.gallery.domain.MotionPhotoParser
import com.zenkit.gallery.domain.PlaybackSpeed
import com.zenkit.gallery.domain.TimelineScale
import com.zenkit.gallery.domain.VideoDoubleTap
import com.zenkit.gallery.domain.VideoGestureMath
import com.zenkit.gallery.domain.VideoVerticalTarget
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.InfoRow
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.components.pressBounce
import com.zenkit.gallery.ui.components.rememberHaptics
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f
private val ViewerBackground = Color(0xFF0A0A0B)

/**
 * 全屏查看器：深色底、左右滑动切换、图片双指/双击平滑缩放、视频基础播放、信息面板与收藏/删除入口。
 */
@Composable
fun ViewerScreen(
    items: List<MediaItem>,
    startId: Long,
    favorites: Set<Long>,
    scale: TimelineScale,
    onScaleChange: (TimelineScale) -> Unit,
    onClose: () -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onShare: (MediaItem) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialIndex = remember(startId) { items.indexOfFirst { it.id == startId }.coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { items.size })
    var zoomed by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var infoItemId by remember { mutableStateOf<Long?>(null) }

    BackHandler(onBack = onClose)

    LaunchedEffect(pagerState.currentPage) {
        zoomed = false
        controlsVisible = true
        if (pagerState.currentPage >= items.size - 3) onLoadMore()
    }

    Box(modifier = modifier.fillMaxSize().background(ViewerBackground)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !zoomed,
            beyondViewportPageCount = 1,
            key = { page -> items.getOrNull(page)?.id ?: page.toLong() },
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            val isActive = pagerState.currentPage == page
            when {
                item.isVideo -> VideoPage(
                    item = item,
                    active = isActive,
                    controlsVisible = controlsVisible,
                    onToggleControls = { controlsVisible = !controlsVisible },
                )
                MediaClassifier.isLivePhoto(item) -> LivePhotoPage(
                    item = item,
                    active = isActive,
                    controlsVisible = controlsVisible,
                    onTap = { controlsVisible = !controlsVisible },
                    onZoomChanged = { zoom -> if (isActive) zoomed = zoom },
                )
                MediaClassifier.isGif(item) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> GifPage(
                    item = item,
                    active = isActive,
                    onTap = { controlsVisible = !controlsVisible },
                )
                else -> ZoomableImagePage(
                    item = item,
                    active = isActive,
                    onTap = { controlsVisible = !controlsVisible },
                    onZoomChanged = { zoom -> if (isActive) zoomed = zoom },
                )
            }
        }

        val current = items.getOrNull(pagerState.currentPage)
        AnimatedVisibility(
            visible = controlsVisible && current != null,
            enter = fadeIn(GalleryMotion.mediumTween()) +
                slideInVertically(GalleryMotion.mediumTween()) { -it / 2 },
            exit = fadeOut(GalleryMotion.fastTween()) +
                slideOutVertically(GalleryMotion.fastTween()) { -it / 3 },
        ) {
            if (current != null) {
                ViewerTopBar(
                    item = current,
                    index = pagerState.currentPage,
                    total = items.size,
                    favorite = current.id in favorites,
                    onClose = onClose,
                    onToggleFavorite = { onToggleFavorite(current) },
                    onInfo = { infoItemId = current.id },
                    onShare = { onShare(current) },
                    onDelete = { onDelete(current) },
                )
            }
        }

        // 图片上的大日期浮层：跟随查看器粒度（年 / 月 / 日）变化
        val overlayText = current?.takeIf { !it.isVideo }?.let { DateRangeFormatter.viewerDateText(it, scale) }
        if (controlsVisible && overlayText != null) {
            AnimatedContent(
                targetState = overlayText,
                transitionSpec = {
                    (
                        fadeIn(GalleryMotion.mediumTween()) +
                            slideInVertically(GalleryMotion.mediumTween()) { it / 4 }
                        ) togetherWith
                        (
                            fadeOut(GalleryMotion.fastTween()) +
                                slideOutVertically(GalleryMotion.fastTween()) { -it / 4 }
                            )
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 22.dp, bottom = 86.dp),
                label = "viewerDateOverlay",
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 底部左侧：X 圆钮 + 年 / 月 / 日 胶囊
        AnimatedVisibility(
            visible = controlsVisible && current != null,
            enter = fadeIn(GalleryMotion.mediumTween()),
            exit = fadeOut(GalleryMotion.fastTween()),
            modifier = Modifier.align(Alignment.BottomStart),
        ) {
            ViewerBottomControls(
                scale = scale,
                onScaleChange = onScaleChange,
                onClose = onClose,
            )
        }

        val infoItem = infoItemId?.let { id -> items.firstOrNull { it.id == id } }
        if (infoItem != null) {
            MediaInfoSheet(
                item = infoItem,
                favorite = infoItem.id in favorites,
                onDismiss = { infoItemId = null },
            )
        }
    }
}

@Composable
private fun BoxScope.ViewerTopBar(
    item: MediaItem,
    index: Int,
    total: Int,
    favorite: Boolean,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInfo: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD9000000), Color(0x80000000), Color(0x00000000)),
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViewerActionButton(GalleryIcons.Back, "返回", onClose)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
            AnimatedContent(
                targetState = item.id,
                transitionSpec = {
                    (fadeIn(GalleryMotion.mediumTween())) togetherWith (fadeOut(GalleryMotion.fastTween()))
                },
                label = "viewerTitle",
            ) {
                Text(
                    text = MediaFormatter.formatDateTime(item.timelineSec),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(1.dp))
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    (
                        fadeIn(GalleryMotion.fastTween()) +
                            slideInVertically(GalleryMotion.mediumTween()) { it / 2 }
                        ) togetherWith
                        (
                            fadeOut(GalleryMotion.fastTween()) +
                                slideOutVertically(GalleryMotion.fastTween()) { -it / 2 }
                            )
                },
                label = "viewerIndex",
            ) { page ->
                Text(
                    text = "${page + 1} / $total",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        FavoriteActionButton(favorite = favorite, onToggle = onToggleFavorite)
        Spacer(Modifier.width(2.dp))
        ViewerActionButton(GalleryIcons.Share, "分享", onShare)
        Spacer(Modifier.width(2.dp))
        ViewerActionButton(GalleryIcons.Info, "详细信息", onInfo)
        Spacer(Modifier.width(2.dp))
        ViewerActionButton(GalleryIcons.Trash, "删除", onDelete)
    }
}

/** 查看器底部左侧：X 圆钮（关闭）+ 年 / 月 / 日 胶囊（切换日期浮层粒度）。 */
@Composable
private fun ViewerBottomControls(
    scale: TimelineScale,
    onScaleChange: (TimelineScale) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val haptics = rememberHaptics()
    Row(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(start = 14.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViewerActionButton(
            icon = GalleryIcons.Close,
            contentDescription = "关闭查看器",
            onClick = onClose,
        )
        Spacer(Modifier.width(10.dp))
        Row(
            modifier = Modifier
                .clip(GalleryShapes.Pill)
                .background(Color(0x59000000))
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            TimelineScale.entries.forEach { option ->
                val selected = option == scale
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .pressBounce(interactionSource, pressedScale = 0.9f)
                        .clip(CircleShape)
                        .background(if (selected) Color.White else Color.Transparent)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(color = Color.White.copy(alpha = 0.24f)),
                            role = Role.Tab,
                            onClick = {
                                if (!selected) haptics.tick()
                                onScaleChange(option)
                            },
                        )
                        .semantics(mergeDescendants = true) {
                            this.selected = selected
                            contentDescription = "${option.label}视图"
                        }
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color(0xFF111113) else Color.White,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(42.dp)
            .pressBounce(interactionSource, pressedScale = 0.86f)
            .clip(CircleShape)
            .background(Color(0x40000000))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(21.dp),
            tint = tint,
        )
    }
}

/** 收藏按钮：图标交叉淡入 + 弹入，收藏成功时爱心弹跳一下。 */
@Composable
private fun FavoriteActionButton(favorite: Boolean, onToggle: () -> Unit) {
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pulse = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(favorite) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (favorite) {
            pulse.snapTo(0.55f)
            pulse.animateTo(1f, GalleryMotion.BounceSpring)
        } else {
            pulse.snapTo(1.12f)
            pulse.animateTo(1f, GalleryMotion.PressSpring)
        }
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .pressBounce(interactionSource, pressedScale = 0.86f)
            .clip(CircleShape)
            .background(Color(0x40000000))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onToggle()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
            },
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = favorite,
                transitionSpec = {
                    (
                        fadeIn(GalleryMotion.fastTween()) +
                            scaleIn(
                                animationSpec = spring(
                                    dampingRatio = 0.5f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                initialScale = 0.4f,
                            )
                        ) togetherWith fadeOut(GalleryMotion.fastTween())
                },
                contentAlignment = Alignment.Center,
                label = "favoriteIcon",
            ) { fav ->
                Icon(
                    imageVector = if (fav) GalleryIcons.HeartFilled else GalleryIcons.Heart,
                    contentDescription = if (fav) "取消收藏" else "收藏",
                    modifier = Modifier.size(21.dp),
                    tint = if (fav) Color(0xFFFF5A7A) else Color.White,
                )
            }
        }
    }
}

/** GIF 动图页：API 28+ 用 AnimatedImageDrawable 循环播放，切页或隐藏时暂停；解码失败回退静态图页。 */
@RequiresApi(Build.VERSION_CODES.P)
@Composable
private fun GifPage(
    item: MediaItem,
    active: Boolean,
    onTap: () -> Unit,
) {
    val context = LocalContext.current
    var failed by remember(item.id) { mutableStateOf(false) }
    val holder = remember(item.id) { mutableStateOf<AnimatedImageDrawable?>(null) }
    val activeState = rememberUpdatedState(active)
    if (failed) {
        ZoomableImagePage(
            item = item,
            active = active,
            onTap = onTap,
            onZoomChanged = {},
        )
        return
    }
    AndroidView(
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = item.displayName
                val drawable = runCatching {
                    val source = ImageDecoder.createSource(ctx.contentResolver, Uri.parse(item.contentUri))
                    ImageDecoder.decodeDrawable(source) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }.getOrNull()
                if (drawable == null) {
                    post { failed = true }
                } else {
                    if (drawable is AnimatedImageDrawable) {
                        drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                        holder.value = drawable
                        if (activeState.value) drawable.start() else drawable.stop()
                    }
                    setImageDrawable(drawable)
                }
            }
        },
        update = {
            val drawable = holder.value
            if (drawable != null) {
                if (active) drawable.start() else drawable.stop()
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(onTap = { onTap() })
            },
    )
    DisposableEffect(item.id) {
        onDispose {
            holder.value?.stop()
            holder.value = null
        }
    }
}

/** 动态照片页：静态图可缩放，点击「播放实况」按需提取嵌入视频并循环播放。 */
@Composable
private fun LivePhotoPage(
    item: MediaItem,
    active: Boolean,
    controlsVisible: Boolean,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val activeState = rememberUpdatedState(active)
    val playable = remember(item.id, item.sizeBytes, item.motionVideoOffset, item.motionVideoLength) {
        MotionPhotoParser.videoRange(
            item.sizeBytes,
            MotionPhotoInfo(
                isMotionPhoto = true,
                videoOffsetFromEnd = item.motionVideoOffset,
                videoLength = item.motionVideoLength,
            ),
        ) != null
    }
    var extracting by remember(item.id) { mutableStateOf(false) }
    var failed by remember(item.id) { mutableStateOf(false) }
    var playing by remember(item.id) { mutableStateOf(false) }
    var videoFile by remember(item.id) { mutableStateOf<File?>(null) }
    var videoView by remember(item.id) { mutableStateOf<VideoView?>(null) }

    DisposableEffect(item.id) {
        onDispose { videoView?.stopPlayback() }
    }
    LaunchedEffect(active) {
        if (!active) playing = false
    }
    LaunchedEffect(playing) {
        if (!playing) {
            videoView?.stopPlayback()
            videoView = null
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        ZoomableImagePage(
            item = item,
            active = active,
            onTap = onTap,
            onZoomChanged = onZoomChanged,
        )
        if (playing && videoFile != null) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            mp.setVolume(1f, 1f)
                            if (activeState.value) start()
                        }
                        setOnErrorListener { _, _, _ ->
                            playing = false
                            failed = true
                            true
                        }
                        setVideoPath(videoFile?.absolutePath.orEmpty())
                        videoView = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.id) { detectTapGestures(onTap = { onTap() }) },
            )
        }
        if (controlsVisible && !playing) {
            val canPlay = playable && !failed
            val label = when {
                extracting -> "正在准备实况…"
                canPlay -> "播放实况"
                else -> "无法播放实况"
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 108.dp)
                    .clip(GalleryShapes.Pill)
                    .background(Color(0xCC1C1C1E))
                    .clickable(enabled = playable && !extracting) {
                        haptics.tick()
                        if (failed) failed = false
                        extracting = true
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                MotionPhotoLoader.ensureVideoFile(context, item)
                            }
                            extracting = false
                            if (file == null) {
                                failed = true
                            } else if (activeState.value) {
                                videoFile = file
                                playing = true
                            }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (canPlay) GalleryIcons.Play else GalleryIcons.Info,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (canPlay) Color.White else Color.White.copy(alpha = 0.6f),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    color = if (canPlay) Color.White else Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        } else if (controlsVisible && playing) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 108.dp)
                    .clip(GalleryShapes.Pill)
                    .background(Color(0xCC1C1C1E))
                    .clickable {
                        haptics.tick()
                        playing = false
                    }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = GalleryIcons.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Color.White,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "停止实况",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 单张图片页：先显示缩略图占位，原图解码完成后淡入替换；支持双指缩放、拖动与双击平滑放大。 */
@Composable
private fun ZoomableImagePage(
    item: MediaItem,
    active: Boolean,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    val loader = LocalImageLoader.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val onZoomChangedState = rememberUpdatedState(onZoomChanged)
    val reqW = remember(configuration.screenWidthDp, density) {
        with(density) { configuration.screenWidthDp.dp.roundToPx() }.coerceAtLeast(1)
    }
    val reqH = remember(configuration.screenHeightDp, density) {
        with(density) { configuration.screenHeightDp.dp.roundToPx() }.coerceAtLeast(1)
    }

    val thumb by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(item.id, false)?.asImageBitmap(),
        item.id,
    ) {
        value = loader.loadThumb(item.id, false)?.asImageBitmap()
    }
    val fullState by produceState<Pair<ImageBitmap?, Boolean>>(
        initialValue = loader.peekFull(item.id, false)?.let { it.asImageBitmap() to true } ?: (null to false),
        item.id,
        reqW,
        reqH,
    ) {
        value = loader.loadFull(item, reqW, reqH)?.asImageBitmap() to true
    }
    val fullBitmap = fullState.first
    val fullDone = fullState.second
    val shown = fullBitmap ?: thumb

    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    val zoomAnim = remember(item.id) { Animatable(0f) }
    var zoomJob by remember(item.id) { mutableStateOf<Job?>(null) }

    DisposableEffect(item.id) {
        onDispose { zoomJob?.cancel() }
    }

    // 切到其它页时复位缩放
    LaunchedEffect(active) {
        if (!active) {
            zoomJob?.cancel()
            zoomJob = null
            scale = 1f
            offset = Offset.Zero
        }
    }

    fun animateZoom(targetScale: Float, targetOffset: Offset) {
        zoomJob?.cancel()
        val startScale = scale
        val startOffset = offset
        onZoomChangedState.value(targetScale > 1.01f)
        zoomJob = scope.launch {
            zoomAnim.snapTo(0f)
            zoomAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = GalleryMotion.StandardEasing),
            ) {
                val t = value
                scale = lerp(startScale, targetScale, t)
                offset = Offset(
                    lerp(startOffset.x, targetOffset.x, t),
                    lerp(startOffset.y, targetOffset.y, t),
                )
            }
            if (targetScale <= 1.01f) onZoomChangedState.value(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                // 自定义手势：仅当双指或已放大时才接管事件，未放大时的单指横滑留给 Pager
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val center = Offset(w / 2f, h / 2f)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed == 0) break
                        val currentScale = scale
                        val currentOffset = offset
                        val multiTouch = pressed >= 2
                        if (!multiTouch && currentScale <= 1.01f) continue
                        // 手指重新介入时中断进行中的缩放动画
                        if (zoomJob?.isActive == true) {
                            zoomJob?.cancel()
                            zoomJob = null
                        }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = false)
                        val newScale = (currentScale * zoomChange).coerceIn(1f, MAX_SCALE)
                        val k = newScale / currentScale
                        var newOffset = currentOffset * k + (centroid - center) * (1f - k) + panChange
                        newOffset = if (newScale <= 1.01f) {
                            Offset.Zero
                        } else {
                            val maxX = w * (newScale - 1f) / 2f
                            val maxY = h * (newScale - 1f) / 2f
                            Offset(
                                newOffset.x.coerceIn(-maxX, maxX),
                                newOffset.y.coerceIn(-maxY, maxY),
                            )
                        }
                        if (newScale != currentScale || newOffset != currentOffset) {
                            scale = newScale
                            offset = newOffset
                            onZoomChangedState.value(newScale > 1.01f)
                        }
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                }
            }
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (scale > 1.01f) {
                            animateZoom(1f, Offset.Zero)
                        } else {
                            val target = DOUBLE_TAP_SCALE
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val center = Offset(w / 2f, h / 2f)
                            val raw = (tap - center) * (1f - target)
                            val maxX = w * (target - 1f) / 2f
                            val maxY = h * (target - 1f) / 2f
                            animateZoom(
                                targetScale = target,
                                targetOffset = Offset(
                                    raw.x.coerceIn(-maxX, maxX),
                                    raw.y.coerceIn(-maxY, maxY),
                                ),
                            )
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            shown != null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = shown,
                    animationSpec = tween(durationMillis = 240, easing = GalleryMotion.StandardEasing),
                    label = "imageSwap",
                ) { bitmap ->
                    Image(
                        bitmap = bitmap,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            !fullDone -> CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.size(32.dp),
                strokeWidth = 2.5.dp,
            )
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = GalleryIcons.PhotosTab,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = Color.White.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "无法加载此图片",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                )
            }
        }
    }
}

/** 视频页：框架 VideoView 基础播放 + 渐变显隐控件 + 拖动进度 + 时间显示。 */
@Composable
private fun VideoPage(
    item: MediaItem,
    active: Boolean,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
) {
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    var prepared by remember(item.id) { mutableStateOf(false) }
    var playing by remember(item.id) { mutableStateOf(false) }
    var durationMs by remember(item.id) { mutableLongStateOf(0L) }
    var positionMs by remember(item.id) { mutableLongStateOf(0L) }
    var failed by remember(item.id) { mutableStateOf(false) }
    var videoView by remember(item.id) { mutableStateOf<VideoView?>(null) }
    var mediaPlayer by remember(item.id) { mutableStateOf<MediaPlayer?>(null) }
    var speed by remember(item.id) { mutableStateOf(PlaybackSpeed.DEFAULT) }
    var muted by remember(item.id) { mutableStateOf(false) }
    var looping by remember(item.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    var brightness by remember(item.id) { mutableFloatStateOf(initialScreenBrightness(context)) }
    var volume by remember(item.id) { mutableFloatStateOf(1f) }
    var feedback by remember(item.id) { mutableStateOf<String?>(null) }
    var feedbackJob by remember(item.id) { mutableStateOf<Job?>(null) }
    val activeState = rememberUpdatedState(active)
    val originalBrightness = remember(item.id) { activity?.window?.attributes?.screenBrightness }
    fun showFeedback(text: String) {
        feedback = text
        feedbackJob?.cancel()
        feedbackJob = scope.launch {
            delay(900)
            if (feedback == text) feedback = null
        }
    }

    DisposableEffect(item.id) {
        onDispose {
            videoView?.stopPlayback()
            feedbackJob?.cancel()
            restoreWindowBrightness(activity, originalBrightness)
        }
    }

    // 切到其它页时暂停并重置播放状态；滑入或切回本页时若已就绪且未播完则自动开始播放
    // （相邻页会被预组合，预加载的视频在非激活状态下完成 onPrepared，需在激活时补一次自动播放）
    LaunchedEffect(active) {
        if (!active) {
            videoView?.let { if (it.isPlaying) it.pause() }
            playing = false
        } else {
            val view = videoView ?: return@LaunchedEffect
            val atEnd = durationMs > 0L && positionMs >= durationMs - 150L
            if (prepared && !failed && !playing && !view.isPlaying && !atEnd) {
                mediaPlayer?.applySpeed(speed)
                view.start()
                playing = true
            }
        }
    }

    // 播放中轮询进度
    LaunchedEffect(playing, item.id) {
        while (playing) {
            val view = videoView
            if (view != null) {
                if (view.isPlaying) {
                    positionMs = view.currentPosition.toLong()
                } else {
                    playing = false
                }
            }
            delay(200)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (failed) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 30.dp),
            ) {
                Icon(
                    imageVector = GalleryIcons.Play,
                    contentDescription = null,
                    modifier = Modifier.size(42.dp),
                    tint = Color.White.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "无法播放该视频",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.displayName,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            AndroidView(
                factory = { context ->
                    VideoView(context).apply {
                        setOnPreparedListener { mp ->
                            mediaPlayer = mp
                            prepared = true
                            durationMs = mp.duration.toLong().coerceAtLeast(0L)
                            mp.isLooping = false
                            val level = if (muted) 0f else volume
                            mp.setVolume(level, level)
                            if (activeState.value) {
                                mp.applySpeed(speed)
                                start()
                                playing = true
                            }
                        }
                        setOnCompletionListener {
                            if (looping && activeState.value) {
                                seekTo(0)
                                positionMs = 0L
                                mediaPlayer?.applySpeed(speed)
                                start()
                                playing = true
                            } else {
                                playing = false
                                positionMs = durationMs
                            }
                        }
                        setOnErrorListener { _, _, _ ->
                            failed = true
                            playing = false
                            true
                        }
                        setVideoURI(Uri.parse(item.contentUri))
                        videoView = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            // 单击切换控件显隐；双击左右快退 / 快进 10 秒；左半屏上下滑调亮度、右半屏调音量
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.id, prepared) {
                        detectTapGestures(
                            onTap = { onToggleControls() },
                            onDoubleTap = { offset ->
                                if (!prepared) {
                                    onToggleControls()
                                } else {
                                    when (VideoGestureMath.doubleTap(offset.x, size.width.toFloat())) {
                                        VideoDoubleTap.SEEK_BACK -> {
                                            val view = videoView
                                            if (view != null) {
                                                val current = view.currentPosition.toLong()
                                                val target = VideoGestureMath.seekTarget(current, durationMs, false)
                                                view.seekTo(target.toInt())
                                                positionMs = target
                                                haptics.tick()
                                                showFeedback("快退 10 秒")
                                            }
                                        }
                                        VideoDoubleTap.SEEK_FORWARD -> {
                                            val view = videoView
                                            if (view != null) {
                                                val current = view.currentPosition.toLong()
                                                val target = VideoGestureMath.seekTarget(current, durationMs, true)
                                                view.seekTo(target.toInt())
                                                positionMs = target
                                                haptics.tick()
                                                showFeedback("快进 10 秒")
                                            }
                                        }
                                        VideoDoubleTap.NONE -> onToggleControls()
                                    }
                                }
                            },
                        )
                    }
                    .pointerInput(item.id, prepared) {
                        if (!prepared) return@pointerInput
                        var target = VideoVerticalTarget.BRIGHTNESS
                        var startValue = 0f
                        var accumulated = 0f
                        detectVerticalDragGestures(
                            onDragStart = { offset ->
                                target = VideoGestureMath.verticalTarget(offset.x, size.width.toFloat())
                                startValue = if (target == VideoVerticalTarget.BRIGHTNESS) brightness else volume
                                accumulated = 0f
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                accumulated += dragAmount
                                val height = size.height.toFloat()
                                if (target == VideoVerticalTarget.BRIGHTNESS) {
                                    val next = VideoGestureMath.adjustBrightness(startValue, accumulated, height)
                                    brightness = next
                                    applyWindowBrightness(activity, next)
                                    showFeedback("亮度 ${(next * 100).toInt()}%")
                                } else {
                                    val next = VideoGestureMath.adjustVolume(startValue, accumulated, height)
                                    volume = next
                                    muted = next <= 0f
                                    mediaPlayer?.setVolume(next, next)
                                    showFeedback("音量 ${(next * 100).toInt()}%")
                                }
                            },
                        )
                    },
            )
            feedback?.let { text ->
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(GalleryShapes.Pill)
                        .background(Color(0xB3000000))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            val showControls = controlsVisible || !playing
            // 控件容器常驻组合，退出时才看得到淡出 / 下滑动画；未就绪时只显示加载指示
            if (showControls && !prepared) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 2.5.dp,
                )
            }
            AnimatedVisibility(
                visible = showControls && prepared,
                enter = fadeIn(GalleryMotion.mediumTween()) + scaleIn(
                    animationSpec = GalleryMotion.SettleSpring,
                    initialScale = 0.86f,
                ),
                exit = fadeOut(GalleryMotion.fastTween()),
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .pressBounce(interactionSource, pressedScale = 0.9f)
                        .clip(CircleShape)
                        .background(Color(0x7A000000))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                            role = Role.Button,
                            onClick = {
                                val view = videoView ?: return@clickable
                                haptics.tick()
                                if (playing) {
                                    view.pause()
                                    playing = false
                                    positionMs = view.currentPosition.toLong()
                                } else {
                                    if (durationMs > 0L && positionMs >= durationMs - 150L) {
                                        view.seekTo(0)
                                        positionMs = 0L
                                    }
                                    mediaPlayer?.applySpeed(speed)
                                    view.start()
                                    playing = true
                                    onToggleControls()
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playing) GalleryIcons.Pause else GalleryIcons.Play,
                        contentDescription = if (playing) "暂停" else "播放",
                        modifier = Modifier.size(32.dp),
                        tint = Color.White,
                    )
                }
            }
            AnimatedVisibility(
                visible = showControls && prepared,
                enter = fadeIn(GalleryMotion.mediumTween()) +
                    slideInVertically(GalleryMotion.mediumTween()) { it / 2 },
                exit = fadeOut(GalleryMotion.fastTween()) +
                    slideOutVertically(GalleryMotion.fastTween()) { it / 3 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                VideoProgressBar(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    speed = speed,
                    muted = muted,
                    looping = looping,
                    onSeek = { ms ->
                        positionMs = ms
                        videoView?.seekTo(ms.toInt())
                    },
                    onSpeedChange = {
                        haptics.tick()
                        val next = speed.next()
                        speed = next
                        if (prepared && playing) mediaPlayer?.applySpeed(next)
                    },
                    onToggleMute = {
                        haptics.tick()
                        muted = !muted
                        if (prepared) {
                            val level = if (muted) 0f else volume
                            mediaPlayer?.setVolume(level, level)
                        }
                    },
                    onToggleLoop = {
                        haptics.tick()
                        looping = !looping
                    },
                )
            }
        }
    }
}

/** 从 Compose 的 Context 向上查找宿主 Activity，用于调节窗口亮度。 */
private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

private fun initialScreenBrightness(context: Context): Float {
    val windowValue = context.findActivity()?.window?.attributes?.screenBrightness ?: -1f
    if (windowValue >= 0f) {
        return windowValue.coerceIn(VideoGestureMath.MIN_BRIGHTNESS, VideoGestureMath.MAX_BRIGHTNESS)
    }
    val system = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    }.getOrDefault(128)
    return (system / 255f).coerceIn(VideoGestureMath.MIN_BRIGHTNESS, VideoGestureMath.MAX_BRIGHTNESS)
}

private fun applyWindowBrightness(activity: Activity?, value: Float) {
    val window = activity?.window ?: return
    runCatching {
        val attrs = window.attributes
        attrs.screenBrightness = value
        window.attributes = attrs
    }
}

private fun restoreWindowBrightness(activity: Activity?, original: Float?) {
    val window = activity?.window ?: return
    if (original == null) return
    runCatching {
        val attrs = window.attributes
        attrs.screenBrightness = original
        window.attributes = attrs
    }
}

/** 设置倍速；个别设备或视频不支持时静默忽略，不影响正常播放。 */
private fun MediaPlayer.applySpeed(speed: PlaybackSpeed) {
    runCatching<Unit> {
        setPlaybackParams(playbackParams.setSpeed(speed.multiplier))
    }
}

/** 视频底部控制条上方的选项按钮（静音 / 循环）：激活时强调色底。 */
@Composable
private fun VideoOptionButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(36.dp)
            .pressBounce(interactionSource, pressedScale = 0.9f)
            .clip(CircleShape)
            .background(if (active) palette.accent else Color(0x66000000))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(18.dp),
            tint = if (active) palette.onAccent else Color.White,
        )
    }
}

@Composable
private fun VideoProgressBar(
    positionMs: Long,
    durationMs: Long,
    speed: PlaybackSpeed,
    muted: Boolean,
    looping: Boolean,
    onSeek: (Long) -> Unit,
    onSpeedChange: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleLoop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val maxMs = durationMs.coerceAtLeast(1L)
    val value = if (dragging) dragValue else positionMs.coerceIn(0L, maxMs).toFloat()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x00000000), Color(0x99000000), Color(0xD9000000)),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 18.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(GalleryShapes.Pill)
                    .background(Color(0x66000000))
                    .clickable(role = Role.Button, onClick = onSpeedChange)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "倍速 ${speed.label}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.weight(1f))
            VideoOptionButton(
                icon = if (muted) GalleryIcons.VolumeOff else GalleryIcons.Volume,
                description = if (muted) "取消静音" else "静音",
                active = muted,
                onClick = onToggleMute,
            )
            Spacer(Modifier.width(8.dp))
            VideoOptionButton(
                icon = GalleryIcons.Repeat,
                description = if (looping) "关闭循环播放" else "循环播放",
                active = looping,
                onClick = onToggleLoop,
            )
        }
        Slider(
            value = value.coerceIn(0f, maxMs.toFloat()),
            onValueChange = {
                dragging = true
                dragValue = it
            },
            onValueChangeFinished = {
                dragging = false
                onSeek(dragValue.toLong())
            },
            valueRange = 0f..maxMs.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = MediaFormatter.formatDuration(if (dragging) dragValue.toLong() else positionMs),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = MediaFormatter.formatDuration(durationMs),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
            )
        }
    }
}

/** 详细信息弹层：顶部标题 + 文件名摘要 + 圆角信息卡片（行间细分隔线）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaInfoSheet(
    item: MediaItem,
    favorite: Boolean,
    onDismiss: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    val rows = buildList {
        add("文件名" to item.displayName.ifBlank { "未知" })
        add("类型" to infoTypeText(item))
        if (MediaClassifier.isLivePhoto(item)) {
            val playable = MotionPhotoParser.videoRange(
                item.sizeBytes,
                MotionPhotoInfo(
                    isMotionPhoto = true,
                    videoOffsetFromEnd = item.motionVideoOffset,
                    videoLength = item.motionVideoLength,
                ),
            ) != null
            add("动态照片" to if (playable) "含嵌入视频（可播放实况）" else "含动态照片标记（缺少视频偏移信息）")
        }
        add("尺寸" to infoDimensionsText(item))
        if (item.isVideo) add("时长" to MediaFormatter.formatDuration(item.durationMs))
        add("大小" to MediaFormatter.formatSize(item.sizeBytes))
        if (item.dateTakenMs > 0L) add("拍摄时间" to MediaFormatter.formatDateTime(item.dateTakenMs / 1000L))
        add("添加时间" to MediaFormatter.formatDateTime(item.dateAddedSec))
        add("修改时间" to MediaFormatter.formatDateTime(item.dateModifiedSec))
        add("所在相册" to item.albumLabel)
        add("路径" to MediaFormatter.displayPath(item.relativePath))
        add("收藏" to if (favorite) "已收藏" else "未收藏")
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = GalleryShapes.Sheet,
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.muted.copy(alpha = 0.4f)) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "详细信息",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.displayName.ifBlank { "未知" },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RoundIconButton(
                    icon = GalleryIcons.Close,
                    contentDescription = "关闭详细信息",
                    onClick = onDismiss,
                    background = palette.surfaceAlt,
                    bordered = false,
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceAlt)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                rows.forEachIndexed { index, (label, value) ->
                    InfoRow(label = label, value = value)
                    if (index != rows.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                    }
                }
            }
        }
    }
}

private fun infoTypeText(item: MediaItem): String {
    val base = when {
        item.isVideo -> "视频"
        MediaClassifier.isGif(item) -> "GIF 动图"
        MediaClassifier.isLivePhoto(item) -> "实况照片"
        MediaClassifier.isPanorama(item) -> "全景照片"
        else -> "图片"
    }
    val mime = item.mimeType.takeIf { it.isNotBlank() && !it.endsWith("/*") }
    return if (mime != null) "$base · $mime" else base
}

private fun infoDimensionsText(item: MediaItem): String {
    if (item.width <= 0 || item.height <= 0) return "未知"
    val dims = MediaFormatter.formatDimensions(item.width, item.height)
    val mp = MediaFormatter.formatMegapixels(item.width, item.height)
    return if (mp != null) "$dims（$mp）" else dims
}
