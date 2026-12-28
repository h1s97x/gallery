package com.zenkit.gallery.ui

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zenkit.gallery.domain.MediaFormatter
import com.zenkit.gallery.domain.MediaItem
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.InfoRow
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import kotlinx.coroutines.delay

private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

/**
 * 全屏查看器：黑底、左右滑动切换、图片双指/双击缩放、视频基础播放、信息页与收藏/删除入口。
 */
@Composable
fun ViewerScreen(
    items: List<MediaItem>,
    startId: Long,
    favorites: Set<Long>,
    onClose: () -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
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

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !zoomed,
            beyondViewportPageCount = 1,
            key = { page -> items.getOrNull(page)?.id ?: page.toLong() },
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            val isActive = pagerState.currentPage == page
            if (item.isVideo) {
                VideoPage(
                    item = item,
                    active = isActive,
                    controlsVisible = controlsVisible,
                    onToggleControls = { controlsVisible = !controlsVisible },
                )
            } else {
                ZoomableImagePage(
                    item = item,
                    onTap = { controlsVisible = !controlsVisible },
                    onZoomChanged = { zoom -> if (isActive) zoomed = zoom },
                )
            }
        }

        val current = items.getOrNull(pagerState.currentPage)
        AnimatedVisibility(
            visible = controlsVisible && current != null,
            enter = fadeIn(),
            exit = fadeOut(),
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
                    onDelete = { onDelete(current) },
                )
            }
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
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xB3000000), Color(0x00000000))))
            .statusBarsPadding()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViewerActionButton(GalleryIcons.Back, "返回", onClose)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(
                text = MediaFormatter.formatDateTime(item.dateAddedSec),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${index + 1} / $total",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
            )
        }
        ViewerActionButton(
            icon = if (favorite) GalleryIcons.HeartFilled else GalleryIcons.Heart,
            contentDescription = if (favorite) "取消收藏" else "收藏",
            onClick = onToggleFavorite,
            tint = if (favorite) Color(0xFFFF5A7A) else Color.White,
        )
        ViewerActionButton(GalleryIcons.Info, "详细信息", onInfo)
        ViewerActionButton(GalleryIcons.Trash, "删除", onDelete)
    }
}

@Composable
private fun ViewerActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(23.dp),
            tint = tint,
        )
    }
}

/** 单张图片页：先显示缩略图占位，原图解码完成后替换；支持双指缩放、拖动与双击放大。 */
@Composable
private fun ZoomableImagePage(
    item: MediaItem,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    val loader = LocalImageLoader.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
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
                            onZoomChanged(newScale > 1.01f)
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
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            val target = DOUBLE_TAP_SCALE
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val center = Offset(w / 2f, h / 2f)
                            val raw = (tap - center) * (1f - target)
                            val maxX = w * (target - 1f) / 2f
                            val maxY = h * (target - 1f) / 2f
                            scale = target
                            offset = Offset(
                                raw.x.coerceIn(-maxX, maxX),
                                raw.y.coerceIn(-maxY, maxY),
                            )
                            onZoomChanged(true)
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            shown != null -> Image(
                bitmap = shown,
                contentDescription = item.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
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

/** 视频页：框架 VideoView 基础播放 + 播放/暂停 + 拖动进度 + 时间显示。 */
@Composable
private fun VideoPage(
    item: MediaItem,
    active: Boolean,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
) {
    var prepared by remember(item.id) { mutableStateOf(false) }
    var playing by remember(item.id) { mutableStateOf(false) }
    var durationMs by remember(item.id) { mutableLongStateOf(0L) }
    var positionMs by remember(item.id) { mutableLongStateOf(0L) }
    var failed by remember(item.id) { mutableStateOf(false) }
    var videoView by remember(item.id) { mutableStateOf<VideoView?>(null) }
    val activeState = rememberUpdatedState(active)

    DisposableEffect(item.id) {
        onDispose {
            videoView?.stopPlayback()
        }
    }

    // 切到其它页时暂停并重置播放状态
    LaunchedEffect(active) {
        if (!active) {
            videoView?.let { if (it.isPlaying) it.pause() }
            playing = false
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
                            prepared = true
                            durationMs = mp.duration.toLong().coerceAtLeast(0L)
                            mp.isLooping = false
                            if (activeState.value) {
                                start()
                                playing = true
                            }
                        }
                        setOnCompletionListener {
                            playing = false
                            positionMs = durationMs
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
            // 点击切换控件显隐（仅消费点击，不拦截横滑）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.id) {
                        detectTapGestures(onTap = { onToggleControls() })
                    },
            )
            val showControls = controlsVisible || !playing
            if (showControls) {
                if (prepared) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0x73000000))
                            .clickable {
                                val view = videoView ?: return@clickable
                                if (playing) {
                                    view.pause()
                                    playing = false
                                    positionMs = view.currentPosition.toLong()
                                } else {
                                    if (durationMs > 0L && positionMs >= durationMs - 150L) {
                                        view.seekTo(0)
                                        positionMs = 0L
                                    }
                                    view.start()
                                    playing = true
                                    onToggleControls()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (playing) GalleryIcons.Pause else GalleryIcons.Play,
                            contentDescription = if (playing) "暂停" else "播放",
                            modifier = Modifier.size(30.dp),
                            tint = Color.White,
                        )
                    }
                    VideoProgressBar(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onSeek = { ms ->
                            positionMs = ms
                            videoView?.seekTo(ms.toInt())
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                } else {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 2.5.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoProgressBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val maxMs = durationMs.coerceAtLeast(1L)
    val value = if (dragging) dragValue else positionMs.coerceIn(0L, maxMs).toFloat()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xB3000000))))
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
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
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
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
            )
            Text(
                text = MediaFormatter.formatDuration(durationMs),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
            )
        }
    }
}

/** 详细信息弹层：文件名、类型、尺寸（含像素数）、时长、大小、时间、相册、路径、收藏状态。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaInfoSheet(
    item: MediaItem,
    favorite: Boolean,
    onDismiss: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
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
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = "详细信息",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
            Spacer(Modifier.height(8.dp))
            InfoRow("文件名", item.displayName.ifBlank { "未知" })
            InfoRow("类型", infoTypeText(item))
            InfoRow("尺寸", infoDimensionsText(item))
            if (item.isVideo) {
                InfoRow("时长", MediaFormatter.formatDuration(item.durationMs))
            }
            InfoRow("大小", MediaFormatter.formatSize(item.sizeBytes))
            InfoRow("添加时间", MediaFormatter.formatDateTime(item.dateAddedSec))
            InfoRow("修改时间", MediaFormatter.formatDateTime(item.dateModifiedSec))
            InfoRow("所在相册", item.albumLabel)
            InfoRow("路径", MediaFormatter.displayPath(item.relativePath))
            InfoRow("收藏", if (favorite) "已收藏" else "未收藏")
        }
    }
}

private fun infoTypeText(item: MediaItem): String {
    val base = if (item.isVideo) "视频" else "图片"
    val mime = item.mimeType.takeIf { it.isNotBlank() && !it.endsWith("/*") }
    return if (mime != null) "$base · $mime" else base
}

private fun infoDimensionsText(item: MediaItem): String {
    if (item.width <= 0 || item.height <= 0) return "未知"
    val dims = MediaFormatter.formatDimensions(item.width, item.height)
    val mp = MediaFormatter.formatMegapixels(item.width, item.height)
    return if (mp != null) "$dims（$mp）" else dims
}
