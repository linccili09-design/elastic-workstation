package com.elastic.workstation.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.elastic.workstation.AppViewModel
import com.elastic.workstation.UiState
import com.elastic.workstation.model.ModeDef
import com.elastic.workstation.ui.theme.THEME_DARK
import com.elastic.workstation.ui.theme.THEME_LIGHT
import com.elastic.workstation.ui.theme.THEME_SYSTEM
import com.elastic.workstation.util.formatDurationCompact

@Composable
fun SettingsScreen(
    state: UiState,
    vm: AppViewModel,
    onAddMode: () -> Unit,
    onEditMode: (ModeDef) -> Unit
) {
    val settings = state.settings
    val data = state.data
    var showClearConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) vm.exportData(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.importData(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 18.dp, bottom = 24.dp)
    ) {
        Text("设置", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(16.dp))

        // 外观
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("外观")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Pill("跟随系统", settings.themeMode == THEME_SYSTEM, { vm.updateSettings { it.copy(themeMode = THEME_SYSTEM) } }, Modifier.weight(1f))
                Pill("浅色", settings.themeMode == THEME_LIGHT, { vm.updateSettings { it.copy(themeMode = THEME_LIGHT) } }, Modifier.weight(1f))
                Pill("深色", settings.themeMode == THEME_DARK, { vm.updateSettings { it.copy(themeMode = THEME_DARK) } }, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(16.dp))

        // 目标与时长
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("目标与时长")
            Spacer(Modifier.height(6.dp))
            SettingRow("每日专注目标", "高效投入（实验 + 专注学习）累计目标") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepButton("−") { vm.updateSettings { it.copy(dailyFocusGoalMin = (it.dailyFocusGoalMin - 15).coerceAtLeast(30)) } }
                    Text(
                        formatDurationCompact(settings.dailyFocusGoalMin),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 46.dp)
                    )
                    StepButton("+") { vm.updateSettings { it.copy(dailyFocusGoalMin = (it.dailyFocusGoalMin + 15).coerceAtMost(720)) } }
                }
            }
            ThinDivider()
            SettingRow("玩手机上限", "每日娱乐消耗提醒阈值，0 表示不限") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepButton("−") { vm.updateSettings { it.copy(phoneLimitMin = (it.phoneLimitMin - 15).coerceAtLeast(0)) } }
                    Text(
                        if (settings.phoneLimitMin <= 0) "不限" else formatDurationCompact(settings.phoneLimitMin),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 46.dp)
                    )
                    StepButton("+") { vm.updateSettings { it.copy(phoneLimitMin = (it.phoneLimitMin + 15).coerceAtMost(600)) } }
                }
            }
            ThinDivider()
            SettingRow("番茄钟时长", "默认专注计时长度") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepButton("−") { vm.updateSettings { it.copy(pomodoroMin = (it.pomodoroMin - 5).coerceAtLeast(5)) } }
                    Text(
                        "${settings.pomodoroMin} 分钟",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 56.dp)
                    )
                    StepButton("+") { vm.updateSettings { it.copy(pomodoroMin = (it.pomodoroMin + 5).coerceAtMost(120)) } }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // AI 设置
        AppCard(Modifier.fillMaxWidth()) {
            SettingRow("AI 深度分析", "可选，未开启时使用本地规则建议") {
                Switch(
                    checked = settings.aiEnabled,
                    onCheckedChange = { checked -> vm.updateSettings { it.copy(aiEnabled = checked) } }
                )
            }
            if (settings.aiEnabled) {
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = settings.aiBaseUrl,
                    onValueChange = { v -> vm.updateSettings { it.copy(aiBaseUrl = v) } },
                    label = { Text("API Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.aiModel,
                    onValueChange = { v -> vm.updateSettings { it.copy(aiModel = v) } },
                    label = { Text("模型名称（Model）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.aiKey,
                    onValueChange = { v -> vm.updateSettings { it.copy(aiKey = v.trim()) } },
                    label = { Text("API Key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "接口需兼容 OpenAI 格式（POST {Base URL}/chat/completions）。例如 DeepSeek：Base URL 填 https://api.deepseek.com/v1，模型填 deepseek-chat。Key 仅保存在本机，不会发送到除你配置的接口之外的任何地方。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // 模式管理
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("模式管理", trailing = "${data.modes.size} 个模式")
            Spacer(Modifier.height(4.dp))
            data.modes.forEach { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onEditMode(mode) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Dot(Color(mode.color), 10.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "${mode.emoji} ${mode.name}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        mode.type.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "编辑",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SoftButton("＋ 新增模式", onAddMode, Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(16.dp))

        // 数据
        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("数据")
            Spacer(Modifier.height(8.dp))
            Text(
                "所有记录保存在本机。建议定期导出 JSON 备份，换机或重装后可导入恢复。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SoftButton("导出 JSON", { exportLauncher.launch("elastic-workstation-backup.json") }, Modifier.weight(1f))
                SoftButton("导入 JSON", { importLauncher.launch(arrayOf("application/json", "*/*")) }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .clickable { showClearConfirm = true }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "清空所有记录",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        AppCard(Modifier.fillMaxWidth()) {
            SectionHeader("关于")
            Spacer(Modifier.height(8.dp))
            Text("弹性工位 1.0.0", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "记录模式与身心状态，生成每日复盘与建议。数据保存在本机，无账号、无后台，不需要网络权限之外的任何特殊权限。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "记录仅为自我观察，不构成医疗或心理诊断建议。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "清空所有记录",
            text = "将删除全部时间段、身心状态和 AI 报告，保留你自定义的模式。此操作无法恢复，确定继续吗？",
            confirmText = "清空",
            onConfirm = {
                vm.clearData()
                showClearConfirm = false
            },
            onDismiss = { showClearConfirm = false }
        )
    }
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
