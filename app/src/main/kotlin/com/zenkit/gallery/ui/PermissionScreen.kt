package com.zenkit.gallery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.gallery.ui.components.GalleryIcons
import com.zenkit.gallery.ui.theme.GalleryShapes
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

/** 无权限时的引导页：说明用途 + 申请权限 + 被拒后引导去系统设置。 */
@Composable
fun PermissionScreen(
    denied: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGalleryPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(palette.accentSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GalleryIcons.PhotosTab,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = palette.onAccentSoft,
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "需要照片和视频权限",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "「相册」需要读取本机照片和视频，才能展示时间线和相册。所有内容只在本机读取，不会上传，也不会联网。",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onRequest,
                shape = GalleryShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 38.dp, vertical = 13.dp),
            ) {
                Text(
                    text = if (denied) "重新授权" else "允许访问相册",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (denied) {
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onOpenSettings) {
                    Text(
                        text = "前往系统设置开启权限",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onAccentSoft,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "如果系统不再弹出授权窗口，请到系统设置 → 应用 → 相册 → 权限中开启。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "无网络权限 · 无账号 · 不收集任何数据",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted.copy(alpha = 0.85f),
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
