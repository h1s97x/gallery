package com.zenkit.gallery.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.zenkit.gallery.domain.DateIndexYear
import com.zenkit.gallery.domain.TimelineGrouper
import com.zenkit.gallery.ui.components.FilterPill
import com.zenkit.gallery.ui.theme.LocalGalleryPalette

/** 按日期定位弹窗：先选年份与月份，再点具体日期跳转到日视图对应分组。 */
@Composable
fun DateJumpDialog(
    index: List<DateIndexYear>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalGalleryPalette.current
    var selectedYear by remember(index) { mutableStateOf(index.firstOrNull()?.year) }
    var selectedMonth by remember(index) { mutableStateOf(index.firstOrNull()?.months?.firstOrNull()?.month) }
    val yearEntry = index.firstOrNull { it.year == selectedYear } ?: index.firstOrNull()
    val monthEntry = yearEntry?.months?.firstOrNull { it.month == selectedMonth } ?: yearEntry?.months?.firstOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        title = { Text(text = "按日期定位", style = MaterialTheme.typography.titleMedium, color = palette.text) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (yearEntry == null) {
                    Text(
                        text = "当前列表还没有可定位的日期",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        index.forEach { year ->
                            FilterPill(
                                text = "${year.year}年",
                                selected = year.year == yearEntry.year,
                                onClick = {
                                    selectedYear = year.year
                                    selectedMonth = year.months.firstOrNull()?.month
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        yearEntry.months.forEach { month ->
                            FilterPill(
                                text = "${month.month}月",
                                selected = month.month == monthEntry?.month,
                                onClick = { selectedMonth = month.month },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                        items(monthEntry?.days.orEmpty(), key = { it.epochDay }) { day ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPick(day.epochDay) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${day.date.year}年${day.date.monthValue}月${day.date.dayOfMonth}日 " +
                                        TimelineGrouper.weekday(day.date.dayOfWeek),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.text,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${day.count} 项",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}
