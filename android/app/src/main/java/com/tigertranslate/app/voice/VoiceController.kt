package com.tigertranslate.app.voice

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineOmnilingualAsrCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Fully on-device voice input via sherpa-onnx SenseVoice (int8).
 * Supports Chinese, English, Japanese, Korean and Cantonese with automatic language detection.
 * No network access and no system speech engine required.
 *
 * Threading rules (these were the cause of the crash on "stop"):
 *  1. AudioRecord is created, read, stopped and released **inside one worker thread only**.
 *     Nothing outside that thread ever calls stop()/release(), so a read() can never be in flight
 *     against a released native recorder.
 *  2. stopListening() only flips a flag and returns immediately - it never blocks the UI thread.
 *  3. The recognizer is created exactly once, behind a lock, and preloaded at startup.
 */
class VoiceController(private val context: Context) {

    companion object {
        private const val TAG = "LaowantongVoice"
        private const val SAMPLE_RATE = 16000
        private const val READ_CHUNK = 3200 // ~100 ms, keeps the stop latency low
        private const val MIN_SECONDS = 0.4
        private const val MAX_SECONDS = 60
        private const val ASR_DIR = "asr"
        private const val ASSET_MODEL = "asr/model.int8.onnx"
        private const val ASSET_TOKENS = "asr/tokens.txt"
        private const val LOG_FILE = "voice_log.txt"
        private const val LOG_MAX_BYTES = 160_000L

        /**
         * SenseVoice only covers these five languages (see the model metadata:
         * lang_zh=3, lang_en=4, lang_yue=7, lang_ja=11, lang_ko=12). Everything else is handled by
         * the optional Omnilingual model, which has to be downloaded once.
         */
        val SUPPORTED: List<String> = listOf("zh", "en", "ja", "ko", "yue")

        /** Maps an app language code to a SenseVoice language, or null when SenseVoice cannot do it. */
        fun senseVoiceLanguage(code: String?): String? = when (code) {
            null -> "auto" // "自动识别"
            "zh", "zh-Hant" -> "zh"
            "en" -> "en"
            "ja" -> "ja"
            "ko" -> "ko"
            "yue" -> "yue"
            else -> null
        }

        /** SenseVoice for the five languages it is good at, Omnilingual for everything else. */
        fun engineFor(code: String?): AsrEngine =
            if (senseVoiceLanguage(code) != null) AsrEngine.SENSE_VOICE else AsrEngine.OMNILINGUAL

        /**
         * Which engines [choice] actually runs for [code], or null when the choice cannot serve
         * that language at all (e.g. forcing SenseVoice on Russian).
         */
        fun resolveEngines(choice: AsrChoice, code: String?): List<AsrEngine>? {
            val senseOk = senseVoiceLanguage(code) != null
            return when (choice) {
                AsrChoice.AUTO ->
                    if (senseOk) listOf(AsrEngine.SENSE_VOICE) else listOf(AsrEngine.OMNILINGUAL)
                AsrChoice.SENSE_VOICE -> if (senseOk) listOf(AsrEngine.SENSE_VOICE) else null
                AsrChoice.OMNILINGUAL -> listOf(AsrEngine.OMNILINGUAL)
                // Comparing only makes sense where both engines can run.
                AsrChoice.COMPARE ->
                    if (senseOk) listOf(AsrEngine.SENSE_VOICE, AsrEngine.OMNILINGUAL) else null
            }
        }

        /** Display name, used in the UI and in the log. */
        fun engineName(engine: AsrEngine): String = when (engine) {
            AsrEngine.SENSE_VOICE -> "SenseVoice"
            AsrEngine.OMNILINGUAL -> "Omnilingual"
        }
    }

    /** The two on-device engines. Only one is ever loaded at a time. */
    enum class AsrEngine { SENSE_VOICE, OMNILINGUAL }

    /** How the user wants speech recognition routed. */
    enum class AsrChoice { AUTO, SENSE_VOICE, OMNILINGUAL, COMPARE }

    /** One engine's answer to the same recording. */
    data class AsrOutcome(
        val engine: AsrEngine,
        val lang: String,
        val text: String,
        /** Recognition time only, model loading excluded. */
        val millis: Long,
        /** Time spent loading the model for this engine (0 when it was already resident). */
        val loadMillis: Long = 0,
        val error: String? = null,
    )

    private val main = Handler(Looper.getMainLooper())
    private val initLock = Any()

    @Volatile private var recognizer: OfflineRecognizer? = null
    @Volatile private var recognizerError: String? = null
    @Volatile private var currentEngine: AsrEngine? = null
    @Volatile private var currentLanguage = "auto"
    private val failures = mutableMapOf<AsrEngine, Int>()
    @Volatile private var destroyed = false

    private val pcm = ByteArrayOutputStream()
    private val stopRequested = AtomicBoolean(false)
    private val busy = AtomicBoolean(false)
    @Volatile private var worker: Thread? = null

    private var onTextCb: ((String) -> Unit)? = null
    private var onErrorCb: ((String) -> Unit)? = null
    private var onDoneCb: (() -> Unit)? = null
    private var onCompareCb: ((List<AsrOutcome>) -> Unit)? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    val onDeviceAvailable: Boolean get() = true
    val recognitionAvailable: Boolean get() = recognizer != null || recognizerError == null

    /** True once the optional Omnilingual model has been downloaded. */
    val omniInstalled: Boolean get() = OmniModel.isInstalled(context)

    val voiceNote: String
        get() = when {
            recognizer != null && currentEngine == AsrEngine.OMNILINGUAL ->
                "多语言语音识别已就绪（俄/德/西/法等 1600 多种语言，无需联网）"
            recognizer != null ->
                "离线语音识别已就绪（中/英/日/韩/粤，无需联网）"
            recognizerError != null -> "语音识别不可用：$recognizerError"
            else -> "离线语音识别准备中…"
        }

    // ---------------------------------------------------------------- recognizer

    /**
     * Copy the bundled SenseVoice model out of the APK into filesDir.
     * Loading by file path lets onnxruntime map the weights instead of buffering 227 MB in RAM,
     * which is what made the app die on low-memory phones.
     */
    private fun ensureAsrFiles(): String? {
        val dir = File(context.filesDir, ASR_DIR)
        if (!dir.exists() && !dir.mkdirs()) return "无法创建语音模型目录"
        val model = File(dir, "model.int8.onnx")
        val tokens = File(dir, "tokens.txt")

        val needModel = !isComplete(model, ASSET_MODEL)
        val needTokens = !isComplete(tokens, ASSET_TOKENS)
        if (!needModel && !needTokens) return null

        val modelSize = assetLength(ASSET_MODEL)
        if (needModel && modelSize > 0) {
            val free = context.filesDir.usableSpace
            if (free in 1 until (modelSize + 64L * 1024 * 1024)) {
                return "存储空间不足（需要约 ${modelSize / (1024 * 1024)} MB，剩余 ${free / (1024 * 1024)} MB）"
            }
        }

        if (needModel) copyAsset(ASSET_MODEL, model)
        if (needTokens) copyAsset(ASSET_TOKENS, tokens)
        return if (isComplete(model, ASSET_MODEL) && isComplete(tokens, ASSET_TOKENS)) {
            null
        } else {
            "语音模型文件不完整"
        }
    }

    private fun isComplete(file: File, asset: String): Boolean {
        if (!file.exists() || file.length() <= 0) return false
        val expected = assetLength(asset)
        return expected <= 0 || file.length() == expected
    }

    private fun assetLength(asset: String): Long =
        runCatching { context.assets.openFd(asset).use { it.length } }.getOrDefault(0L)

    private fun copyAsset(asset: String, dest: File) {
        val tmp = File(dest.parentFile, dest.name + ".part")
        tmp.delete()
        context.assets.open(asset).use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(1 shl 20)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
                out.flush()
            }
        }
        dest.delete()
        if (!tmp.renameTo(dest)) throw IllegalStateException("无法写入 ${dest.name}")
    }

    /**
     * Build the recognizer for [engine]. Blocking; call off the main thread.
     * The SenseVoice language is baked into the model config, so switching language - or switching
     * engine - means releasing the old session and loading a new one. Always under the same lock,
     * and always releasing first, so two large sessions never coexist.
     */
    private fun ensureRecognizer(engine: AsrEngine, lang: String): OfflineRecognizer? {
        // Omnilingual is language-agnostic, so it must not be reloaded just because the source
        // language changed - otherwise "compare" would reload it for nothing.
        val key = if (engine == AsrEngine.OMNILINGUAL) "auto" else lang
        synchronized(initLock) {
            val existing = recognizer
            if (existing != null && currentEngine == engine && currentLanguage == key) return existing
            if (existing != null) {
                try { existing.release() } catch (_: Throwable) {}
                recognizer = null
                log("switching recognizer ${currentEngine}/${currentLanguage} -> $engine/$key")
            }
            if (engine == AsrEngine.OMNILINGUAL && !OmniModel.isInstalled(context)) {
                recognizerError = "多语言语音模型尚未下载"
                return null
            }
            if ((failures[engine] ?: 0) >= 2) return null
            return try {
                val config = when (engine) {
                    AsrEngine.SENSE_VOICE -> {
                        val fileError = ensureAsrFiles()
                        if (fileError != null) {
                            recognizerError = fileError
                            failures[engine] = (failures[engine] ?: 0) + 1
                            return null
                        }
                        senseVoiceConfig(key)
                    }
                    AsrEngine.OMNILINGUAL -> omnilingualConfig()
                }
                // null asset manager => sherpa-onnx loads the files by path (no 239 MB heap copy).
                OfflineRecognizer(null, config).also {
                    recognizer = it
                    currentEngine = engine
                    currentLanguage = key
                    recognizerError = null
                    failures[engine] = 0
                }
            } catch (t: Throwable) {
                failures[engine] = (failures[engine] ?: 0) + 1
                recognizerError = "${t.javaClass.simpleName}${t.message?.let { "：$it" } ?: ""}"
                log("recognizer init failed ($engine): ${Log.getStackTraceString(t)}")
                null
            }
        }
    }

    private fun baseConfig(): OfflineRecognizerConfig = OfflineRecognizerConfig().apply {
        featConfig = FeatureConfig().apply {
            sampleRate = SAMPLE_RATE
            featureDim = 80
            dither = 0.0f
        }
        decodingMethod = "greedy_search"
    }

    private fun senseVoiceConfig(lang: String): OfflineRecognizerConfig {
        val dir = File(context.filesDir, ASR_DIR)
        return baseConfig().apply {
            modelConfig = OfflineModelConfig().apply {
                senseVoice = OfflineSenseVoiceModelConfig().apply {
                    model = File(dir, "model.int8.onnx").absolutePath
                    // A forced language beats auto-detection on short utterances.
                    language = lang
                    useInverseTextNormalization = true
                }
                tokens = File(dir, "tokens.txt").absolutePath
                numThreads = 2
                debug = false
            }
        }
    }

    /** Omnilingual is a CTC model: it transcribes whatever language it hears, no language input. */
    private fun omnilingualConfig(): OfflineRecognizerConfig = baseConfig().apply {
        modelConfig = OfflineModelConfig().apply {
            omnilingual = OfflineOmnilingualAsrCtcModelConfig(OmniModel.modelFile(context).absolutePath)
            tokens = OmniModel.tokensFile(context).absolutePath
            numThreads = 2
            debug = false
        }
    }

    /** Warm up the recognizer in the background so "stop" never has to wait for a cold load. */
    fun preload(onState: (String) -> Unit) {
        Thread({
            val ok = ensureRecognizer(AsrEngine.SENSE_VOICE, "auto") != null
            log("preload finished, ready=$ok, error=$recognizerError")
            val note = voiceNote
            main.post { runCatching { onState(note) } }
        }, "asr-init").apply { isDaemon = true }.start()
    }

    /** Prepare the right engine ahead of time, while the user is still speaking. */
    private fun prepare(engine: AsrEngine, lang: String) {
        if (recognizer != null && currentEngine == engine &&
            (engine == AsrEngine.OMNILINGUAL || currentLanguage == lang)
        ) return
        if (engine == AsrEngine.OMNILINGUAL && !OmniModel.isInstalled(context)) return
        Thread({
            ensureRecognizer(engine, lang)
        }, "asr-lang").apply { isDaemon = true }.start()
    }

    // ---------------------------------------------------------------- recording

    /**
     * Start a recording session. Everything happens on a worker thread; the callbacks are always
     * delivered on the main thread.
     *
     * @param code the app language code of the source text, or null for "自动识别".
     * @param choice which engine(s) to run - see [AsrChoice].
     * @param onCompare used instead of [onText] when two engines are compared on the same audio.
     */
    fun startListening(
        code: String?,
        choice: AsrChoice,
        onText: (String) -> Unit,
        reportError: (String) -> Unit,
        onDone: () -> Unit,
        onCompare: ((List<AsrOutcome>) -> Unit)? = null,
    ) {
        onTextCb = onText
        onErrorCb = reportError
        onDoneCb = onDone
        onCompareCb = onCompare

        if (destroyed) {
            reportError("语音模块已关闭")
            onDone()
            return
        }
        if (!busy.compareAndSet(false, true)) {
            log("startListening ignored, a session is already running")
            reportError("上一段语音还在处理中，请稍候")
            onDone()
            return
        }

        val engines = resolveEngines(choice, code)
        if (engines == null) {
            busy.set(false)
            reportError("SenseVoice 不支持该语言，请改用 Omnilingual 或自动分流")
            onDone()
            return
        }
        if (engines.contains(AsrEngine.OMNILINGUAL) && !OmniModel.isInstalled(context)) {
            busy.set(false)
            reportError("多语言语音模型尚未下载，请先在设置里下载")
            onDone()
            return
        }

        val lang = senseVoiceLanguage(code) ?: "auto"

        stopRequested.set(false)
        synchronized(pcm) { pcm.reset() }
        log("startListening choice=$choice engines=$engines lang=$lang")
        prepare(engines.first(), lang)

        val compare = engines.size > 1
        val session = Thread({ runSession(engines, lang, compare) }, "asr-worker").apply { isDaemon = true }
        worker = session
        session.start()
    }

    /** Only flips a flag: the worker thread stops and releases the recorder on its own. */
    fun stopListening() {
        if (!busy.get()) {
            main.post { runCatching { onDoneCb?.invoke() } }
            return
        }
        stopRequested.set(true)
        log("stopListening requested")
    }

    private fun runSession(engines: List<AsrEngine>, lang: String, compare: Boolean) {
        var outcomes: List<AsrOutcome> = emptyList()
        var text: String? = null
        var error: String? = null
        try {
            val seconds = record()
            log("recorded ${"%.2f".format(seconds)} s")
            if (seconds < MIN_SECONDS) {
                error = if (seconds <= 0.0) "没有录到声音" else "说话时间太短，请说完再点「停止」"
            } else {
                outcomes = engines.map { decodeOutcome(it, lang) }
                outcomes.forEach {
                    log(
                        "recognized [${it.engine}/${it.lang}] ${it.millis} ms" +
                            (if (it.loadMillis > 0) " (load ${it.loadMillis} ms)" else "") +
                            ": ${it.text.ifBlank { "<空>" }}",
                    )
                }
                if (compare) {
                    if (outcomes.all { it.text.isBlank() }) error = "两个模型都没听清，请再说一次"
                } else {
                    val only = outcomes.first()
                    if (only.text.isBlank()) {
                        error = only.error ?: "没听清，请再说一次"
                    } else {
                        text = only.text
                    }
                }
            }
        } catch (t: Throwable) {
            error = "语音处理失败：${t.javaClass.simpleName}${t.message?.let { "：$it" } ?: ""}"
            log("session failed: ${Log.getStackTraceString(t)}")
        } finally {
            busy.set(false)
            val finalOutcomes = outcomes
            val finalText = text
            val finalError = error
            main.post {
                if (destroyed) return@post
                runCatching {
                    when {
                        finalError != null -> onErrorCb?.invoke(finalError)
                        compare -> onCompareCb?.invoke(finalOutcomes)
                        else -> finalText?.let { onTextCb?.invoke(it) }
                    }
                }
                runCatching { onDoneCb?.invoke() }
            }
        }
    }

    /**
     * Records until stopListening() is requested. The AudioRecord is created, read, stopped and
     * released on this thread only - that ordering is what keeps the native recorder valid.
     * Returns the recorded duration in seconds.
     */
    private fun record(): Double {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) throw IllegalStateException("麦克风不可用（缓冲区 $minBuf）")

        val recorder = openRecorder(minBuf)
        try {
            if (recorder.state != AudioRecord.STATE_INITIALIZED) throw IllegalStateException("麦克风初始化失败")
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw IllegalStateException("麦克风启动失败")
            }

            val buf = ByteArray(READ_CHUNK)
            val maxBytes = SAMPLE_RATE * 2 * MAX_SECONDS
            var total = 0
            var emptyReads = 0
            while (!stopRequested.get() && total < maxBytes) {
                val n = try {
                    recorder.read(buf, 0, buf.size, AudioRecord.READ_BLOCKING)
                } catch (t: Throwable) {
                    log("read failed: ${t.javaClass.simpleName}")
                    -1
                }
                when {
                    n > 0 -> {
                        emptyReads = 0
                        synchronized(pcm) { pcm.write(buf, 0, n) }
                        total += n
                    }
                    n == 0 -> if (++emptyReads > 50) break
                    else -> break
                }
            }
        } finally {
            try { recorder.stop() } catch (_: Throwable) {}
            try { recorder.release() } catch (_: Throwable) {}
        }

        val size = synchronized(pcm) { pcm.size() }
        return size / 2.0 / SAMPLE_RATE
    }

    private fun openRecorder(minBuf: Int): AudioRecord {
        val bufferSize = maxOf(minBuf * 2, 8192)
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, // raw speech, no AGC / noise shaping
            MediaRecorder.AudioSource.MIC,
        )
        var last: Throwable? = null
        for (source in sources) {
            try {
                return AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            } catch (t: Throwable) {
                last = t
            }
        }
        throw IllegalStateException(
            if (last is SecurityException) "没有麦克风权限" else "无法打开麦克风：${last?.message ?: "未知错误"}",
        )
    }

    private fun pcmSamples(): FloatArray {
        val bytes = synchronized(pcm) { pcm.toByteArray() }
        if (bytes.size < 2) throw IllegalStateException("没有录到声音")

        val samples = FloatArray(bytes.size / 2)
        for (i in samples.indices) {
            val lo = bytes[i * 2].toInt() and 0xFF
            val hi = bytes[i * 2 + 1].toInt()
            val v = (hi shl 8) or lo
            samples[i] = (if (v > 32767) v - 65536 else v) / 32768.0f
        }
        return samples
    }

    private fun transcribe(rec: OfflineRecognizer, samples: FloatArray): String {
        val stream = rec.createStream()
        try {
            stream.acceptWaveform(samples, SAMPLE_RATE)
            rec.decode(stream)
            return rec.getResult(stream).text.trim()
        } finally {
            try { stream.release() } catch (_: Throwable) {}
        }
    }

    /**
     * Runs one engine over the recorded audio. Load time and recognition time are reported
     * separately so a fair speed comparison is possible even on the first run.
     */
    private fun decodeOutcome(engine: AsrEngine, lang: String): AsrOutcome {
        val key = if (engine == AsrEngine.OMNILINGUAL) "auto" else lang
        return try {
            val samples = pcmSamples()
            var loadMs = 0L
            var text = ""
            var decodeMs = 0L
            // Held for the whole recognition so a language/engine switch can never free the
            // session mid-decode.
            synchronized(initLock) {
                val t0 = System.nanoTime()
                val rec = ensureRecognizer(engine, lang)
                    ?: throw IllegalStateException("语音识别未就绪：${recognizerError ?: "未知错误"}")
                loadMs = (System.nanoTime() - t0) / 1_000_000
                val t1 = System.nanoTime()
                text = transcribe(rec, samples)
                decodeMs = (System.nanoTime() - t1) / 1_000_000
            }
            AsrOutcome(
                engine = engine,
                lang = key,
                text = text,
                millis = decodeMs,
                loadMillis = loadMs,
                error = if (text.isBlank()) "没听清" else null,
            )
        } catch (t: Throwable) {
            log("decode failed ($engine): ${Log.getStackTraceString(t)}")
            AsrOutcome(
                engine = engine,
                lang = key,
                text = "",
                millis = 0,
                error = "${t.javaClass.simpleName}${t.message?.let { "：$it" } ?: ""}",
            )
        }
    }

    /** Frees the Omnilingual session, e.g. after the user deletes the downloaded model. */
    fun dropOmni() {
        Thread({
            synchronized(initLock) {
                if (currentEngine == AsrEngine.OMNILINGUAL) {
                    try { recognizer?.release() } catch (_: Throwable) {}
                    recognizer = null
                    currentEngine = null
                    log("omnilingual session dropped")
                }
            }
        }, "asr-drop").apply { isDaemon = true }.start()
    }

    // ---------------------------------------------------------------- TTS

    fun speak(text: String, tag: String, reportError: (String) -> Unit) {
        if (text.isBlank() || destroyed) return
        try {
            val existing = tts
            if (existing == null) {
                ttsReady = false
                tts = TextToSpeech(context.applicationContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        val result = runCatching { tts?.setLanguage(Locale.forLanguageTag(tag)) }.getOrNull()
                        ttsReady = result != null &&
                            result != TextToSpeech.LANG_MISSING_DATA &&
                            result != TextToSpeech.LANG_NOT_SUPPORTED
                        if (ttsReady) say(text) else reportError("系统缺少该语言的语音数据")
                    } else {
                        reportError("语音朗读不可用")
                    }
                }
            } else if (ttsReady) {
                say(text)
            } else {
                reportError("语音朗读不可用")
            }
        } catch (t: Throwable) {
            reportError("语音朗读不可用：${t.message}")
        }
    }

    private fun say(text: String) {
        runCatching { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lwt_${System.currentTimeMillis()}") }
    }

    // ---------------------------------------------------------------- lifecycle

    fun destroy() {
        destroyed = true
        stopRequested.set(true)
        Thread({
            // Wait for the session to finish so the recognizer is never freed while in use.
            val running = worker
            if (running != null) {
                try { running.join(8000) } catch (_: Throwable) {}
            }
            synchronized(initLock) {
                try { recognizer?.release() } catch (_: Throwable) {}
                recognizer = null
                currentEngine = null
            }
            try { tts?.shutdown() } catch (_: Throwable) {}
            tts = null
            log("destroyed")
        }, "asr-destroy").apply { isDaemon = true }.start()
    }

    // ---------------------------------------------------------------- diagnostics

    private fun log(message: String) {
        try {
            Log.i(TAG, message)
            val file = File(context.filesDir, LOG_FILE)
            if (file.length() > LOG_MAX_BYTES) file.delete()
            file.appendText("${stamp()} $message\n")
        } catch (_: Throwable) {
        }
    }

    fun readLog(): String = runCatching {
        val file = File(context.filesDir, LOG_FILE)
        if (file.exists()) file.readText().takeLast(8000) else "（暂无语音日志）"
    }.getOrDefault("（读取日志失败）")

    private fun stamp(): String =
        SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
}
