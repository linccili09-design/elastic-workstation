package com.elastic.workstation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.elastic.workstation.UiState
import com.elastic.workstation.model.ModeType
import com.elastic.workstation.report.DaySummary
import com.elastic.workstation.report.ReportEngine
import com.elastic.workstation.util.dateShort
import com.elastic.workstation.util.dateTitle
import com.elastic.workstation.util.formatDuration
import com.elastic.workstation.util.formatTime
import com.elastic.workstation.util.weekdayLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max

private val CHART_COLORS = listOf(
    ModeType.PRODUCTIVE to Color(0xFF3F7D5A),
    ModeType.LIGHT to Color(0xFFC9A227),
    ModeType.LOW to Color(0xFF8E7AA6),
    ModeType.LEISURE to Color(0xFFD98E73),
    ModeType.OTHER to Color(0xFF9A9A92)
)

@Composable
fun ReportScreen(
    state: UiState,
    now: Long,
    initialDate: LocalDate,
    onGenerateAi: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit
) {
    val data = state.data
    val settings = state.settings
    val today = LocalDate.now()
    var date by remember(initialDate) { mutableStateOf(initialDate.coerceAtMost(today)) }
    val summary = ReportEngine.compute(date, data.modes, data.segments, data.states, now)
    val tips = ReportEngine.localSuggestions(summary, settings)
    val dateKey = date.toString()
    val aiReport = data.reports[dateKey]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 18.dp, bottom = 24.dp)
    ) {
        Text("今日报告", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(12.dp))
        DateStepper(
            date = date,
            onPrev = { date = date.minusDays(1) },
            onNext = { if (date < today) date = date.plusDays(1) }
        )
        Spacer(Modifier.height(18.dp))

        // 关键指标
        AppCard(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("高效投入", formatDuration(summary.productiveMinutes), Modifier.weight(1f))
                MetricTile("娱乐消耗", formatDuration(summary.leisureMinutes), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("记录总时长", formatDuration(summary.trackedMinutes), Modifier.weight(1f))
                MetricTile("低状态学习", formatDuration(summary.lowMinutes), Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            val goal = settings.dailyFocusGoalMin.coerceAtLeast(1)
            val progress = (summary.productiveMinutes.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "每日专注目标",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${summary.productiveMinutes} / $goal 分钟",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            ProgressBar(progress = progress, color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(16.dp))

        // 模式分布
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("模式分布")
            Spacer(Modifier.height(8.dp))
            if (summary.modeTotals.isEmpty()) {
                EmptyHint("这一天还没有模式记录")
            } else {
                val totalMillis = summary.modeTotals.sumOf { it.millis }.coerceAtLeast(1L)
                summary.modeTotals.forEach { t ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Dot(Color(t.mode.color), 8.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${t.mode.emoji} ${t.mode.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${formatDuration(t.minutes)} · ${(t.millis.toFloat() / totalMillis.toFloat() * 100f).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ProgressBar(
                        progress = t.millis.toFloat() / totalMillis.toFloat(),
                        color = Color(t.mode.color),
                        modifier = Modifier.fillMaxWidth(),
                        height = 6.dp
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 身心状态
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("身心状态", trailing = if (summary.stateCount > 0) "${summary.stateCount} 次记录" else null)
            Spacer(Modifier.height(8.dp))
            if (summary.stateCount == 0) {
                EmptyHint("这一天还没有身心状态记录")
            } else {
                val energy = summary.avgEnergy
                val mood = summary.avgMood
                val focus = summary.avgFocus
                val stress = summary.avgStress
                if (energy != null && mood != null && focus != null && stress != null) {
                    Text(
                        "精力 ${"%.1f".format(energy)} · 心情 ${"%.1f".format(mood)} · 专注 ${"%.1f".format(focus)} · 压力 ${"%.1f".format(stress)}（均值，满分 5）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                val sleepHours = summary.avgSleepHours
                val sleepQuality = summary.avgSleepQuality
                if (sleepHours != null && sleepQuality != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "睡眠 ${"%.1f".format(sleepHours)} 小时 · 质量 ${"%.1f".format(sleepQuality)} / 5",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (summary.moodTags.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "情绪标签：${summary.moodTags.joinToString("、")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (summary.symptoms.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "身体不适：${summary.symptoms.joinToString("、")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 本地建议
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("本地建议", trailing = "规则引擎")
            Spacer(Modifier.height(8.dp))
            tips.forEachIndexed { index, tip ->
                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(
                        "${index + 1}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(22.dp)
                    )
                    Text(
                        tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // AI 深度分析
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("AI 深度分析", trailing = if (settings.aiEnabled) "已开启" else "未开启")
            Spacer(Modifier.height(8.dp))
            if (!settings.aiEnabled) {
                Text(
                    "在设置中开启并填写大模型 API（OpenAI 兼容接口），即可获得更个性化的每日复盘。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                SoftButton("去设置开启 AI", onOpenSettings, Modifier.fillMaxWidth())
            } else {
                if (state.aiBusyFor == dateKey) {
                    Text(
                        "正在生成中，请稍候…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    SoftButton(
                        if (aiReport != null && aiReport.aiText.isNotBlank()) "重新生成 AI 分析" else "生成 AI 分析",
                        { onGenerateAi(date) },
                        Modifier.fillMaxWidth()
                    )
                }
                if (state.aiError.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        state.aiError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (aiReport != null && aiReport.aiText.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        aiReport.aiText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    val aiDate = Instant.ofEpochMilli(aiReport.aiAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    Text(
                        "生成于 ${dateShort(aiDate)} ${formatTime(aiReport.aiAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 近 7 天趋势
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("近 7 天趋势", trailing = "分钟 / 天")
            Spacer(Modifier.height(12.dp))
            val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
            val daySummaries = days.map { d ->
                ReportEngine.compute(d, data.modes, data.segments, data.states, now)
            }
            WeeklyChart(days = days, summaries = daySummaries, today = today)
            Spacer(Modifier.height(10.dp))
            ChartLegend()
        }
    }
}

@Composable
private fun WeeklyChart(days: List<LocalDate>, summaries: List<DaySummary>, today: LocalDate) {
    val maxTotal = max(1, summaries.maxOfOrNull { it.trackedMinutes } ?: 0)
    Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
        val slot = size.width / days.size
        val barWidth = slot * 0.48f
        val corner = CornerRadius(3.dp.toPx())
        summaries.forEachIndexed { index, s ->
            val x = index * slot + (slot - barWidth) / 2f
            var y = size.height
            val segments = listOf(
                s.productiveMinutes to CHART_COLORS[0].second,
                s.lightMinutes to CHART_COLORS[1].second,
                s.lowMinutes to CHART_COLORS[2].second,
                s.leisureMinutes to CHART_COLORS[3].second,
                s.otherMinutes to CHART_COLORS[4].second
            )
            segments.forEach { (minutes, color) ->
                if (minutes <= 0) return@forEach
                val h = (minutes.toFloat() / maxTotal.toFloat()) * size.height
                val top = y - h
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, top.coerceAtLeast(0f)),
                    size = Size(barWidth, h),
                    cornerRadius = corner
                )
                y = top
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        days.forEach { d ->
            val label = if (d == today) "今天" else weekdayLabel(d.dayOfWeek)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChartLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem("高效投入", CHART_COLORS[0].second)
            LegendItem("轻量学习", CHART_COLORS[1].second)
            LegendItem("低状态学习", CHART_COLORS[2].second)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem("娱乐消耗", CHART_COLORS[3].second)
            LegendItem("其他", CHART_COLORS[4].second)
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color, 8.dp)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
