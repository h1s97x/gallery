package com.zenkit.gallery.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.gallery.domain.AdaptiveLayout
import com.zenkit.gallery.domain.Album
import com.zenkit.gallery.domain.AlbumSort
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.components.PartialAccessBanner
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.components.ShimmerBox
import com.zenkit.gallery.ui.components.VideoBadge
import com.zenkit.gallery.ui.components.pressBounce
import com.zenkit.gallery.ui.components.rememberHaptics
import com.zenkit.gallery.ui.theme.GalleryMotion
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette
import kotlinx.coroutines.launch

private enum class AlbumsPhase { LOADING, EMPTY, CONTENT }

@Composable
fun AlbumsScreen(
    state: GalleryUiState,
    onOpenAlbum: (Album) -> Unit,
    onRefresh: () -> Unit,
    onSort: (AlbumSort) -> Unit,
    partialAccess: Boolean,
    onManageAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    val phase = when {
        !state.albumsLoaded -> AlbumsPhase.LOADING
        state.albums.isEmpty() -> AlbumsPhase.EMPTY
        else -> AlbumsPhase.CONTENT
    }
    val contentAlpha = remember { Animatable(1f) }
    val contentShift = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        contentAlpha.snapTo(0f)
        contentShift.snapTo(1f)
        launch { contentAlpha.animateTo(1f, GalleryMotion.mediumTween()) }
        contentShift.animateTo(0f, GalleryMotion.enterTween())
    }
    val subtitle = if (state.albumsLoaded) "${state.albums.size} 个相册" else "正在整理…"

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "相册",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.text,
                )
                Spacer(Modifier.height(2.dp))
                AnimatedContent(
                    targetState = subtitle,
                    transitionSpec = { fadeIn(GalleryMotion.mediumTween()) togetherWith fadeOut(GalleryMotion.fastTween()) },
                    label = "albumsSubtitle",
                ) { text ->
                    Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                }
            }
            Box {
                RoundIconButton(
                    icon = GalleryIcons.Sort,
                    contentDescription = "相册排序：${state.albumSort.label}",
                    onClick = { sortMenuOpen = true },
                )
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                    containerColor = palette.surfaceHigh,
                    shape = GalleryShapes.Card,
                    shadowElevation = 10.dp,
                    tonalElevation = 0.dp,
                ) {
                    AlbumSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.text,
                                    )
                                    if (option == state.albumSort) {
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = GalleryIcons.Check,
                                            contentDescription = "当前",
                                            modifier = Modifier.size(16.dp),
                                            tint = palette.accent,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                sortMenuOpen = false
                                onSort(option)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            RoundIconButton(
                icon = GalleryIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
                spinning = !state.albumsLoaded,
            )
        }
        if (partialAccess) {
            Spacer(Modifier.height(4.dp))
            PartialAccessBanner(
                onManage = onManageAccess,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer {
                    alpha = contentAlpha.value
                    translationY = contentShift.value * 18.dp.toPx()
                },
            contentAlignment = Alignment.Center,
        ) {
            when (phase) {
                AlbumsPhase.LOADING -> LoadingBlock("正在整理相册…")
                AlbumsPhase.EMPTY -> EmptyState(
                    icon = GalleryIcons.AlbumsTab,
                    title = "暂无相册",
                    description = "手机里有照片或视频后，会自动按文件夹整理成相册",
                    modifier = Modifier.padding(bottom = 60.dp),
                )
                AlbumsPhase.CONTENT -> AlbumsGrid(albums = state.albums, onOpenAlbum = onOpenAlbum)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumsGrid(albums: List<Album>, onOpenAlbum: (Album) -> Unit) {
    val columns = AdaptiveLayout.albumColumns(LocalConfiguration.current.screenWidthDp)
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        itemsIndexed(items = albums, key = { _, album -> album.bucketId }) { index, album ->
            val delay = if (index < 10) {
                (index % columns) * 30 + (index / columns) * 24
            } else {
                0
            }
            AlbumCard(
                album = album,
                onClick = { onOpenAlbum(album) },
                modifier = Modifier.animateItem(
                    fadeInSpec = tween(durationMillis = 260, delayMillis = delay, easing = GalleryMotion.StandardEasing),
                    fadeOutSpec = tween(160),
                ),
            )
        }
    }
}

@Composable
private fun AlbumCard(album: Album, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalGalleryPalette.current
    val loader = LocalImageLoader.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val cover by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(album.coverId, album.coverIsVideo)?.asImageBitmap(),
        album.coverId,
        album.coverIsVideo,
    ) {
        value = loader.loadThumb(album.coverId, album.coverIsVideo)?.asImageBitmap()
    }
    val coverAlpha by animateFloatAsState(
        targetValue = if (cover != null) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = GalleryMotion.StandardEasing),
        label = "coverAlpha",
    )
    val coverScale by animateFloatAsState(
        targetValue = if (cover != null) 1f else 1.06f,
        animationSpec = tween(durationMillis = 360, easing = GalleryMotion.StandardEasing),
        label = "coverScale",
    )
    val shape = GalleryShapes.Cover
    Column(
        modifier = modifier
            .pressBounce(interactionSource, pressedScale = 0.96f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.18f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .semantics { contentDescription = "相册 ${album.name}，${album.itemCount} 项" },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .shadow(
                    elevation = if (palette.isDark) 0.dp else 8.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.12f),
                )
                .aspectRatio(1f)
                .clip(shape)
                .background(palette.thumbPlaceholder),
            contentAlignment = Alignment.Center,
        ) {
            if (cover == null) {
                ShimmerBox(Modifier.fillMaxSize())
            }
            cover?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = coverAlpha
                            scaleX = coverScale
                            scaleY = coverScale
                        },
                    contentScale = ContentScale.Crop,
                )
            } ?: Icon(
                imageVector = GalleryIcons.PhotosTab,
                contentDescription = null,
                modifier = Modifier.size(34.dp),
                tint = palette.muted.copy(alpha = 0.45f),
            )
            if (album.coverIsVideo) {
                VideoBadge(
                    durationMs = 0L,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${album.itemCount} 项",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Spacer(Modifier.height(4.dp))
    }
}
