package com.elastic.workstation.data

import android.content.Context
import android.content.SharedPreferences
import com.elastic.workstation.model.AppData
import com.elastic.workstation.model.AppSettings
import com.elastic.workstation.model.DayReport
import com.elastic.workstation.model.ModeDef
import com.elastic.workstation.model.ModeType
import com.elastic.workstation.model.Segment
import com.elastic.workstation.model.StateEntry
import com.elastic.workstation.model.defaultModes
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class Storage(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("elastic_prefs", Context.MODE_PRIVATE)
    private val dataFile = File(appContext.filesDir, "elastic_data.json")

    fun loadData(): AppData {
        if (!dataFile.exists()) return AppData()
        return try {
            parseData(dataFile.readText(Charsets.UTF_8)) ?: AppData()
        } catch (e: Exception) {
            AppData()
        }
    }

    fun saveData(data: AppData) {
        try {
            dataFile.writeText(exportJson(data), Charsets.UTF_8)
        } catch (_: Exception) {
            // 存储失败时保留内存中的数据，不中断使用
        }
    }

    fun loadSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            themeMode = prefs.getString("themeMode", d.themeMode) ?: d.themeMode,
            dailyFocusGoalMin = prefs.getInt("dailyFocusGoalMin", d.dailyFocusGoalMin),
            phoneLimitMin = prefs.getInt("phoneLimitMin", d.phoneLimitMin),
            pomodoroMin = prefs.getInt("pomodoroMin", d.pomodoroMin),
            aiEnabled = prefs.getBoolean("aiEnabled", d.aiEnabled),
            aiBaseUrl = prefs.getString("aiBaseUrl", d.aiBaseUrl) ?: d.aiBaseUrl,
            aiModel = prefs.getString("aiModel", d.aiModel) ?: d.aiModel,
            aiKey = prefs.getString("aiKey", d.aiKey) ?: d.aiKey
        )
    }

    fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putString("themeMode", s.themeMode)
            .putInt("dailyFocusGoalMin", s.dailyFocusGoalMin)
            .putInt("phoneLimitMin", s.phoneLimitMin)
            .putInt("pomodoroMin", s.pomodoroMin)
            .putBoolean("aiEnabled", s.aiEnabled)
            .putString("aiBaseUrl", s.aiBaseUrl)
            .putString("aiModel", s.aiModel)
            .putString("aiKey", s.aiKey)
            .apply()
    }

    fun exportJson(data: AppData): String {
        val root = JSONObject()
        root.put("schema", 1)

        val modes = JSONArray()
        data.modes.forEach { m ->
            modes.put(JSONObject().apply {
                put("id", m.id)
                put("name", m.name)
                put("emoji", m.emoji)
                put("type", m.type.name)
                put("color", m.color)
            })
        }
        root.put("modes", modes)

        val segments = JSONArray()
        data.segments.forEach { s ->
            segments.put(JSONObject().apply {
                put("id", s.id)
                put("modeId", s.modeId)
                put("start", s.start)
                if (s.end == null) put("end", JSONObject.NULL) else put("end", s.end)
                if (s.plannedEnd == null) put("plannedEnd", JSONObject.NULL) else put("plannedEnd", s.plannedEnd)
                put("note", s.note)
            })
        }
        root.put("segments", segments)

        val states = JSONArray()
        data.states.forEach { st ->
            states.put(JSONObject().apply {
                put("id", st.id)
                put("time", st.time)
                put("energy", st.energy)
                put("mood", st.mood)
                put("focus", st.focus)
                put("stress", st.stress)
                put("sleepHours", st.sleepHours.toDouble())
                put("sleepQuality", st.sleepQuality)
                put("symptoms", JSONArray(st.symptoms))
                put("moodTags", JSONArray(st.moodTags))
                put("note", st.note)
            })
        }
        root.put("states", states)

        val reports = JSONArray()
        data.reports.values.forEach { r ->
            reports.put(JSONObject().apply {
                put("date", r.date)
                put("aiText", r.aiText)
                put("aiAt", r.aiAt)
            })
        }
        root.put("reports", reports)

        return root.toString(2)
    }

    fun parseData(json: String): AppData? {
        return try {
            val root = JSONObject(json)
            if (!root.has("modes") && !root.has("segments") && !root.has("states")) return null

            val modes = mutableListOf<ModeDef>()
            root.optJSONArray("modes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    if (id.isBlank()) continue
                    val name = o.optString("name", "未命名")
                    val emoji = o.optString("emoji", "•").ifBlank { "•" }
                    val type = runCatching { ModeType.valueOf(o.optString("type", "OTHER")) }
                        .getOrDefault(ModeType.OTHER)
                    val color = o.optInt("color", 0xFF8A8A82.toInt())
                    modes.add(ModeDef(id, name, emoji, type, color))
                }
            }

            val segments = mutableListOf<Segment>()
            root.optJSONArray("segments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val modeId = o.optString("modeId")
                    if (id.isBlank() || modeId.isBlank()) continue
                    val start = o.optLong("start", 0L)
                    if (start <= 0L) continue
                    val end = if (o.isNull("end")) null else o.optLong("end")
                    val plannedEnd = if (o.isNull("plannedEnd")) null else o.optLong("plannedEnd")
                    segments.add(
                        Segment(
                            id = id,
                            modeId = modeId,
                            start = start,
                            end = end,
                            plannedEnd = plannedEnd,
                            note = o.optString("note", "")
                        )
                    )
                }
            }

            val states = mutableListOf<StateEntry>()
            root.optJSONArray("states")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    if (id.isBlank()) continue
                    val symptoms = mutableListOf<String>()
                    o.optJSONArray("symptoms")?.let { a ->
                        for (j in 0 until a.length()) a.optString(j).takeIf { it.isNotBlank() }?.let { symptoms.add(it) }
                    }
                    val moodTags = mutableListOf<String>()
                    o.optJSONArray("moodTags")?.let { a ->
                        for (j in 0 until a.length()) a.optString(j).takeIf { it.isNotBlank() }?.let { moodTags.add(it) }
                    }
                    states.add(
                        StateEntry(
                            id = id,
                            time = o.optLong("time", 0L),
                            energy = o.optInt("energy", 3).coerceIn(1, 5),
                            mood = o.optInt("mood", 3).coerceIn(1, 5),
                            focus = o.optInt("focus", 3).coerceIn(1, 5),
                            stress = o.optInt("stress", 3).coerceIn(1, 5),
                            sleepHours = o.optDouble("sleepHours", 0.0).toFloat().coerceIn(0f, 24f),
                            sleepQuality = o.optInt("sleepQuality", 3).coerceIn(1, 5),
                            symptoms = symptoms,
                            moodTags = moodTags,
                            note = o.optString("note", "")
                        )
                    )
                }
            }

            val reports = mutableMapOf<String, DayReport>()
            root.optJSONArray("reports")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val date = o.optString("date")
                    if (date.isBlank()) continue
                    reports[date] = DayReport(
                        date = date,
                        aiText = o.optString("aiText", ""),
                        aiAt = o.optLong("aiAt", 0L)
                    )
                }
            }

            AppData(
                modes = if (modes.isEmpty()) defaultModes() else modes,
                segments = segments,
                states = states,
                reports = reports
            )
        } catch (e: Exception) {
            null
        }
    }
}
