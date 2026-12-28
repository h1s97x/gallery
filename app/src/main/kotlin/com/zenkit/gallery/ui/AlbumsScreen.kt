package com.zenkit.gallery.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.gallery.domain.Album
import com.zenkit.gallery.ui.components.EmptyState
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.components.LoadingBlock
import com.zenkit.gallery.ui.components.LocalImageLoader
import com.zenkit.gallery.ui.components.RoundIconButton
import com.zenkit.gallery.ui.components.VideoBadge
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

@Composable
fun AlbumsScreen(
    state: GalleryUiState,
    onOpenAlbum: (Album) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "相册",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (state.albumsLoaded) "${state.albums.size} 个相册" else "正在整理…",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            RoundIconButton(
                icon = GalleryIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
            )
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                !state.albumsLoaded -> LoadingBlock("正在整理相册…")
                state.albums.isEmpty() -> EmptyState(
                    icon = GalleryIcons.AlbumsTab,
                    title = "暂无相册",
                    description = "手机里有照片或视频后，会自动按文件夹整理成相册",
                    modifier = Modifier.padding(bottom = 60.dp),
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(items = state.albums, key = { it.bucketId }) { album ->
                        AlbumCard(album = album, onClick = { onOpenAlbum(album) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumCard(album: Album, onClick: () -> Unit) {
    val palette = LocalGalleryPalette.current
    val loader = LocalImageLoader.current
    val cover by produceState<ImageBitmap?>(
        initialValue = loader.peekThumb(album.coverId, album.coverIsVideo)?.asImageBitmap(),
        album.coverId,
        album.coverIsVideo,
    ) {
        value = loader.loadThumb(album.coverId, album.coverIsVideo)?.asImageBitmap()
    }
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(palette.thumbPlaceholder),
        ) {
            if (cover != null) {
                Image(
                    bitmap = cover!!,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = GalleryIcons.PhotosTab,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = palette.muted.copy(alpha = 0.45f),
                    )
                }
            }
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
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = "${album.itemCount} 项",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
