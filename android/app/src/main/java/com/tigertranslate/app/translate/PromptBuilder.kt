package com.tigertranslate.app.translate

/**
 * Official Hy-MT1.5 translation instructions wrapped in the model's chat format
 * (equivalent to the GGUF jinja template with one user turn and add_generation_prompt).
 */
object PromptBuilder {
    private const val BOS = "<｜hy_begin▁of▁sentence｜>"
    private const val USER = "<｜hy_User｜>"
    private const val ASSISTANT = "<｜hy_Assistant｜>"

    /**
     * @param source null means auto-detect; unused for instruction selection because
     *               Hy-MT1.5 uses the Chinese instruction whenever the target is Chinese.
     */
    fun build(text: String, source: Language?, target: Language): String {
        val instruction = if (target.isChinese) {
            "将以下文本翻译为${target.nameZh}，注意只需要输出翻译后的结果，不要额外解释：\n\n$text"
        } else {
            "Translate the following text into ${target.nameEn}. Note that you should only output " +
                "the translated result without any additional explanation:\n\n$text"
        }
        return BOS + USER + instruction + ASSISTANT
    }
}
