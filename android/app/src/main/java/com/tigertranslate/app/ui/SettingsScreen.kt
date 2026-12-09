package com.tigertranslate.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tigertranslate.app.R
import com.tigertranslate.app.voice.OmniModel
import com.tigertranslate.app.voice.VoiceController

/**
 * Everything that used to crowd the main screen: the translation model in use, the speech model
 * (download + manual engine switching), the interface language, diagnostics and the about box.
 */
@Composable
fun SettingsPage(s: UiState, vm: TranslateViewModel) {
    val t = s.uiLang
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TranslationModelSection(s, vm)
        SpeechSection(s, vm)
        LanguageSection(s, vm)
        DiagnosticsSection(s, vm)
        AboutSection(s)
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ shared bits

@Composable
internal fun SectionCard(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Spacer(Modifier.size(10.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

/** One selectable row with a check mark instead of a radio, to keep the look minimal. */
@Composable
private fun ChoiceRow(
    label: String,
    description: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        Column(Modifier.fillMaxWidth()) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (description.isNotBlank()) {
                Text(
                    description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ translation model

@Composable
private fun TranslationModelSection(s: UiState, vm: TranslateViewModel) {
    SectionCard(s.uiLang.t("翻译模型"), Icons.Default.Translate) {
        Text(
            s.uiLang.t("当前使用"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (s.models.size > 1) {
            ModelPicker(s.models, s.selected, s.loading, vm::selectModel)
        } else {
            Text(
                s.selected?.spec?.label ?: "—",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        s.selected?.let {
            Text(
                "${it.spec.note} · ${it.sizeMb} MB",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (s.loading) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
        if (s.installProgress.isNotBlank()) {
            Text(s.installProgress, style = MaterialTheme.typography.labelSmall)
            LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
        }
    }
}

// ------------------------------------------------------------------ speech

@Composable
private fun SpeechSection(s: UiState, vm: TranslateViewModel) {
    val t = s.uiLang
    SectionCard(t.t("语音识别模型"), Icons.Default.Mic) {
        Text(
            vm.noteText(s.voiceNote),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ChoiceRow(
            label = t.t("自动分流"),
            description = t.t("中英日韩粤用 SenseVoice，其他语言自动用 Omnilingual"),
            selected = s.asrChoice == VoiceController.AsrChoice.AUTO,
        ) { vm.setAsrChoice(VoiceController.AsrChoice.AUTO) }
        ChoiceRow(
            label = t.t("仅 SenseVoice"),
            description = t.t("只跑 SenseVoice，速度最快，仅支持中/英/日/韩/粤"),
            selected = s.asrChoice == VoiceController.AsrChoice.SENSE_VOICE,
        ) { vm.setAsrChoice(VoiceController.AsrChoice.SENSE_VOICE) }

        val omniMissing = !s.omniInstalled
        ChoiceRow(
            label = t.t("仅 Omnilingual"),
            description = t.t("只跑 Omnilingual，可识别 1600 多种语言"),
            selected = s.asrChoice == VoiceController.AsrChoice.OMNILINGUAL,
        ) { vm.setAsrChoice(VoiceController.AsrChoice.OMNILINGUAL) }
        ChoiceRow(
            label = t.t("双模型对比"),
            description = t.t("同一次录音两个模型各识别一遍，结果并排显示"),
            selected = s.asrChoice == VoiceController.AsrChoice.COMPARE,
        ) { vm.setAsrChoice(VoiceController.AsrChoice.COMPARE) }

        Spacer(Modifier.height(2.dp))

        // Omnilingual download / management
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.fillMaxWidth(0.62f)) {
                Text(
                    t.t("多语言语音模型 · 支持俄/德/西/法等，约 %d MB", OmniModel.SIZE_MB),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (s.omniInstalled) t.t("已安装") else t.t("未安装"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (s.omniInstalled) AppAccent.Ready else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.weight(1f))
            when {
                s.omniDownload != null -> TextButton(onClick = vm::cancelOmniDownload) { Text(t.t("暂停")) }
                s.omniInstalled -> TextButton(onClick = vm::deleteOmni) { Text(t.t("删除")) }
                else -> OutlinedButton(onClick = vm::downloadOmni, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Download, contentDescription = null, Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(t.t("下载"))
                }
            }
        }
        s.omniDownload?.let { p ->
            val mb = p.doneBytes / (1024 * 1024)
            val total = p.totalBytes / (1024 * 1024)
            Text(
                t.t("正在下载 %d / %d MB", mb, total),
                style = MaterialTheme.typography.labelSmall,
            )
            LinearProgressIndicator(
                progress = { if (p.totalBytes > 0) p.doneBytes.toFloat() / p.totalBytes else 0f },
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
            )
        }
        if (omniMissing) {
            Text(
                t.t("需要先下载多语言语音模型（约 %d MB）", OmniModel.SIZE_MB),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(Modifier.height(2.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.size(10.dp))
            Text(t.t("翻译后自动朗读"), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.weight(1f))
            Switch(checked = s.autoSpeak, onCheckedChange = { vm.toggleAutoSpeak() })
        }
    }
}

// ------------------------------------------------------------------ ui language

@Composable
private fun LanguageSection(s: UiState, vm: TranslateViewModel) {
    val t = s.uiLang
    SectionCard(t.t("界面语言"), Icons.Default.Language) {
        UiLang.entries.forEach { lang ->
            ChoiceRow(
                label = lang.label,
                description = "",
                selected = s.uiLang == lang,
            ) { vm.setUiLang(lang) }
        }
    }
}

// ------------------------------------------------------------------ diagnostics

@Composable
private fun DiagnosticsSection(s: UiState, vm: TranslateViewModel) {
    val t = s.uiLang
    SectionCard(t.t("诊断日志"), Icons.Default.BugReport) {
        Text(
            t.t("语音识别每一步和崩溃记录都会写在这里，遇到问题可以截图发我"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::openDiagnostics, shape = RoundedCornerShape(12.dp)) {
                Text(t.t("查看"))
            }
            OutlinedButton(onClick = vm::clearDiagnostics, shape = RoundedCornerShape(12.dp)) {
                Text(t.t("清空"))
            }
        }
    }
}

// ------------------------------------------------------------------ about

@Composable
private fun AboutSection(s: UiState) {
    val t = s.uiLang
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    SectionCard(t.t("关于"), Icons.Default.Info) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.tiger_badge),
                contentDescription = null,
                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.size(12.dp))
            Column {
                Text(
                    t.t("虎的翻译助理"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    t.t("版本 %s", version.ifBlank { "1.7" }),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            t.t(
                "完全离线的翻译助理：翻译和语音识别都在手机本地运行，不上传任何文字或录音，没有网络也能用。" +
                    "支持 38 种语言互译；语音输入支持中文、英语、日语、韩语、粤语，安装多语言语音模型后还可以" +
                    "识别俄语、德语、西班牙语等 1600 多种语言。",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 19.sp,
        )
        Text(
            t.t("翻译模型：HY-MT1.5-1.8B（1.25-bit 量化，约 574 MB）"),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            t.t("语音识别：SenseVoice（中/英/日/韩/粤）+ Omnilingual（1600+ 语言，按需下载）"),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            "${t.t("制作时间")}：${t.t("2026 年 12 月")}",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            "${t.t("联系邮箱")}：26759921@163.com",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
