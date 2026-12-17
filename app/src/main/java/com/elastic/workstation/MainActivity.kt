package com.elastic.workstation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.elastic.workstation.model.ModeDef
import com.elastic.workstation.model.Segment
import com.elastic.workstation.model.StateEntry
import com.elastic.workstation.ui.HomeScreen
import com.elastic.workstation.ui.ModeEditorDialog
import com.elastic.workstation.ui.RecordsScreen
import com.elastic.workstation.ui.ReportScreen
import com.elastic.workstation.ui.SegmentDialog
import com.elastic.workstation.ui.SettingsScreen
import com.elastic.workstation.ui.StateDialog
import com.elastic.workstation.ui.ThinDivider
import com.elastic.workstation.ui.theme.ElasticTheme
import kotlinx.coroutines.delay
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: AppViewModel = viewModel()
            val state by vm.ui.collectAsState()
            ElasticTheme(state.settings.themeMode) {
                AppRoot(state, vm)
            }
        }
    }
}

@Composable
private fun AppRoot(state: UiState, vm: AppViewModel) {
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(0) }
    var reportDate by remember { mutableStateOf(LocalDate.now()) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    var showAddSegment by remember { mutableStateOf(false) }
    var editingSegment by remember { mutableStateOf<Segment?>(null) }
    var showAddState by remember { mutableStateOf(false) }
    var editingState by remember { mutableStateOf<StateEntry?>(null) }
    var showAddMode by remember { mutableStateOf(false) }
    var editingMode by remember { mutableStateOf<ModeDef?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            vm.onTick()
            delay(1000L)
        }
    }

    LaunchedEffect(state.message) {
        if (state.message.isNotBlank()) {
            snackbarHostState.showSnackbar(state.message)
            vm.clearMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { BottomBar(tab) { tab = it } }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (tab) {
                0 -> HomeScreen(
                    state = state,
                    now = now,
                    onToggleMode = { vm.toggleMode(it) },
                    onStartPomodoro = { vm.startPomodoro(it) },
                    onFinish = { vm.finishCurrent() },
                    onAddManual = { showAddSegment = true },
                    onRecordState = { showAddState = true },
                    onOpenReport = { date ->
                        reportDate = date
                        tab = 2
                    },
                    onOpenRecords = { tab = 1 }
                )
                1 -> RecordsScreen(
                    state = state,
                    now = now,
                    onAddManual = { showAddSegment = true },
                    onEditSegment = { editingSegment = it },
                    onDeleteSegment = { vm.deleteSegment(it.id) },
                    onRecordState = { showAddState = true },
                    onEditState = { editingState = it },
                    onDeleteState = { vm.deleteState(it.id) }
                )
                2 -> ReportScreen(
                    state = state,
                    now = now,
                    initialDate = reportDate,
                    onGenerateAi = { vm.generateAiReport(it) },
                    onOpenSettings = { tab = 3 }
                )
                else -> SettingsScreen(
                    state = state,
                    vm = vm,
                    onAddMode = { showAddMode = true },
                    onEditMode = { editingMode = it }
                )
            }
        }
    }

    if (showAddSegment) {
        val nowMs = remember { System.currentTimeMillis() }
        SegmentDialog(
            title = "补录时间段",
            modes = state.data.modes,
            initialModeId = state.data.modes.firstOrNull()?.id ?: "",
            initialStart = nowMs - 60 * 60_000L,
            initialEnd = nowMs,
            initialNote = "",
            onDismiss = { showAddSegment = false },
            onSave = { modeId, start, end, note ->
                if (vm.addManualSegment(modeId, start, end, note)) {
                    showAddSegment = false
                }
            }
        )
    }

    editingSegment?.let { seg ->
        val initial = remember(seg.id) { seg }
        SegmentDialog(
            title = "编辑时间段",
            modes = state.data.modes,
            initialModeId = initial.modeId,
            initialStart = initial.start,
            initialEnd = initial.end,
            initialNote = initial.note,
            onDismiss = { editingSegment = null },
            onSave = { modeId, start, end, note ->
                vm.updateSegment(initial.copy(modeId = modeId, start = start, end = end, note = note))
                editingSegment = null
            }
        )
    }

    if (showAddState) {
        StateDialog(
            initial = null,
            onDismiss = { showAddState = false },
            onSave = { energy, mood, focus, stress, sleepHours, sleepQuality, symptoms, moodTags, note ->
                vm.addState(energy, mood, focus, stress, sleepHours, sleepQuality, symptoms, moodTags, note)
                showAddState = false
            }
        )
    }

    editingState?.let { entry ->
        val initial = remember(entry.id) { entry }
        StateDialog(
            initial = initial,
            onDismiss = { editingState = null },
            onSave = { energy, mood, focus, stress, sleepHours, sleepQuality, symptoms, moodTags, note ->
                vm.updateState(
                    initial.copy(
                        energy = energy,
                        mood = mood,
                        focus = focus,
                        stress = stress,
                        sleepHours = sleepHours,
                        sleepQuality = sleepQuality,
                        symptoms = symptoms,
                        moodTags = moodTags,
                        note = note.trim()
                    )
                )
                editingState = null
            }
        )
    }

    if (showAddMode) {
        ModeEditorDialog(
            initial = null,
            onDismiss = { showAddMode = false },
            onSave = { name, emoji, type, color ->
                vm.addMode(name, emoji, type, color)
                showAddMode = false
            }
        )
    }

    editingMode?.let { mode ->
        val initial = remember(mode.id) { mode }
        ModeEditorDialog(
            initial = initial,
            onDismiss = { editingMode = null },
            onSave = { name, emoji, type, color ->
                vm.updateMode(initial.copy(name = name, emoji = emoji, type = type, color = color))
                editingMode = null
            }
        )
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Column {
        ThinDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val labels = listOf("今日", "记录", "报告", "设置")
            labels.forEachIndexed { index, label ->
                val active = selected == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(index) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 24.dp, height = 3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
