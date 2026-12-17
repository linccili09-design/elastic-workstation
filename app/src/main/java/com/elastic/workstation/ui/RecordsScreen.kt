package com.elastic.workstation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.elastic.workstation.UiState
import com.elastic.workstation.model.ModeDef
import com.elastic.workstation.model.Segment
import com.elastic.workstation.model.StateEntry
import com.elastic.workstation.util.formatDurationCompact
import com.elastic.workstation.util.formatTime
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun RecordsScreen(
    state: UiState,
    now: Long,
    onAddManual: () -> Unit,
    onEditSegment: (Segment) -> Unit,
    onDeleteSegment: (Segment) -> Unit,
    onRecordState: () -> Unit,
    onEditState: (StateEntry) -> Unit,
    onDeleteState: (StateEntry) -> Unit
) {
    val data = state.data
    var date by remember { mutableStateOf(LocalDate.now()) }
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    val daySegments = data.segments
        .filter { (it.end ?: now) > dayStart && it.start < dayEnd }
        .sortedByDescending { it.start }
    val dayStates = data.states
        .filter { it.time >= dayStart && it.time < dayEnd }
        .sortedByDescending { it.time }

    var pendingDeleteSegment by remember { mutableStateOf<Segment?>(null) }
    var pendingDeleteState by remember { mutableStateOf<StateEntry?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 18.dp, bottom = 24.dp)
    ) {
        Text("记录清单", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(12.dp))
        DateStepper(
            date = date,
            onPrev = { date = date.minusDays(1) },
            onNext = { if (date < today) date = date.plusDays(1) }
        )
        Spacer(Modifier.height(18.dp))

        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("时间段", trailing = "${daySegments.size} 段")
            Spacer(Modifier.height(4.dp))
            if (daySegments.isEmpty()) {
                EmptyHint("这一天还没有时间段记录")
            } else {
                daySegments.forEach { seg ->
                    val mode = data.modes.firstOrNull { it.id == seg.modeId }
                    SegmentItem(
                        seg = seg,
                        mode = mode,
                        now = now,
                        onEdit = { onEditSegment(seg) },
                        onDelete = { pendingDeleteSegment = seg }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SoftButton("＋ 补录时间段", onAddManual, Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(16.dp))

        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("身心状态", trailing = "${dayStates.size} 条")
            Spacer(Modifier.height(4.dp))
            if (dayStates.isEmpty()) {
                EmptyHint("这一天还没有身心状态记录")
            } else {
                dayStates.forEach { entry ->
                    StateItem(
                        entry = entry,
                        onEdit = { onEditState(entry) },
                        onDelete = { pendingDeleteState = entry }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SoftButton("记录此刻状态", onRecordState, Modifier.fillMaxWidth())
        }
    }

    pendingDeleteSegment?.let { seg ->
        ConfirmDialog(
            title = "删除时间段",
            text = "确定删除这条时间段记录吗？删除后无法恢复。",
            confirmText = "删除",
            onConfirm = {
                onDeleteSegment(seg)
                pendingDeleteSegment = null
            },
            onDismiss = { pendingDeleteSegment = null }
        )
    }

    pendingDeleteState?.let { entry ->
        ConfirmDialog(
            title = "删除状态记录",
            text = "确定删除这条身心状态记录吗？删除后无法恢复。",
            confirmText = "删除",
            onConfirm = {
                onDeleteState(entry)
                pendingDeleteState = null
            },
            onDismiss = { pendingDeleteState = null }
        )
    }
}

@Composable
private fun SegmentItem(
    seg: Segment,
    mode: ModeDef?,
    now: Long,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val end = seg.end ?: now
    val minutes = ((end - seg.start).coerceAtLeast(0L) / 60000.0).roundToInt()
    val editable = seg.end != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = editable, onClick = onEdit)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Dot(Color(mode?.color ?: 0xFF8A8A82.toInt()), 10.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${mode?.emoji ?: "❔"} ${mode?.name ?: "未知模式"}" + if (seg.end == null) " · 进行中" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "${formatTime(seg.start)} – ${if (seg.end == null) "现在" else formatTime(end)} · ${formatDurationCompact(minutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (seg.note.isNotBlank()) {
                Text(
                    "备注：${seg.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (editable) {
            Text(
                "删除",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDelete)
                    .padding(8.dp)
            )
        }
    }
}

@Composable
private fun StateItem(
    entry: StateEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onEdit)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "精力 ${entry.energy} · 心情 ${entry.mood} · 专注 ${entry.focus} · 压力 ${entry.stress}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                buildString {
                    append(formatTime(entry.time))
                    if (entry.sleepHours > 0f) {
                        append(" · 睡眠 ${"%.1f".format(entry.sleepHours)}h 质量 ${entry.sleepQuality}/5")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (entry.moodTags.isNotEmpty()) {
                Text(
                    "情绪：${entry.moodTags.joinToString("、")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.symptoms.isNotEmpty()) {
                Text(
                    "不适：${entry.symptoms.joinToString("、")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.note.isNotBlank()) {
                Text(
                    entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            "删除",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDelete)
                .padding(8.dp)
        )
    }
}
