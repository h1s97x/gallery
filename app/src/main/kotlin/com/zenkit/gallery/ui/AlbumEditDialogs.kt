package com.zenkit.gallery.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zenkit.gallery.domain.AlbumEditPolicy
import com.zenkit.gallery.ui.components.FilterPill
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

/**
 * 相册名输入弹窗：用于新建相册、重命名相册与移动目标输入。
 * suggestions 非空时同时展示可点选的已有相册名。
 */
@Composable
fun AlbumNameDialog(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
    suggestions: List<String> = emptyList(),
    isDuplicate: (String) -> Boolean = { false },
) {
    val palette = LocalGalleryPalette.current
    var name by remember { mutableStateOf(initialName) }
    val trimmed = name.trim()
    val error = AlbumEditPolicy.validateName(trimmed) ?: if (isDuplicate(trimmed)) "已存在同名相册" else null
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        title = { Text(text = title, color = palette.text) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= AlbumEditPolicy.MAX_NAME_LENGTH + 4) name = it },
                    singleLine = true,
                    isError = error != null,
                    label = { Text("相册名") },
                    supportingText = if (error != null) {
                        { Text(text = error) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "选择已有相册",
                        color = palette.muted,
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestions.forEach { option ->
                            FilterPill(
                                text = option,
                                selected = trimmed == option,
                                onClick = { name = option },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (error == null) onConfirm(trimmed) },
                enabled = error == null,
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}
