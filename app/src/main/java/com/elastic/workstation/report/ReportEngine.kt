package com.elastic.workstation.report

import com.elastic.workstation.model.AppSettings
import com.elastic.workstation.model.ModeDef
import com.elastic.workstation.model.ModeType
import com.elastic.workstation.model.Segment
import com.elastic.workstation.model.StateEntry
import com.elastic.workstation.util.dateTitle
import com.elastic.workstation.util.formatDuration
import com.elastic.workstation.util.formatTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

data class ModeTotal(val mode: ModeDef, val minutes: Int, val millis: Long)

data class DaySummary(
    val date: LocalDate,
    val modeTotals: List<ModeTotal>,
    val productiveMinutes: Int,
    val lightMinutes: Int,
    val lowMinutes: Int,
    val leisureMinutes: Int,
    val otherMinutes: Int,
    val trackedMinutes: Int,
    val entryCount: Int,
    val longestProductiveMinutes: Int,
    val stateCount: Int,
    val avgEnergy: Float?,
    val avgMood: Float?,
    val avgFocus: Float?,
    val avgStress: Float?,
    val avgSleepHours: Float?,
    val avgSleepQuality: Float?,
    val symptoms: List<String>,
    val moodTags: List<String>,
    val stateEntries: List<StateEntry>,
    val hasRunning: Boolean
)

object ReportEngine {

    fun compute(
        date: LocalDate,
        modes: List<ModeDef>,
        segments: List<Segment>,
        states: List<StateEntry>,
        now: Long
    ): DaySummary {
        val zone = ZoneId.systemDefault()
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val modeMap = modes.associateBy { it.id }

        val perModeMillis = LinkedHashMap<String, Long>()
        var longestProductive = 0L
        var entryCount = 0

        for (seg in segments) {
            val rawEnd = seg.end ?: now
            val s = max(seg.start, start)
            val e = minOf(rawEnd, end, now)
            if (e <= s) continue
            val dur = e - s
            perModeMillis[seg.modeId] = (perModeMillis[seg.modeId] ?: 0L) + dur
            entryCount++
            val mode = modeMap[seg.modeId]
            if (mode != null && mode.type == ModeType.PRODUCTIVE) {
                longestProductive = max(longestProductive, dur)
            }
        }

        val modeTotals = mutableListOf<ModeTotal>()
        for ((modeId, millis) in perModeMillis) {
            val mode = modeMap[modeId] ?: ModeDef(
                id = modeId,
                name = "未知模式",
                emoji = "❔",
                type = ModeType.OTHER,
                color = 0xFF8A8A82.toInt()
            )
            val minutes = (millis / 60000.0).roundToInt()
            if (minutes > 0) modeTotals.add(ModeTotal(mode, minutes, millis))
        }
        modeTotals.sortByDescending { it.minutes }

        var productive = 0
        var light = 0
        var low = 0
        var leisure = 0
        var other = 0
        for (t in modeTotals) {
            when (t.mode.type) {
                ModeType.PRODUCTIVE -> productive += t.minutes
                ModeType.LIGHT -> light += t.minutes
                ModeType.LOW -> low += t.minutes
                ModeType.LEISURE -> leisure += t.minutes
                ModeType.OTHER -> other += t.minutes
            }
        }
        val tracked = productive + light + low + leisure + other

        val dayStates = states.filter { it.time >= start && it.time < end }.sortedBy { it.time }

        fun averageInt(selector: (StateEntry) -> Int): Float? =
            if (dayStates.isEmpty()) null else dayStates.map { selector(it) }.average().toFloat()

        fun averageFloat(selector: (StateEntry) -> Float): Float? =
            if (dayStates.isEmpty()) null else dayStates.map { selector(it) }.average().toFloat()

        val sleepEntries = dayStates.filter { it.sleepHours > 0f }

        return DaySummary(
            date = date,
            modeTotals = modeTotals,
            productiveMinutes = productive,
            lightMinutes = light,
            lowMinutes = low,
            leisureMinutes = leisure,
            otherMinutes = other,
            trackedMinutes = tracked,
            entryCount = entryCount,
            longestProductiveMinutes = (longestProductive / 60000.0).roundToInt(),
            stateCount = dayStates.size,
            avgEnergy = averageInt { it.energy },
            avgMood = averageInt { it.mood },
            avgFocus = averageInt { it.focus },
            avgStress = averageInt { it.stress },
            avgSleepHours = if (sleepEntries.isEmpty()) null
            else sleepEntries.map { it.sleepHours }.average().toFloat(),
            avgSleepQuality = if (sleepEntries.isEmpty()) null
            else sleepEntries.map { it.sleepQuality }.average().toFloat(),
            symptoms = dayStates.flatMap { it.symptoms }.distinct(),
            moodTags = dayStates.flatMap { it.moodTags }.distinct(),
            stateEntries = dayStates,
            hasRunning = segments.any { it.end == null }
        )
    }

    fun localSuggestions(s: DaySummary, settings: AppSettings): List<String> {
        val suggestions = mutableListOf<String>()
        val focusGoal = settings.dailyFocusGoalMin.coerceAtLeast(1)
        val phoneLimit = settings.phoneLimitMin

        if (s.trackedMinutes == 0) {
            suggestions.add(
                if (s.stateCount == 0) {
                    "今天还没有记录。先从一个番茄钟或一条身心状态开始，让数据流动起来。"
                } else {
                    "记录了 ${s.stateCount} 条身心状态，但还没有模式记录。切换一个模式开始计时，或补录今天的时间段。"
                }
            )
            return suggestions
        }

        if (s.productiveMinutes >= focusGoal) {
            suggestions.add("高效投入 ${formatDuration(s.productiveMinutes)} ✓，已达成今日目标。记得中间安排短休息，避免硬撑。")
        } else if (s.productiveMinutes > 0) {
            val remain = focusGoal - s.productiveMinutes
            suggestions.add("离每日目标还差 ${formatDuration(remain)}。可以试着再完成一个 ${settings.pomodoroMin} 分钟的番茄钟。")
        }

        if (phoneLimit > 0 && s.leisureMinutes > phoneLimit) {
            suggestions.add("娱乐消耗 ${formatDuration(s.leisureMinutes)}，超过上限 ${formatDuration(phoneLimit)}。可以把手机放到视线之外，或换成一次短散步。")
        }

        if (s.lowMinutes > 0 && s.lowMinutes >= s.productiveMinutes && s.lowMinutes >= 20) {
            suggestions.add("低状态学习占了 ${formatDuration(s.lowMinutes)}。低状态时不必强迫高强度学习，可以改做复习、整理笔记这类轻量任务。")
        }

        s.avgSleepHours?.let { hours ->
            if (hours < 6.5f) {
                suggestions.add("平均睡眠 ${"%.1f".format(hours)} 小时，偏少。今晚尽量提前 30 分钟放下手机，恢复精力会更容易。")
            } else if (hours > 9f) {
                suggestions.add("睡眠偏多（${"%.1f".format(hours)} 小时），留意是否白天疲惫或作息紊乱。")
            }
        }

        s.avgEnergy?.let { energy ->
            if (energy <= 2.5f) {
                suggestions.add("平均精力偏低。今天优先安排重要任务，并给自己留出休息时间。")
            }
        }

        s.avgStress?.let { stress ->
            if (stress >= 3.5f) {
                suggestions.add("压力感偏高。试试 4-7-8 呼吸或 10 分钟散步，让身体先放松下来。")
            }
        }

        if (s.symptoms.isNotEmpty()) {
            suggestions.add("今天记录到身体信号：${s.symptoms.joinToString("、")}。适当拉伸、喝水，别忽视身体的需要。")
        }

        if (s.longestProductiveMinutes >= 90) {
            suggestions.add("有一段长达 ${formatDuration(s.longestProductiveMinutes)} 的连续高效投入，注意每隔 50~60 分钟起身活动一下。")
        }

        if (s.longestProductiveMinutes in 1..14 && s.productiveMinutes > 0) {
            suggestions.add("高效投入大多是短片段，可以试试关掉通知、只留一个任务，延长专注时长。")
        }

        if (symptomsNeedDoctor(s.symptoms)) {
            suggestions.add("不适症状持续或明显时，请及时就医咨询，本报告仅作自我观察参考。")
        }

        if (suggestions.isEmpty()) {
            suggestions.add("今天状态平稳，节奏不错。保持当前安排，明天继续。")
        }
        return suggestions
    }

    private fun symptomsNeedDoctor(symptoms: List<String>): Boolean =
        symptoms.any { it == "心慌" || it == "肠胃不适" }

    fun buildReportText(s: DaySummary, settings: AppSettings): String {
        val tips = localSuggestions(s, settings)
        val sb = StringBuilder()
        sb.appendLine("【模式记录】")
        sb.appendLine("日期：${dateTitle(s.date)}")
        sb.appendLine("记录总时长：${formatDuration(s.trackedMinutes)}（${s.entryCount} 段）")
        sb.appendLine("高效投入：${formatDuration(s.productiveMinutes)}（目标 ${formatDuration(settings.dailyFocusGoalMin)}）")
        sb.appendLine("轻量学习：${formatDuration(s.lightMinutes)}")
        sb.appendLine("低状态学习：${formatDuration(s.lowMinutes)}")
        sb.appendLine("娱乐消耗：${formatDuration(s.leisureMinutes)}")
        if (s.otherMinutes > 0) sb.appendLine("其他：${formatDuration(s.otherMinutes)}")
        sb.appendLine("各模式明细：")
        if (s.modeTotals.isEmpty()) {
            sb.appendLine("- 无")
        } else {
            for (t in s.modeTotals) {
                sb.appendLine("- ${t.mode.emoji} ${t.mode.name}（${t.mode.type.label}）：${formatDuration(t.minutes)}")
            }
        }
        sb.appendLine("最长连续高效投入：${formatDuration(s.longestProductiveMinutes)}")

        sb.appendLine()
        sb.appendLine("【身心状态】")
        if (s.stateCount == 0) {
            sb.appendLine("今日没有身心状态记录")
        } else {
            sb.appendLine("记录 ${s.stateCount} 次")
            s.avgEnergy?.let { sb.appendLine("平均精力：${"%.1f".format(it)} / 5") }
            s.avgMood?.let { sb.appendLine("平均心情：${"%.1f".format(it)} / 5") }
            s.avgFocus?.let { sb.appendLine("平均专注：${"%.1f".format(it)} / 5") }
            s.avgStress?.let { sb.appendLine("平均压力：${"%.1f".format(it)} / 5") }
            s.avgSleepHours?.let { sb.appendLine("平均睡眠时长：${"%.1f".format(it)} 小时") }
            s.avgSleepQuality?.let { sb.appendLine("平均睡眠质量：${"%.1f".format(it)} / 5") }
            if (s.moodTags.isNotEmpty()) sb.appendLine("情绪标签：${s.moodTags.joinToString("、")}")
            if (s.symptoms.isNotEmpty()) sb.appendLine("身体不适：${s.symptoms.joinToString("、")}")

            sb.appendLine("当天时间线：")
            for (st in s.stateEntries) {
                val extras = buildList {
                    if (st.moodTags.isNotEmpty()) add("情绪：${st.moodTags.joinToString("、")}")
                    if (st.symptoms.isNotEmpty()) add("不适：${st.symptoms.joinToString("、")}")
                    if (st.note.isNotBlank()) add("备注：${st.note}")
                }.joinToString("；")
                sb.appendLine(
                    "- ${formatTime(st.time)} 精力${st.energy} 心情${st.mood} 专注${st.focus} 压力${st.stress}" +
                        if (extras.isEmpty()) "" else "｜$extras"
                )
            }
        }

        sb.appendLine()
        sb.appendLine("【可参考的本地建议】")
        tips.forEachIndexed { i, t -> sb.appendLine("${i + 1}. $t") }
        return sb.toString()
    }
}
