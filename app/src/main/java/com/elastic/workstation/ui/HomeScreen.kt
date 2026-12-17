package com.elastic.workstation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elastic.workstation.UiState
import com.elastic.workstation.model.ModeDef
import com.elastic.workstation.model.ModeType
import com.elastic.workstation.model.Segment
import com.elastic.workstation.report.ReportEngine
import com.elastic.workstation.util.dateShort
import com.elastic.workstation.util.dateTitle
import com.elastic.workstation.util.formatClock
import com.elastic.workstation.util.formatDurationCompact
import com.elastic.workstation.util.formatTime
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: UiState,
    now: Long,
    onToggleMode: (String) -> Unit,
    onStartPomodoro: (String) -> Unit,
    onFinish: () -> Unit,
    onAddManual: () -> Unit,
    onRecordState: () -> Unit,
    onOpenReport: (LocalDate) -> Unit,
    onOpenRecords: () -> Unit
) {
    val data = state.data
    val settings = state.settings
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val summary = ReportEngine.compute(today, data.modes, data.segments, data.states, now)
    val running = data.segments.firstOrNull { it.end == null }
    val todaySegments = data.segments
        .filter { (it.end ?: now) > dayStart && it.start < dayEnd }
        .sortedBy { it.start }
    val focusMode = data.modes.firstOrNull { it.type == ModeType.PRODUCTIVE } ?: data.modes.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 18.dp, bottom = 24.dp)
    ) {
        // 标题
        Text("弹性工位", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(4.dp))
        Text(
            dateTitle(today),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        // 当前计时
        AppCard(Modifier.fillMaxWidth()) {
            if (running != null) {
                val mode = data.modes.firstOrNull { it.id == running.modeId } ?: ModeDef(
                    id = running.modeId, name = "未知模式", emoji = "❔",
                    type = ModeType.OTHER, color = 0xFF8A8A82.toInt()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(Color(mode.color), 12.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "正在 · ${mode.emoji} ${mode.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    formatClock((now - running.start).coerceAtLeast(0L)),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "开始于 ${formatTime(running.start)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val plannedEnd = running.plannedEnd
                if (plannedEnd != null) {
                    Spacer(Modifier.height(12.dp))
                    val total = (plannedEnd - running.start).coerceAtLeast(1L)
                    val remaining = (plannedEnd - now).coerceAtLeast(0L)
                    Text(
                        "🍅 还剩 ${formatClock(remaining)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    ProgressBar(
                        progress = 1f - remaining.toFloat() / total.toFloat(),
                        color = Color(mode.color),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton("结束", onFinish, Modifier.weight(1f))
                    SoftButton("🍅 番茄钟", { onStartPomodoro(running.modeId) }, Modifier.weight(1f))
                }
            } else {
                Text("当前空闲", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(6.dp))
                Text(
                    "点击下方模式开始记录，或补录一段时间。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionHeader("模式切换", trailing = "点击开始 · 再点结束")
        Spacer(Modifier.height(10.dp))

        data.modes.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { mode ->
                    val minutes = summary.modeTotals.firstOrNull { it.mode.id == mode.id }?.minutes ?: 0
                    ModeTile(
                        mode = mode,
                        minutes = minutes,
                        running = running?.modeId == mode.id,
                        onClick = { onToggleMode(mode.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }

        // 快捷操作
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            SoftButton("＋ 补录", onAddManual, Modifier.weight(1f))
            SoftButton("记录状态", onRecordState, Modifier.weight(1f))
            if (focusMode != null) {
                SoftButton("🍅 番茄钟", { onStartPomodoro(focusMode.id) }, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionHeader("今日概览")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("高效投入", formatDurationCompact(summary.productiveMinutes), Modifier.weight(1f))
            MetricTile("娱乐消耗", formatDurationCompact(summary.leisureMinutes), Modifier.weight(1f))
            MetricTile("低状态", formatDurationCompact(summary.lowMinutes), Modifier.weight(1f))
        }

        Spacer(Modifier.height(22.dp))

        // 今日建议
        AppCard(Modifier.fillMaxWidth()) {
            val tips = ReportEngine.localSuggestions(summary, settings)
            SectionHeader("今日建议", trailing = "本地规则")
            Spacer(Modifier.height(8.dp))
            tips.take(2).forEach { tip ->
                Row(modifier = Modifier.padding(vertical = 3.dp)) {
                    Text("·", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            SoftButton("查看完整报告 →", { onOpenReport(today) }, Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(16.dp))

        // 最近身心状态
        val latestState = data.states.maxByOrNull { it.time }
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader(
                "最近的你",
                trailing = latestState?.let {
                    val date = java.time.Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate()
                    if (date == today) formatTime(it.time) else "${dateShort(date)} ${formatTime(it.time)}"
                }
            )
            Spacer(Modifier.height(8.dp))
            if (latestState == null) {
                EmptyHint("还没有身心状态记录")
            } else {
                Text(
                    "精力 ${latestState.energy} · 心情 ${latestState.mood} · 专注 ${latestState.focus} · 压力 ${latestState.stress}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (latestState.moodTags.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "情绪：${latestState.moodTags.joinToString("、")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (latestState.symptoms.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "不适：${latestState.symptoms.joinToString("、")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (latestState.note.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        latestState.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SoftButton("记录此刻状态", onRecordState, Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(16.dp))

        // 今日时间线
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("今日时间线", trailing = "${todaySegments.size} 段")
            Spacer(Modifier.height(4.dp))
            if (todaySegments.isEmpty()) {
                EmptyHint("今天还没有时间段记录")
            } else {
                todaySegments.forEach { seg ->
                    val mode = data.modes.firstOrNull { it.id == seg.modeId }
                    TimelineRow(mode, seg, now)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "查看全部记录 →",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenRecords)
                    .padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun ModeTile(
    mode: ModeDef,
    minutes: Int,
    running: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(mode.color)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (running) accent.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surface
            )
            .border(
                width = if (running) 1.5.dp else 1.dp,
                color = if (running) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(mode.emoji, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            if (running) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            mode.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "今日 ${formatDurationCompact(minutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (running) {
                Spacer(Modifier.width(6.dp))
                Text("进行中", style = MaterialTheme.typography.labelSmall, color = accent)
            }
        }
    }
}

@Composable
private fun TimelineRow(mode: ModeDef?, seg: Segment, now: Long) {
    val end = seg.end ?: now
    val minutes = ((end - seg.start).coerceAtLeast(0L) / 60000.0).roundToInt()
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Dot(Color(mode?.color ?: 0xFF8A8A82.toInt()), 8.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${mode?.emoji ?: "❔"} ${mode?.name ?: "未知模式"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "${formatTime(seg.start)} – ${if (seg.end == null) "进行中" else formatTime(end)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            formatDurationCompact(minutes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
