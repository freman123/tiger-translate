package com.tigertranslate.app.model

import java.io.File

/** Where a model can be downloaded from; `sha256` is the LFS hash of the file as published. */
data class RemoteModel(
    val repo: String,
    val remoteFile: String,
    val sizeBytes: Long,
    val sha256: String,
    /** (from, to) ggml type id rewrite applied in the GGUF header after the checksum passes. */
    val typeRemap: Pair<Int, Int>? = null,
)

/** A known Hy-MT1.5 GGUF variant. */
data class ModelSpec(
    val id: String,
    val label: String,
    val fileNames: List<String>,
    val quant: String,
    /** Whether a non-CPU ggml backend can accelerate this quant. */
    val accelFriendly: Boolean,
    val remote: RemoteModel? = null,
    /** Human-readable note shown in the model picker. */
    val note: String = "",
)

data class ModelEntry(val spec: ModelSpec, val file: File) {
    val sizeMb: Long get() = file.length() / (1024 * 1024)
}

object KnownModels {
    private const val STQ1_0_TENCENT_ID = 42
    private const val STQ1_0_LOCAL_ID = 43

    val all: List<ModelSpec> = listOf(
        ModelSpec(
            id = "stq1_0",
            label = "1.25-bit 稳定版 · 440MB",
            fileNames = listOf("hymt15-1.8b-stq1_0.gguf", "Hy-MT1.5-1.8B-STQ1_0.gguf"),
            quant = "STQ1_0",
            accelFriendly = false,
            note = "全系手机可跑，推荐日常使用",
            remote = RemoteModel(
                repo = "AngelSlim/Hy-MT1.5-1.8B-1.25bit-GGUF",
                remoteFile = "Hy-MT1.5-1.8B-STQ1_0.gguf",
                sizeBytes = 461_860_704L,
                sha256 = "93e025c93cc082e73a3f142b757623a8b9cf541c020a8013ca4ee669556860ab",
                typeRemap = STQ1_0_TENCENT_ID to STQ1_0_LOCAL_ID,
            ),
        ),
        ModelSpec(
            id = "q2_0c",
            label = "2-bit 实验版 · 573MB",
            fileNames = listOf("hymt15-1.8b-q2_0c.gguf", "Hy-MT1.5-1.8B-Q2_0c.gguf"),
            quant = "Q2_0C",
            accelFriendly = false,
            note = "需要 Arm SME2；实验内核，可能加载失败",
            remote = RemoteModel(
                repo = "AngelSlim/Hy-MT1.5-1.8B-2bit-GGUF",
                remoteFile = "Hy-MT1.5-1.8B-Q2_0c.gguf",
                sizeBytes = 600_535_360L,
                sha256 = "46e587d917fc4f6f5bda602f10c4a53da8840240355824bcc0e227559c9cba3e",
            ),
        ),
    )

    fun forFile(name: String): ModelSpec? = all.firstOrNull { name in it.fileNames }

    val downloadable: List<ModelSpec> get() = all.filter { it.remote != null }
}

/** One place a model file can be fetched from. `template` uses {repo} and {file}. */
data class ModelSource(val name: String, val template: String) {
    fun url(remote: RemoteModel): String = template.replace("{repo}", remote.repo).replace("{file}", remote.remoteFile)
}

/** ModelScope first (mainland-China friendly), then mirrors. */
object ModelSources {
    val MODELSCOPE = ModelSource("ModelScope", "https://modelscope.cn/models/{repo}/resolve/master/{file}")
    val HF_MIRROR = ModelSource("hf-mirror", "https://hf-mirror.com/{repo}/resolve/main/{file}")
    val HUGGING_FACE = ModelSource("Hugging Face", "https://huggingface.co/{repo}/resolve/main/{file}")

    val default: List<ModelSource> = listOf(MODELSCOPE, HF_MIRROR, HUGGING_FACE)
}
