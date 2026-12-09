package com.tigertranslate.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tigertranslate.app.HyMtApp
import com.tigertranslate.app.CrashLogger
import com.tigertranslate.app.device.RuntimePolicy
import com.tigertranslate.app.engine.EngineOptions
import com.tigertranslate.app.engine.GenerationStats
import com.tigertranslate.app.model.DownloadPhase
import com.tigertranslate.app.model.DownloadProgress
import com.tigertranslate.app.model.KnownModels
import com.tigertranslate.app.model.ModelDownloader
import com.tigertranslate.app.model.ModelEntry
import com.tigertranslate.app.model.ModelManager
import com.tigertranslate.app.model.ModelSpec
import com.tigertranslate.app.translate.Language
import com.tigertranslate.app.translate.Languages
import com.tigertranslate.app.translate.PromptBuilder
import com.tigertranslate.app.voice.OmniModel
import com.tigertranslate.app.voice.VoiceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class DownloadUi(val specId: String, val progress: DownloadProgress? = null)

data class UiState(
    val models: List<ModelEntry> = emptyList(),
    val selected: ModelEntry? = null,
    val loadedModelId: String? = null,
    val loading: Boolean = false,
    val source: Language? = Languages.byCode("zh"),
    val target: Language = Languages.byCode("en")!!,
    val input: String = "",
    val output: String = "",
    val running: Boolean = false,
    val stats: GenerationStats? = null,
    val status: String = "",
    val deviceLine: String = "",
    val download: DownloadUi? = null,
    val recommendedModelId: String = "stq1_0",
    val installProgress: String = "",
    val listening: Boolean = false,
    val recognizing: Boolean = false,
    val autoSpeak: Boolean = true,
    /** Raw (Chinese) note from the speech controller; localise with [TranslateViewModel.noteText]. */
    val voiceNote: String = "",
    /** The optional Omnilingual speech model (Russian, German, Spanish ...). */
    val omniInstalled: Boolean = false,
    val omniDownload: DownloadProgress? = null,
    /** Which speech engine(s) to run - see [VoiceController.AsrChoice]. */
    val asrChoice: VoiceController.AsrChoice = VoiceController.AsrChoice.AUTO,
    /** Results of the last "compare both engines" run. */
    val compare: List<VoiceController.AsrOutcome> = emptyList(),
    val diagOpen: Boolean = false,
    val diagText: String = "",
    val settingsOpen: Boolean = false,
    val uiLang: UiLang = UiLang.ZH,
)

class TranslateViewModel(app: Application) : AndroidViewModel(app) {
    private val hy = app as HyMtApp
    private val models = ModelManager(app)
    private val voice = VoiceController(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private var job: Job? = null
    private var downloadJob: Job? = null
    private var omniJob: Job? = null
    private val downloader = ModelDownloader()
    private val prefs = app.getSharedPreferences("laowantong", android.content.Context.MODE_PRIVATE)

    private fun t(template: String, vararg args: Any): String = _state.value.uiLang.t(template, *args)

    init {
        val savedLang = runCatching {
            UiLang.valueOf(prefs.getString("ui_lang", null) ?: systemLang().name)
        }.getOrDefault(systemLang())
        val savedChoice = runCatching {
            VoiceController.AsrChoice.valueOf(
                prefs.getString("asr_choice", null) ?: VoiceController.AsrChoice.AUTO.name,
            )
        }.getOrDefault(VoiceController.AsrChoice.AUTO)
        _state.update {
            it.copy(uiLang = savedLang, asrChoice = savedChoice, status = savedLang.t("正在准备…"))
        }

        viewModelScope.launch {
            val line = withContext(Dispatchers.Default) { "${hy.soc.label} · ${hy.backends.joinToString("+")}" }
            val omni = withContext(Dispatchers.IO) { voice.omniInstalled }
            _state.update { it.copy(deviceLine = line, voiceNote = voice.voiceNote, omniInstalled = omni) }

            val installed = withContext(Dispatchers.IO) {
                models.installBundled { name, done, total ->
                    val mb = done / (1024 * 1024)
                    val totalMb = total / (1024 * 1024)
                    _state.update { st ->
                        st.copy(installProgress = st.uiLang.t("正在安装 %s：%d / %d MB", name, mb, totalMb))
                    }
                }
            }
            installed.onFailure { e ->
                _state.update { it.copy(status = "${t("加载失败")}：${e.message}") }
            }
            _state.update { it.copy(installProgress = "") }

            // Warm up the offline recognizer now, so pressing "stop" never waits for a cold load.
            voice.preload { note -> _state.update { it.copy(voiceNote = note) } }

            refreshModels(autoLoad = true)
        }
    }

    /** Follows the phone's language on first launch: zh / en / ja / ko, otherwise Chinese. */
    private fun systemLang(): UiLang = when (Locale.getDefault().language) {
        "en" -> UiLang.EN
        "ja" -> UiLang.JA
        "ko" -> UiLang.KO
        else -> UiLang.ZH
    }

    override fun onCleared() {
        voice.destroy()
        super.onCleared()
    }

    // ---------------------------------------------------------------- ui shell

    fun openSettings() = _state.update { it.copy(settingsOpen = true) }

    fun closeSettings() = _state.update { it.copy(settingsOpen = false) }

    fun setUiLang(lang: UiLang) {
        prefs.edit().putString("ui_lang", lang.name).apply()
        _state.update { it.copy(uiLang = lang, status = lang.t("已就绪")) }
    }

    /** Turns the controller's Chinese note into the current UI language. */
    fun noteText(note: String): String {
        val lang = _state.value.uiLang
        return when {
            note.startsWith("多语言语音识别已就绪") -> lang.t("多语言语音识别已就绪")
            note.startsWith("离线语音识别已就绪") -> lang.t("离线语音识别已就绪")
            note.startsWith("离线语音识别准备中") -> lang.t("离线语音识别准备中…")
            note.startsWith("语音识别不可用") -> note.replaceFirst("语音识别不可用", lang.t("语音识别不可用"))
            else -> note
        }
    }

    private fun localizeError(msg: String): String {
        val lang = _state.value.uiLang
        val known = listOf(
            "没有录到声音",
            "没听清，请再说一次",
            "说话时间太短，请说完再点「停止」",
            "上一段语音还在处理中，请稍候",
        )
        val hit = known.firstOrNull { msg.startsWith(it) }
        return if (hit != null) lang.t(hit) else msg
    }

    // ---------------------------------------------------------------- models

    fun refreshModels(autoLoad: Boolean = false) {
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) { models.available() }
            _state.update {
                it.copy(
                    models = found,
                    selected = it.selected ?: found.firstOrNull(),
                    status = when {
                        found.isEmpty() -> t("没有找到翻译模型")
                        it.loadedModelId == null -> t("已就绪")
                        else -> it.status
                    },
                )
            }
            if (autoLoad) found.firstOrNull()?.let { selectModel(it) }
        }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(status = t("正在准备…")) }
            val result = withContext(Dispatchers.IO) { models.import(uri) }
            result.onFailure { e -> _state.update { it.copy(status = "${t("导入失败")}：${e.message}") } }
            result.onSuccess { refreshModels() }
        }
    }

    fun downloadModel(spec: ModelSpec) {
        if (_state.value.download != null) return
        _state.update { it.copy(download = DownloadUi(spec.id), status = t("正在准备…")) }
        downloadJob = viewModelScope.launch {
            val result = downloader.download(spec, getApplication<Application>().filesDir) { p ->
                _state.update { st -> st.copy(download = DownloadUi(spec.id, p)) }
            }
            _state.update { it.copy(download = null) }
            result.onFailure { e -> _state.update { it.copy(status = "${t("下载失败")}：${e.message}") } }
            result.onSuccess {
                _state.update { it.copy(status = t("完成")) }
                val found = withContext(Dispatchers.IO) { models.available() }
                _state.update { it.copy(models = found) }
                val entry = found.firstOrNull { it.spec.id == spec.id }
                if (entry != null && _state.value.loadedModelId == null) selectModel(entry)
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        _state.update { it.copy(download = null, status = t("下载已暂停，再点一次可继续")) }
    }

    fun selectModel(entry: ModelEntry) {
        if (_state.value.loading) return
        job?.cancel()
        hy.engine.cancel()
        _state.update { it.copy(selected = entry, loading = true, status = t("正在准备…")) }
        viewModelScope.launch {
            val plan = withContext(Dispatchers.Default) { RuntimePolicy.plan(hy.soc, entry.spec, hy.backends) }
            val t0 = System.nanoTime()
            val result = hy.engine.load(
                EngineOptions(
                    entry.file.absolutePath, nThreads = plan.threads, cpus = plan.cpus,
                    nThreadsBatch = plan.batchThreads, batchCpus = plan.batchCpus, offload = plan.offload,
                ),
            )
            val ms = (System.nanoTime() - t0) / 1_000_000
            _state.update { st ->
                result.fold(
                    onSuccess = {
                        st.copy(
                            loading = false,
                            loadedModelId = entry.spec.id,
                            status = t("模型已加载（%d ms）", ms),
                        )
                    },
                    onFailure = { e ->
                        st.copy(
                            loading = false,
                            loadedModelId = null,
                            status = "${t("加载失败")}：${e.message}",
                        )
                    },
                )
            }
        }
    }

    fun setInput(text: String) = _state.update { it.copy(input = text) }

    /** Clears both the source text and the translation result. */
    fun clearText() {
        job?.cancel()
        hy.engine.cancel()
        _state.update {
            it.copy(input = "", output = "", stats = null, running = false, status = t("已清除"))
        }
    }

    fun setSource(lang: Language?) = _state.update { it.copy(source = lang) }
    fun setTarget(lang: Language) = _state.update { it.copy(target = lang) }
    fun toggleAutoSpeak() = _state.update { it.copy(autoSpeak = !it.autoSpeak) }

    fun swapLanguages() = _state.update {
        val newTarget = it.source ?: return@update it
        it.copy(source = it.target, target = newTarget, input = it.output.ifBlank { it.input }, output = "")
    }

    // ---------------------------------------------------------------- voice

    fun startVoice() {
        val s = _state.value
        if (s.listening || s.recognizing || s.running) return
        val code = s.source?.code
        val engines = VoiceController.resolveEngines(s.asrChoice, code)
        if (engines == null) {
            _state.update { it.copy(status = t("识别只走 SenseVoice，不支持该语言")) }
            return
        }
        if (engines.contains(VoiceController.AsrEngine.OMNILINGUAL) && !s.omniInstalled) {
            _state.update { it.copy(status = t("需要先下载多语言语音模型（约 %d MB）", OmniModel.SIZE_MB)) }
            return
        }
        val comparing = engines.size > 1
        _state.update {
            it.copy(
                listening = true,
                recognizing = false,
                compare = if (comparing) emptyList() else it.compare,
                status = if (comparing) {
                    t("正在听…说完点「停止」，两个模型会各识别一遍")
                } else {
                    t("正在听…说完点「停止」")
                },
            )
        }
        voice.startListening(
            code,
            s.asrChoice,
            onText = { text ->
                _state.update { it.copy(input = text, recognizing = false) }
                translate()
            },
            reportError = { msg -> _state.update { it.copy(status = localizeError(msg), recognizing = false) } },
            onDone = { _state.update { it.copy(listening = false, recognizing = false) } },
            onCompare = { outcomes ->
                _state.update {
                    it.copy(compare = outcomes, status = t("对比完成，点「用这个」把对应结果填入原文并翻译"))
                }
            },
        )
    }

    /** Switches the speech engine routing and remembers the choice. */
    fun setAsrChoice(choice: VoiceController.AsrChoice) {
        if (_state.value.listening || _state.value.recognizing) return
        prefs.edit().putString("asr_choice", choice.name).apply()
        _state.update { it.copy(asrChoice = choice, compare = emptyList()) }
    }

    /** Takes one side of a comparison result as the source text and translates it. */
    fun useCompareResult(outcome: VoiceController.AsrOutcome) {
        if (outcome.text.isBlank()) return
        _state.update { it.copy(input = outcome.text) }
        translate()
    }

    fun clearCompare() = _state.update { it.copy(compare = emptyList()) }

    /** Downloads the optional Omnilingual speech model (resumable, checksum-verified). */
    fun downloadOmni() {
        if (_state.value.omniDownload != null) return
        _state.update {
            it.copy(
                omniDownload = DownloadProgress(DownloadPhase.DOWNLOADING, 0, 0),
                status = t("正在下载多语言语音模型…"),
            )
        }
        omniJob = viewModelScope.launch {
            val result = OmniModel.download(getApplication()) { p ->
                _state.update { st -> st.copy(omniDownload = p) }
            }
            _state.update { it.copy(omniDownload = null) }
            result.onFailure { e -> _state.update { it.copy(status = "${t("下载失败")}：${e.message}") } }
            result.onSuccess {
                _state.update {
                    it.copy(
                        omniInstalled = true,
                        status = t("多语言语音模型已下载，现在可以说俄语、德语、西班牙语等了"),
                    )
                }
            }
        }
    }

    fun cancelOmniDownload() {
        omniJob?.cancel()
        _state.update { it.copy(omniDownload = null, status = t("下载已暂停，再点一次可继续")) }
    }

    fun deleteOmni() {
        if (_state.value.omniDownload != null) return
        voice.dropOmni()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { OmniModel.delete(getApplication()) }
            _state.update {
                it.copy(
                    omniInstalled = false,
                    compare = emptyList(),
                    status = t("已删除多语言语音模型，释放约 %d MB", OmniModel.SIZE_MB),
                )
            }
        }
    }

    fun stopVoice() {
        if (!_state.value.listening) return
        // Only signals the worker thread; decoding continues in the background.
        _state.update { it.copy(listening = false, recognizing = true, status = t("正在识别…")) }
        voice.stopListening()
    }

    // ---------------------------------------------------------------- diagnostics

    fun openDiagnostics() {
        val app = getApplication<Application>()
        val text = buildString {
            append("【语音日志】\n").append(voice.readLog())
            append("\n\n【崩溃记录】\n").append(CrashLogger.read(app))
        }
        _state.update { it.copy(diagOpen = true, diagText = text) }
    }

    fun closeDiagnostics() = _state.update { it.copy(diagOpen = false) }

    fun clearDiagnostics() {
        CrashLogger.clear(getApplication())
        _state.update { it.copy(diagOpen = false, status = t("诊断日志已清空")) }
    }

    fun speakOutput() {
        val s = _state.value
        if (s.output.isBlank()) return
        voice.speak(s.output, s.target.speechTag) { msg -> _state.update { it.copy(status = msg) } }
    }

    fun translate() {
        val s = _state.value
        if (s.running || s.input.isBlank() || s.loadedModelId == null) return
        val prompt = PromptBuilder.build(s.input.trim(), s.source, s.target)
        val tag = s.target.speechTag
        val shouldSpeak = s.autoSpeak
        _state.update { it.copy(running = true, output = "", stats = null, status = t("正在翻译…")) }
        job = viewModelScope.launch {
            val out = StringBuilder()
            val stats = runCatching {
                hy.engine.generate(prompt) { piece ->
                    out.append(piece)
                    val text = out.toString()
                    _state.update { it.copy(output = text) }
                }
            }
            _state.update {
                stats.fold(
                    onSuccess = { st -> it.copy(running = false, stats = st, status = t("完成")) },
                    onFailure = { e -> it.copy(running = false, status = "${t("翻译失败")}：${e.message}") },
                )
            }
            if (stats.isSuccess && shouldSpeak && out.isNotBlank()) {
                voice.speak(out.toString().trim(), tag) { msg -> _state.update { st -> st.copy(status = msg) } }
            }
        }
    }

    fun stop() = hy.engine.cancel()
}
