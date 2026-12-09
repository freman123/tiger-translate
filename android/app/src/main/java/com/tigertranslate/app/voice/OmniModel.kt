package com.tigertranslate.app.voice

import android.content.Context
import com.tigertranslate.app.model.DownloadPhase
import com.tigertranslate.app.model.DownloadProgress
import com.tigertranslate.app.model.ModelDownloader
import com.tigertranslate.app.model.ModelSources
import com.tigertranslate.app.model.ModelSpec
import com.tigertranslate.app.model.RemoteModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Optional second speech engine: Meta Omnilingual ASR (CTC, 300M, int8).
 *
 * SenseVoice only covers Chinese / English / Japanese / Korean / Cantonese. Omnilingual covers
 * 1600+ languages, so Russian, German, Spanish, French, Arabic, Thai ... can be spoken too.
 * It is NOT bundled in the APK: the user downloads it once (~350 MB) and it then works offline.
 *
 * Both files are verified against the published SHA-256 before they are published under their real
 * names, so a half-downloaded model can never be loaded.
 */
object OmniModel {

    const val DIR = "asr_omni"
    const val MODEL_FILE = "model.int8.onnx"
    const val TOKENS_FILE = "tokens.txt"

    private const val REPO = "csukuangfj/sherpa-onnx-omnilingual-asr-1600-languages-300M-ctc-int8-2025-11-12"

    private const val MODEL_BYTES = 365_352_120L
    private const val TOKENS_BYTES = 86_423L
    private const val MODEL_SHA = "e7c4e54ee4c4c47829cc6667d5d00ed8ea7bef1dcfeef0fce766f77752a2726c"
    private const val TOKENS_SHA = "a7a044c52cb29cbe8b0dc1953e92cefd4ca16b0ed968177b6beab21f9a7d0b31"

    /** Shown in the UI. */
    const val SIZE_MB = 349

    private val sources = listOf(ModelSources.HF_MIRROR, ModelSources.HUGGING_FACE)

    private val modelSpec = ModelSpec(
        id = "omni_asr",
        label = "多语言语音模型",
        fileNames = listOf(MODEL_FILE),
        quant = "int8",
        accelFriendly = false,
        note = "支持俄语、德语、西班牙语等 1600 多种语言",
        remote = RemoteModel(
            repo = REPO,
            remoteFile = MODEL_FILE,
            sizeBytes = MODEL_BYTES,
            sha256 = MODEL_SHA,
        ),
    )

    fun dir(context: Context): File = File(context.filesDir, DIR)

    fun modelFile(context: Context): File = File(dir(context), MODEL_FILE)

    fun tokensFile(context: Context): File = File(dir(context), TOKENS_FILE)

    fun isInstalled(context: Context): Boolean {
        val model = modelFile(context)
        val tokens = tokensFile(context)
        return model.isFile && model.length() == MODEL_BYTES &&
            tokens.isFile && tokens.length() == TOKENS_BYTES
    }

    /** Removes the downloaded model (frees ~350 MB). */
    fun delete(context: Context) {
        val d = dir(context)
        if (d.isDirectory) d.listFiles()?.forEach { it.delete() }
        d.delete()
    }

    /**
     * Downloads the model and its token table. Resumable: the big file lands in `model.int8.onnx.part`
     * and a later call continues from where it stopped.
     */
    suspend fun download(context: Context, onProgress: (DownloadProgress) -> Unit = {}): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                if (isInstalled(context)) return@withContext Result.success(Unit)

                val dir = dir(context)
                if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建目录")

                // A stale file of the wrong size would be accepted by the downloader as "already there".
                val model = modelFile(context)
                if (model.isFile && model.length() != MODEL_BYTES) model.delete()

                val free = dir.usableSpace
                val need = MODEL_BYTES + 64L * 1024 * 1024
                if (free in 1 until need) {
                    throw IOException("存储空间不足：需要约 ${need / (1024 * 1024)} MB，剩余 ${free / (1024 * 1024)} MB")
                }

                ModelDownloader(sources = sources)
                    .download(modelSpec, dir, onProgress)
                    .getOrThrow()

                if (!tokensOk(dir)) fetchTokens(dir, onProgress)
                if (!isInstalled(context)) throw IOException("模型文件不完整，请重试")
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun tokensOk(dir: File): Boolean {
        val tokens = File(dir, TOKENS_FILE)
        return tokens.isFile && tokens.length() == TOKENS_BYTES
    }

    private suspend fun fetchTokens(dir: File, onProgress: (DownloadProgress) -> Unit) {
        val dest = File(dir, TOKENS_FILE)
        val part = File(dir, "$TOKENS_FILE.part")
        part.delete()
        val failures = mutableListOf<String>()
        for (source in sources) {
            try {
                val url = source.url(modelSpec.remote!!).replace(MODEL_FILE, TOKENS_FILE)
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 30_000
                }
                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
                    part.outputStream().use { out -> conn.inputStream.use { it.copyTo(out) } }
                } finally {
                    conn.disconnect()
                }
                if (part.length() != TOKENS_BYTES) throw IOException("大小不符")
                if (!sha256(part).equals(TOKENS_SHA, ignoreCase = true)) throw IOException("校验失败")
                dest.delete()
                if (!part.renameTo(dest)) throw IOException("无法写入 $TOKENS_FILE")
                return
            } catch (e: IOException) {
                failures += "${source.name}: ${e.message}"
                part.delete()
            }
        }
        throw IOException("下载 tokens 失败（${failures.joinToString("; ")}）")
    }

    private suspend fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(1 shl 18)
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Progress text for the UI. */
    fun progressText(p: DownloadProgress): String {
        val mb = p.doneBytes / (1024 * 1024)
        val total = p.totalBytes / (1024 * 1024)
        return if (p.phase == DownloadPhase.VERIFYING) {
            "正在校验文件… $mb / $total MB"
        } else {
            "正在下载 $mb / $total MB"
        }
    }
}
