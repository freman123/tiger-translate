package com.tigertranslate.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tigertranslate.app.R
import com.tigertranslate.app.engine.GenerationStats
import com.tigertranslate.app.model.ModelEntry
import com.tigertranslate.app.translate.Language
import com.tigertranslate.app.translate.Languages
import com.tigertranslate.app.voice.OmniModel
import com.tigertranslate.app.voice.VoiceController
import kotlin.math.abs

/** Main screen, plus the settings page that the gear in the header opens. */
@Composable
fun TranslateScreen(vm: TranslateViewModel) {
    val s by vm.state.collectAsState()
    val clipboard = LocalClipboardManager.current
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startVoice()
    }

    // System back (button or edge-swipe gesture) returns to the translator instead of closing the app.
    BackHandler(enabled = s.settingsOpen) { vm.closeSettings() }
    // Swiping sideways anywhere on the settings page also goes back, matching the gesture habit.
    val swipeBackPx = with(LocalDensity.current) { 96.dp.toPx() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppHeader(
                title = if (s.settingsOpen) s.uiLang.t("设置") else s.uiLang.t("虎的翻译助理"),
                subtitle = if (s.settingsOpen) "" else s.uiLang.t("完全离线 · 翻译 + 语音识别"),
                back = s.settingsOpen,
                onBack = vm::closeSettings,
                onSettings = vm::openSettings,
            )
        },
    ) { padding ->
        if (s.settingsOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .pointerInput(swipeBackPx) {
                        var total = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = { if (abs(total) > swipeBackPx) vm.closeSettings() },
                            onHorizontalDrag = { _, delta -> total += delta },
                        )
                    },
            ) { SettingsPage(s, vm) }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LanguageCard(s, vm)
                InputCard(s, vm, micPermission)
                OutputCard(s, vm) { text -> clipboard.setText(AnnotatedString(text)) }
                if (s.compare.isNotEmpty()) CompareCard(s, vm)
                StatusPill(s)
                if (s.installProgress.isNotBlank()) {
                    Text(
                        s.installProgress,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
                }
                Text(
                    s.deviceLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                s.stats?.let { StatsLine(it) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (s.diagOpen) {
        AlertDialog(
            onDismissRequest = vm::closeDiagnostics,
            title = { Text(s.uiLang.t("诊断日志")) },
            text = {
                SelectionContainer {
                    Text(
                        s.diagText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    )
                }
            },
            confirmButton = { TextButton(onClick = vm::closeDiagnostics) { Text(s.uiLang.t("关闭")) } },
            dismissButton = { TextButton(onClick = vm::clearDiagnostics) { Text(s.uiLang.t("清空")) } },
        )
    }
}

// ------------------------------------------------------------------ header

@Composable
private fun AppHeader(
    title: String,
    subtitle: String,
    back: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
) {
    val gradient = Brush.linearGradient(listOf(AppAccent.HeaderStart, AppAccent.HeaderEnd))
    Box(
        Modifier
            .fillMaxWidth()
            .background(gradient)
            .statusBarsPadding()
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (back) {
                IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "back", tint = Color.White)
                }
            } else {
                Image(
                    painter = painterResource(R.drawable.tiger_badge),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)),
                )
            }
            Spacer(Modifier.size(9.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, color = Color.White.copy(alpha = 0.88f), fontSize = 10.5.sp)
                }
            }
            // Only the main screen keeps the gear; the settings page goes back with the arrow or a swipe.
            if (!back) {
                IconButton(onClick = onSettings, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "settings",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ cards

@Composable
private fun LanguageCard(s: UiState, vm: TranslateViewModel) {
    val t = s.uiLang
    val code = s.source?.code
    val engines = VoiceController.resolveEngines(s.asrChoice, code)
    val missingOmni = engines != null &&
        engines.contains(VoiceController.AsrEngine.OMNILINGUAL) && !s.omniInstalled
    val badLanguage = engines == null
    val problem = missingOmni || badLanguage

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LanguagePicker(s.source, t.t("原文语言"), t) { vm.setSource(it) }
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = vm::swapLanguages, enabled = s.source != null) {
                        Icon(
                            Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                        )
                    }
                }
                LanguagePicker(s.target, t.t("译成"), t, autoDetect = false) { lang ->
                    lang?.let(vm::setTarget)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(7.dp).clip(CircleShape).background(
                        if (problem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    ),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    when {
                        badLanguage -> t.t("识别只走 SenseVoice，不支持该语言")
                        missingOmni -> t.t("需要先下载多语言语音模型（约 %d MB）", OmniModel.SIZE_MB)
                        engines!!.contains(VoiceController.AsrEngine.OMNILINGUAL) ->
                            t.t("语音识别将按「%s」识别（Omnilingual）", s.source?.display(t) ?: "")
                        VoiceController.senseVoiceLanguage(code) == "auto" ->
                            t.t("语音识别会自动判断语言（中/英/日/韩/粤）")
                        else -> t.t("语音识别将按「%s」识别", s.source?.display(t) ?: "")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (problem) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun InputCard(
    s: UiState,
    vm: TranslateViewModel,
    micPermission: ActivityResultLauncher<String>,
) {
    val t = s.uiLang
    val hasText = s.input.isNotBlank() || s.output.isNotBlank()
    val engines = VoiceController.resolveEngines(s.asrChoice, s.source?.code)
    val voiceSupported = engines != null &&
        (!engines.contains(VoiceController.AsrEngine.OMNILINGUAL) || s.omniInstalled)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.size(8.dp))
                Text(
                    t.t("原文"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                if (s.input.isNotEmpty()) {
                    Text(
                        t.t("%d 字", s.input.length),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(6.dp))
                }
                TextButton(
                    onClick = vm::clearText,
                    enabled = hasText,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Default.Clear, contentDescription = null, Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(t.t("清除"))
                }
            }

            OutlinedTextField(
                value = s.input,
                onValueChange = vm::setInput,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(t.t("在这里输入文字，或点下方麦克风直接说话")) },
                shape = RoundedCornerShape(16.dp),
                minLines = 4,
                maxLines = 8,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                ),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { micPermission.launch(android.Manifest.permission.RECORD_AUDIO) },
                    enabled = !s.listening && !s.recognizing && !s.running &&
                        s.loadedModelId != null && voiceSupported,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        when {
                            s.listening -> t.t("聆听中")
                            s.recognizing -> t.t("识别中…")
                            else -> t.t("说话")
                        },
                    )
                }
                Spacer(Modifier.size(8.dp))
                if (s.listening) {
                    OutlinedButton(
                        onClick = vm::stopVoice,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppAccent.Recording),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(t.t("停止"))
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = vm::translate,
                    enabled = !s.running && !s.listening && !s.recognizing && !s.loading &&
                        s.input.isNotBlank() && s.loadedModelId != null,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.Translate, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(t.t("翻译"), fontWeight = FontWeight.SemiBold)
                }
            }
            if (s.recognizing) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
        }
    }
}

@Composable
private fun OutputCard(s: UiState, vm: TranslateViewModel, onCopy: (String) -> Unit) {
    val t = s.uiLang
    val base = MaterialTheme.colorScheme.primaryContainer
    val soft = lerp(base, MaterialTheme.colorScheme.surface, 0.55f)
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.background(Brush.linearGradient(listOf(base, soft))).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                Spacer(Modifier.size(8.dp))
                Text(
                    t.t("译文"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { if (s.output.isNotBlank()) onCopy(s.output) },
                    enabled = s.output.isNotBlank(),
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = t.t("复制译文"),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(onClick = vm::speakOutput, enabled = s.output.isNotBlank()) {
                    Icon(
                        Icons.Default.VolumeUp,
                        contentDescription = t.t("朗读译文"),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            if (s.running) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
            SelectionContainer {
                Text(
                    s.output.ifEmpty { t.t("译文会显示在这里") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (s.output.isEmpty()) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
            }
        }
    }
}

/** Side-by-side result of the last "compare both engines" run. */
@Composable
private fun CompareCard(s: UiState, vm: TranslateViewModel) {
    val t = s.uiLang
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                Spacer(Modifier.size(8.dp))
                Text(
                    t.t("双模型对比结果"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = vm::clearCompare) { Text(t.t("清除")) }
            }
            s.compare.forEach { o ->
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                VoiceController.engineName(o.engine),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                t.t("%d ms", o.millis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            o.text.ifBlank { o.error ?: "—" },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    TextButton(onClick = { vm.useCompareResult(o) }, enabled = o.text.isNotBlank()) {
                        Text(t.t("用这个"))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(s: UiState) {
    val dot = when {
        s.listening -> AppAccent.Recording
        s.recognizing || s.running -> MaterialTheme.colorScheme.primary
        s.status.contains("失败") || s.status.contains("不可用") -> MaterialTheme.colorScheme.error
        else -> AppAccent.Ready
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.size(10.dp))
            Text(s.status, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ------------------------------------------------------------------ pieces

@Composable
internal fun ModelPicker(
    models: List<ModelEntry>,
    selected: ModelEntry?,
    loading: Boolean,
    onPick: (ModelEntry) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth(),
        enabled = !loading && models.isNotEmpty(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Text(selected?.spec?.label ?: "—", maxLines = 1)
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        models.forEach { entry ->
            DropdownMenuItem(
                text = {
                    Column {
                        Text(entry.spec.label)
                        Text(
                            entry.spec.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                onClick = { open = false; onPick(entry) },
            )
        }
    }
}

@Composable
private fun RowScope.LanguagePicker(
    language: Language?,
    label: String,
    uiLang: UiLang,
    autoDetect: Boolean = true,
    onPick: (Language?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val items = if (autoDetect) listOf(null) + Languages.all else Languages.all
    Column(Modifier.weight(1f)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(language?.display(uiLang) ?: uiLang.t("自动识别"), maxLines = 1)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { lang ->
                DropdownMenuItem(
                    text = { Text(lang?.display(uiLang) ?: uiLang.t("自动识别")) },
                    onClick = { open = false; onPick(lang) },
                )
            }
        }
    }
}

/** Chinese names for the Chinese UI, English names for the other three. */
internal fun Language.display(lang: UiLang): String = if (lang == UiLang.ZH) nameZh else nameEn

@Composable
private fun StatsLine(st: GenerationStats) {
    Text(
        "首字 ${"%.0f".format(st.ttftMs)} ms · 预填充 ${"%.1f".format(st.prefillTps)} tok/s · " +
            "生成 ${"%.1f".format(st.decodeTps)} tok/s",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}
