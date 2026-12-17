package com.elastic.workstation.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.elastic.workstation.model.ModeDef
import com.elastic.workstation.model.ModeType
import com.elastic.workstation.model.StateEntry
import com.elastic.workstation.util.dateShort
import com.elastic.workstation.util.dateTitle
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

val MODE_COLORS: List<Int> = listOf(
    0xFF6C7BD9.toInt(), 0xFFD98E73.toInt(), 0xFF3F7D5A.toInt(), 0xFFC9A227.toInt(),
    0xFF8E7AA6.toInt(), 0xFF3E7C8C.toInt(), 0xFFB05656.toInt(), 0xFF5A6B7D.toInt(),
    0xFF7C8B3A.toInt(), 0xFF9A6FB0.toInt(), 0xFFB5813B.toInt(), 0xFF4C8A6A.toInt()
)

val MOOD_TAGS: List<String> = listOf("平静", "开心", "有成就感", "放松", "烦躁", "焦虑", "低落", "疲惫")
val SYMPTOMS: List<String> = listOf("头痛", "眼睛酸", "腰颈不适", "困倦", "肠胃不适", "心慌")
private const val SYMPTOM_NONE = "无"

@Composable
fun AppDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "关闭",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onDismiss)
                            .padding(8.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                content()
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String = "确定",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AppDialog(title, onDismiss) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton("取消", onDismiss, Modifier.weight(1f))
            PrimaryButton(confirmText, onConfirm, Modifier.weight(1f))
        }
    }
}

@Composable
fun DateStepper(date: LocalDate, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SoftButton("‹", onPrev)
        Text(
            dateTitle(date),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        SoftButton("›", onNext)
    }
}

private fun showTimePicker(
    context: Context,
    initialHour: Int,
    initialMinute: Int,
    onResult: (hour: Int, minute: Int) -> Unit
) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onResult(hour, minute) },
        initialHour,
        initialMinute,
        true
    ).show()
}

private fun showDatePicker(context: Context, initial: LocalDate, onResult: (LocalDate) -> Unit) {
    val dialog = DatePickerDialog(
        context,
        { _, year, month, day -> onResult(LocalDate.of(year, month + 1, day)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth
    )
    dialog.datePicker.maxDate = System.currentTimeMillis()
    dialog.show()
}

@Composable
private fun MultiChoiceRow(
    options: List<String>,
    selected: List<String>,
    onToggle: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
                    Pill(
                        text = option,
                        selected = selected.contains(option),
                        onClick = { onToggle(option) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun StateDialog(
    initial: StateEntry?,
    onDismiss: () -> Unit,
    onSave: (
        energy: Int,
        mood: Int,
        focus: Int,
        stress: Int,
        sleepHours: Float,
        sleepQuality: Int,
        symptoms: List<String>,
        moodTags: List<String>,
        note: String
    ) -> Unit
) {
    var energy by remember { mutableStateOf(initial?.energy ?: 3) }
    var mood by remember { mutableStateOf(initial?.mood ?: 3) }
    var focus by remember { mutableStateOf(initial?.focus ?: 3) }
    var stress by remember { mutableStateOf(initial?.stress ?: 3) }
    var sleepHours by remember { mutableStateOf(initial?.sleepHours ?: 7f) }
    var sleepQuality by remember { mutableStateOf(initial?.sleepQuality ?: 3) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val selectedSymptoms = remember {
        mutableStateListOf<String>().apply { initial?.symptoms?.forEach { add(it) } }
    }
    val selectedMoodTags = remember {
        mutableStateListOf<String>().apply { initial?.moodTags?.forEach { add(it) } }
    }

    AppDialog(if (initial == null) "记录身心状态" else "编辑状态记录", onDismiss) {
        Column {
            Text(
                "此刻的状态（1 低 ~ 5 高）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ScoreRow("精力", energy) { energy = it }
            ScoreRow("心情", mood) { mood = it }
            ScoreRow("专注", focus) { focus = it }
            ScoreRow("压力", stress) { stress = it }

            Spacer(Modifier.height(10.dp))
            Text("情绪标签", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            MultiChoiceRow(options = MOOD_TAGS, selected = selectedMoodTags) { tag ->
                if (selectedMoodTags.contains(tag)) selectedMoodTags.remove(tag) else selectedMoodTags.add(tag)
            }

            Spacer(Modifier.height(12.dp))
            Text("身体不适", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            MultiChoiceRow(options = SYMPTOMS + SYMPTOM_NONE, selected = selectedSymptoms) { symptom ->
                if (symptom == SYMPTOM_NONE) {
                    if (selectedSymptoms.contains(SYMPTOM_NONE)) {
                        selectedSymptoms.remove(SYMPTOM_NONE)
                    } else {
                        selectedSymptoms.clear()
                        selectedSymptoms.add(SYMPTOM_NONE)
                    }
                } else {
                    selectedSymptoms.remove(SYMPTOM_NONE)
                    if (selectedSymptoms.contains(symptom)) selectedSymptoms.remove(symptom)
                    else selectedSymptoms.add(symptom)
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("昨晚睡眠", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("−", { sleepHours = (sleepHours - 0.5f).coerceAtLeast(0f) })
                Text(
                    "${"%.1f".format(sleepHours)} 小时",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                SoftButton("+", { sleepHours = (sleepHours + 0.5f).coerceAtMost(14f) })
            }
            ScoreRow("睡眠质量", sleepQuality) { sleepQuality = it }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("备注（可选）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("取消", onDismiss, Modifier.weight(1f))
                PrimaryButton(
                    "保存",
                    {
                        val cleanedSymptoms = selectedSymptoms.filter { it != SYMPTOM_NONE }.toList()
                        onSave(
                            energy, mood, focus, stress, sleepHours, sleepQuality,
                            cleanedSymptoms, selectedMoodTags.toList(), note
                        )
                    },
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SegmentDialog(
    title: String,
    modes: List<ModeDef>,
    initialModeId: String,
    initialStart: Long,
    initialEnd: Long?,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (modeId: String, start: Long, end: Long, note: String) -> Unit
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val startLdt = remember(initialStart) {
        LocalDateTime.ofInstant(Instant.ofEpochMilli(initialStart), zone)
    }
    val endLdt = remember(initialStart, initialEnd) {
        val millis = initialEnd ?: (initialStart + 3600_000L)
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
    }

    var modeId by remember { mutableStateOf(initialModeId) }
    var startDate by remember { mutableStateOf(startLdt.toLocalDate()) }
    var startHour by remember { mutableStateOf(startLdt.hour) }
    var startMinute by remember { mutableStateOf(startLdt.minute) }
    var endDate by remember { mutableStateOf(endLdt.toLocalDate()) }
    var endHour by remember { mutableStateOf(endLdt.hour) }
    var endMinute by remember { mutableStateOf(endLdt.minute) }
    var note by remember { mutableStateOf(initialNote) }
    var error by remember { mutableStateOf("") }

    fun startMillis(): Long =
        startDate.atTime(startHour, startMinute).atZone(zone).toInstant().toEpochMilli()

    fun endMillis(): Long =
        endDate.atTime(endHour, endMinute).atZone(zone).toInstant().toEpochMilli()

    AppDialog(title, onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("模式", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { m ->
                            Pill(
                                text = "${m.emoji} ${m.name}",
                                selected = m.id == modeId,
                                onClick = { modeId = m.id },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Text("开始", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(
                    dateShort(startDate),
                    { showDatePicker(context, startDate) { startDate = it } },
                    Modifier.weight(1f)
                )
                SoftButton(
                    String.format(Locale.US, "%02d:%02d", startHour, startMinute),
                    {
                        showTimePicker(context, startHour, startMinute) { h, mi ->
                            startHour = h
                            startMinute = mi
                        }
                    },
                    Modifier.weight(1f)
                )
            }

            Text("结束", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(
                    dateShort(endDate),
                    { showDatePicker(context, endDate) { endDate = it } },
                    Modifier.weight(1f)
                )
                SoftButton(
                    String.format(Locale.US, "%02d:%02d", endHour, endMinute),
                    {
                        showTimePicker(context, endHour, endMinute) { h, mi ->
                            endHour = h
                            endMinute = mi
                        }
                    },
                    Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("备注（可选）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (error.isNotEmpty()) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("取消", onDismiss, Modifier.weight(1f))
                PrimaryButton(
                    "保存",
                    {
                        val s = startMillis()
                        val e = endMillis()
                        when {
                            e <= s -> error = "结束时间必须晚于开始时间"
                            e - s > 24 * 3600_000L -> error = "单个时间段不能超过 24 小时"
                            else -> onSave(modeId, s, e, note)
                        }
                    },
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun ModeEditorDialog(
    initial: ModeDef?,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, type: ModeType, color: Int) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: "✨") }
    var type by remember { mutableStateOf(initial?.type ?: ModeType.PRODUCTIVE) }
    var color by remember { mutableStateOf(initial?.color ?: MODE_COLORS.first()) }

    val emojiOptions = listOf(
        "🧪", "📱", "🎯", "🌿", "😵", "💻", "📖", "✍️",
        "🧠", "🎮", "🛋️", "🚶", "🧘", "✨", "☕", "🎧"
    )
    val typeOptions = ModeType.values().toList()

    AppDialog(if (initial == null) "新增模式" else "编辑模式", onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("模式名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("图标", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                emojiOptions.chunked(8).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { e ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (e == emoji) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable { emoji = e },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(e, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        repeat(8 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Text("分类（决定如何计入日报）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                typeOptions.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { t ->
                            Pill(
                                text = t.label,
                                selected = t == type,
                                onClick = { type = t },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Text("颜色", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MODE_COLORS.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(c))
                            .border(
                                width = if (c == color) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(50)
                            )
                            .clickable { color = c }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("取消", onDismiss, Modifier.weight(1f))
                PrimaryButton("保存", { onSave(name, emoji, type, color) }, Modifier.weight(1f))
            }
        }
    }
}
