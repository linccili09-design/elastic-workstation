package com.elastic.workstation.model

enum class ModeType(val label: String) {
    PRODUCTIVE("高效投入"),
    LIGHT("轻量学习"),
    LOW("低状态学习"),
    LEISURE("娱乐消耗"),
    OTHER("其他")
}

data class ModeDef(
    val id: String,
    val name: String,
    val emoji: String,
    val type: ModeType,
    val color: Int
)

data class Segment(
    val id: String,
    val modeId: String,
    val start: Long,
    val end: Long?,
    val plannedEnd: Long? = null,
    val note: String = ""
)

data class StateEntry(
    val id: String,
    val time: Long,
    val energy: Int,
    val mood: Int,
    val focus: Int,
    val stress: Int,
    val sleepHours: Float,
    val sleepQuality: Int,
    val symptoms: List<String>,
    val moodTags: List<String>,
    val note: String = ""
)

data class DayReport(
    val date: String,
    val aiText: String = "",
    val aiAt: Long = 0L
)

data class AppSettings(
    val themeMode: String = "system",
    val dailyFocusGoalMin: Int = 240,
    val phoneLimitMin: Int = 120,
    val pomodoroMin: Int = 25,
    val aiEnabled: Boolean = false,
    val aiBaseUrl: String = "https://api.deepseek.com/v1",
    val aiModel: String = "deepseek-chat",
    val aiKey: String = ""
)

data class AppData(
    val modes: List<ModeDef> = defaultModes(),
    val segments: List<Segment> = emptyList(),
    val states: List<StateEntry> = emptyList(),
    val reports: Map<String, DayReport> = emptyMap()
)

fun defaultModes(): List<ModeDef> = listOf(
    ModeDef("experiment", "实验", "🧪", ModeType.PRODUCTIVE, 0xFF6C7BD9.toInt()),
    ModeDef("phone", "玩手机", "📱", ModeType.LEISURE, 0xFFD98E73.toInt()),
    ModeDef("focus", "专注学习", "🎯", ModeType.PRODUCTIVE, 0xFF3F7D5A.toInt()),
    ModeDef("light", "轻量学习", "🌿", ModeType.LIGHT, 0xFFC9A227.toInt()),
    ModeDef("low", "学习状态很差", "😵", ModeType.LOW, 0xFF8E7AA6.toInt())
)
