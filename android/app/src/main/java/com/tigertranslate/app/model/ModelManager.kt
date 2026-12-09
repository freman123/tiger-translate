package com.tigertranslate.app.model

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/** Finds GGUF models in bundled assets / private dirs and imports user-picked files. */
class ModelManager(private val context: Context) {

    /** Directories searched, in priority order. */
    fun searchDirs(): List<File> = listOfNotNull(
        context.getExternalFilesDir(null),
        context.filesDir,
        File("/data/local/tmp/hymt2"),
    )

    fun available(): List<ModelEntry> {
        val seen = HashSet<String>()
        return searchDirs().flatMap { dir ->
            dir.listFiles { f -> f.isFile && f.extension.equals("gguf", true) }.orEmpty().toList()
        }.mapNotNull { file ->
            val spec = KnownModels.forFile(file.name)
                ?: ModelSpec(file.nameWithoutExtension, file.nameWithoutExtension, listOf(file.name), "?", false)
            if (seen.add(spec.id)) ModelEntry(spec, file) else null
        }.sortedBy { e -> KnownModels.all.indexOfFirst { it.id == e.spec.id }.let { if (it < 0) Int.MAX_VALUE else it } }
    }

    /**
     * Copies GGUF files shipped in assets/models into filesDir on first run.
     * The APK keeps them uncompressed (androidResources.noCompress), openFd gives the real size.
     */
    fun installBundled(onProgress: (name: String, done: Long, total: Long) -> Unit): Result<Int> = runCatching {
        val names = context.assets.list("models")?.filter { it.endsWith(".gguf", true) }.orEmpty()
        var installed = 0
        for (name in names) {
            val dest = File(context.filesDir, name)
            // Fix up quantization ids left behind by an older APK build: the bundled STQ1 file uses
            // type 42 upstream, while our llama.cpp patch assigns STQ1_0 = 43 (42 is Q2_0 there).
            KnownModels.forFile(name)?.remote?.typeRemap?.let { (from, to) ->
                if (dest.exists() && dest.length() > 0) GgufTypeRemap.remap(dest, from, to)
            }
            if (dest.exists() && dest.length() > 0) continue
            val total = runCatching { context.assets.openFd("models/$name").length }.getOrDefault(0L)
            val tmp = File(context.filesDir, "$name.part")
            context.assets.open("models/$name").use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(1 shl 20)
                    var done = 0L
                    var nextReport = 8L shl 20
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done >= nextReport) {
                            onProgress(name, done, total)
                            nextReport += 8L shl 20
                        }
                    }
                    onProgress(name, done, total)
                }
            }
            check(tmp.renameTo(dest)) { "could not install bundled model $name" }
            KnownModels.forFile(name)?.remote?.typeRemap?.let { (from, to) ->
                GgufTypeRemap.remap(dest, from, to)
            }
            installed++
        }
        installed
    }

    /** Copies a SAF-picked file into the app files dir. Blocking; call off the main thread. */
    fun import(uri: Uri): Result<File> = runCatching {
        val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && i >= 0) c.getString(i) else null
        } ?: "imported.gguf"
        val dest = File(context.filesDir, name)
        val tmp = File(context.filesDir, "$name.part")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            tmp.outputStream().use { input.copyTo(it, 1 shl 20) }
        }
        check(tmp.renameTo(dest)) { "could not move imported file" }
        dest
    }
}
