package com.elastic.workstation

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.elastic.workstation.ai.AiClient
import com.elastic.workstation.data.Storage
import com.elastic.workstation.model.AppData
import com.elastic.workstation.model.AppSettings
import com.elastic.workstation.model.DayReport
import com.elastic.workstation.model.ModeDef
import com.elastic.workstation.model.ModeType
import com.elastic.workstation.model.Segment
import com.elastic.workstation.model.StateEntry
import com.elastic.workstation.report.ReportEngine
import com.elastic.workstation.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

data class UiState(
    val data: AppData = AppData(),
    val settings: AppSettings = AppSettings(),
    val aiBusyFor: String? = null,
    val aiError: String = "",
    val message: String = ""
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = Storage(application)
    private val lock = Any()
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    init {
        _ui.value = UiState(
            data = storage.loadData(),
            settings = storage.loadSettings()
        )
    }

    private fun newId(): String = UUID.randomUUID().toString()

    private fun mutateData(transform: (AppData) -> AppData): AppData = synchronized(lock) {
        val next = transform(_ui.value.data)
        storage.saveData(next)
        _ui.update { it.copy(data = next) }
        next
    }

    fun clearMessage() {
        _ui.update { it.copy(message = "") }
    }

    private fun showMessage(text: String) {
        _ui.update { it.copy(message = text) }
    }

    // ---------- 模式计时 ----------

    fun toggleMode(modeId: String) {
        val now = System.currentTimeMillis()
        var msg = ""
        mutateData { d ->
            val running = d.segments.firstOrNull { it.end == null }
            val modeName = d.modes.firstOrNull { it.id == modeId }?.name ?: "模式"
            if (running != null && running.modeId == modeId) {
                val min = ((now - running.start).coerceAtLeast(0L) / 60000.0).roundToInt()
                msg = "结束「$modeName」，持续 ${formatDuration(min)}"
                d.copy(segments = d.segments.map { s -> if (s.id == running.id) s.copy(end = now) else s })
            } else {
                msg = "开始「$modeName」"
                val closed = d.segments.map { s -> if (s.end == null) s.copy(end = now) else s }
                d.copy(
                    segments = closed + Segment(id = newId(), modeId = modeId, start = now, end = null)
                )
            }
        }
        showMessage(msg)
    }

    fun startPomodoro(modeId: String) {
        val now = System.currentTimeMillis()
        val plannedMin = _ui.value.settings.pomodoroMin.coerceAtLeast(1)
        val plannedEnd = now + plannedMin * 60000L
        var modeName = "模式"
        mutateData { d ->
            modeName = d.modes.firstOrNull { it.id == modeId }?.name ?: "模式"
            val closed = d.segments.map { s -> if (s.end == null) s.copy(end = now) else s }
            d.copy(
                segments = closed + Segment(
                    id = newId(),
                    modeId = modeId,
                    start = now,
                    end = null,
                    plannedEnd = plannedEnd
                )
            )
        }
        showMessage("开始 ${plannedMin} 分钟番茄钟：$modeName")
    }

    fun finishCurrent() {
        val now = System.currentTimeMillis()
        var msg = "没有进行中的记录"
        mutateData { d ->
            val running = d.segments.firstOrNull { it.end == null } ?: return@mutateData d
            val name = d.modes.firstOrNull { it.id == running.modeId }?.name ?: "模式"
            val min = ((now - running.start).coerceAtLeast(0L) / 60000.0).roundToInt()
            msg = "结束「$name」，持续 ${formatDuration(min)}"
            d.copy(segments = d.segments.map { s -> if (s.id == running.id) s.copy(end = now) else s })
        }
        showMessage(msg)
    }

    fun onTick() {
        val now = System.currentTimeMillis()
        val running = _ui.value.data.segments.firstOrNull { it.end == null } ?: return
        val plannedEnd = running.plannedEnd ?: return
        if (now < plannedEnd) return
        var msg = "🍅 番茄钟完成"
        mutateData { d ->
            val r = d.segments.firstOrNull { it.id == running.id && it.end == null }
                ?: return@mutateData d
            val name = d.modes.firstOrNull { it.id == r.modeId }?.name ?: "模式"
            val min = ((plannedEnd - r.start).coerceAtLeast(0L) / 60000.0).roundToInt()
            msg = "🍅 番茄钟完成：$name ${formatDuration(min)}"
            d.copy(segments = d.segments.map { s -> if (s.id == r.id) s.copy(end = plannedEnd) else s })
        }
        showMessage(msg)
    }

    // ---------- 时间段管理 ----------

    fun addManualSegment(modeId: String, start: Long, end: Long, note: String): Boolean {
        if (end <= start) {
            showMessage("结束时间必须晚于开始时间")
            return false
        }
        if (end - start > 24 * 3600_000L) {
            showMessage("单个时间段不能超过 24 小时")
            return false
        }
        mutateData { d ->
            d.copy(
                segments = d.segments + Segment(
                    id = newId(),
                    modeId = modeId,
                    start = start,
                    end = end,
                    note = note.trim()
                )
            )
        }
        showMessage("已补录时间段")
        return true
    }

    fun updateSegment(seg: Segment) {
        val end = seg.end
        if (end == null || end <= seg.start) {
            showMessage("时间范围无效")
            return
        }
        mutateData { d ->
            d.copy(
                segments = d.segments.map { s ->
                    if (s.id == seg.id && s.end != null) {
                        s.copy(modeId = seg.modeId, start = seg.start, end = end, note = seg.note.trim())
                    } else {
                        s
                    }
                }
            )
        }
        showMessage("已更新时间段")
    }

    fun deleteSegment(id: String) {
        val seg = _ui.value.data.segments.firstOrNull { it.id == id } ?: return
        if (seg.end == null) {
            showMessage("进行中的记录请先结束再删除")
            return
        }
        mutateData { d -> d.copy(segments = d.segments.filterNot { it.id == id }) }
        showMessage("已删除时间段")
    }

    // ---------- 身心状态 ----------

    fun addState(
        energy: Int,
        mood: Int,
        focus: Int,
        stress: Int,
        sleepHours: Float,
        sleepQuality: Int,
        symptoms: List<String>,
        moodTags: List<String>,
        note: String
    ) {
        mutateData { d ->
            d.copy(
                states = d.states + StateEntry(
                    id = newId(),
                    time = System.currentTimeMillis(),
                    energy = energy.coerceIn(1, 5),
                    mood = mood.coerceIn(1, 5),
                    focus = focus.coerceIn(1, 5),
                    stress = stress.coerceIn(1, 5),
                    sleepHours = sleepHours.coerceIn(0f, 24f),
                    sleepQuality = sleepQuality.coerceIn(1, 5),
                    symptoms = symptoms,
                    moodTags = moodTags,
                    note = note.trim()
                )
            )
        }
        showMessage("已记录身心状态")
    }

    fun updateState(entry: StateEntry) {
        mutateData { d ->
            d.copy(states = d.states.map { if (it.id == entry.id) entry else it })
        }
        showMessage("已更新状态记录")
    }

    fun deleteState(id: String) {
        mutateData { d -> d.copy(states = d.states.filterNot { it.id == id }) }
        showMessage("已删除状态记录")
    }

    // ---------- 模式管理 ----------

    fun addMode(name: String, emoji: String, type: ModeType, color: Int) {
        val n = name.trim()
        if (n.isEmpty()) {
            showMessage("模式名称不能为空")
            return
        }
        mutateData { d ->
            d.copy(modes = d.modes + ModeDef(id = newId(), name = n, emoji = emoji.ifBlank { "•" }, type = type, color = color))
        }
        showMessage("已新增模式「$n」")
    }

    fun updateMode(mode: ModeDef) {
        val n = mode.name.trim()
        if (n.isEmpty()) {
            showMessage("模式名称不能为空")
            return
        }
        mutateData { d ->
            d.copy(modes = d.modes.map { if (it.id == mode.id) mode.copy(name = n, emoji = mode.emoji.ifBlank { "•" }) else it })
        }
        showMessage("已更新模式")
    }

    fun deleteMode(modeId: String) {
        val cur = _ui.value.data
        if (cur.modes.size <= 1) {
            showMessage("至少保留一个模式")
            return
        }
        if (cur.segments.any { it.modeId == modeId }) {
            showMessage("该模式已有记录，不能删除，可以改名或换图标")
            return
        }
        mutateData { d -> d.copy(modes = d.modes.filterNot { it.id == modeId }) }
        showMessage("已删除模式")
    }

    // ---------- 设置 ----------

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        synchronized(lock) {
            val next = transform(_ui.value.settings)
            storage.saveSettings(next)
            _ui.update { it.copy(settings = next) }
        }
    }

    // ---------- AI ----------

    fun generateAiReport(date: LocalDate) {
        val st = _ui.value
        if (st.aiBusyFor != null) return
        val dateKey = date.toString()
        val summary = ReportEngine.compute(date, st.data.modes, st.data.segments, st.data.states, System.currentTimeMillis())
        val dayText = ReportEngine.buildReportText(summary, st.settings)
        _ui.update { it.copy(aiBusyFor = dateKey, aiError = "") }
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) { AiClient.generateReport(st.settings, dayText) }
                synchronized(lock) {
                    val cur = _ui.value.data
                    val next = cur.copy(
                        reports = cur.reports + (dateKey to DayReport(dateKey, text, System.currentTimeMillis()))
                    )
                    storage.saveData(next)
                    _ui.update { it.copy(data = next, aiBusyFor = null, aiError = "") }
                }
            } catch (e: Exception) {
                _ui.update { it.copy(aiBusyFor = null, aiError = e.message ?: "AI 请求失败") }
            }
        }
    }

    // ---------- 数据导入导出 ----------

    fun exportData(uri: Uri) {
        val text = storage.exportJson(_ui.value.data)
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(text.toByteArray(Charsets.UTF_8))
                    }
                    true
                } catch (e: Exception) {
                    false
                }
            }
            showMessage(if (ok) "已导出数据到 JSON 文件" else "导出失败，请重试")
        }
    }

    fun importData(uri: Uri) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                try {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        String(input.readBytes(), Charsets.UTF_8)
                    }
                    if (text == null) null else storage.parseData(text)
                } catch (e: Exception) {
                    null
                }
            }
            if (parsed == null) {
                showMessage("导入失败：文件格式不正确")
                return@launch
            }
            synchronized(lock) {
                storage.saveData(parsed)
                _ui.update { it.copy(data = parsed, aiError = "") }
            }
            showMessage("已导入数据：${parsed.segments.size} 条时间段、${parsed.states.size} 条状态")
        }
    }

    fun clearData() {
        mutateData { d -> AppData(modes = d.modes) }
        _ui.update { it.copy(aiError = "") }
        showMessage("已清空所有记录")
    }
}
