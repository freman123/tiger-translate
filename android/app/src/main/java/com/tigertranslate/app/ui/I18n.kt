package com.tigertranslate.app.ui

/**
 * Tiny on-device localisation helper.
 *
 * The Chinese string is the key, so a missing translation degrades to Chinese instead of showing
 * a key name. Values are ordered EN, JA, KO to match [UiLang] ordinals 1..3.
 */
enum class UiLang(val label: String, val tag: String) {
    ZH("中文", "zh"),
    EN("English", "en"),
    JA("日本語", "ja"),
    KO("한국어", "ko"),
    ;

    /** Translates a Chinese source string; extra args are applied with [String.format]. */
    fun t(template: String, vararg args: Any): String {
        val text = I18n.lookup(this, template)
        if (args.isEmpty()) return text
        return runCatching { String.format(text, *args) }.getOrDefault(text)
    }
}

object I18n {

    private val dict: Map<String, List<String>> = mapOf(
        // ---------------------------------------------------------------- header / main screen
        "虎的翻译助理" to listOf(
            "Tiger Translate", "虎の翻訳アシスタント", "호랑이 번역 도우미",
        ),
        "完全离线 · 翻译 + 语音识别" to listOf(
            "Fully offline · translation + speech",
            "完全オフライン・翻訳＋音声認識",
            "완전 오프라인 · 번역 + 음성 인식",
        ),
        "设置" to listOf("Settings", "設定", "설정"),
        "返回" to listOf("Back", "戻る", "뒤로"),
        "原文" to listOf("Source", "原文", "원문"),
        "译文" to listOf("Translation", "訳文", "번역"),
        "%d 字" to listOf("%d chars", "%d 文字", "%d자"),
        "清除" to listOf("Clear", "クリア", "지우기"),
        "说话" to listOf("Speak", "話す", "말하기"),
        "聆听中" to listOf("Listening", "聞き取り中", "듣는 중"),
        "识别中…" to listOf("Recognizing…", "認識中…", "인식 중…"),
        "停止" to listOf("Stop", "停止", "중지"),
        "翻译" to listOf("Translate", "翻訳", "번역"),
        "译文会显示在这里" to listOf(
            "The translation appears here", "訳文がここに表示されます", "번역이 여기에 표시됩니다",
        ),
        "复制译文" to listOf("Copy translation", "訳文をコピー", "번역 복사"),
        "朗读译文" to listOf("Read aloud", "読み上げ", "읽어주기"),
        "原文语言" to listOf("Source language", "原文の言語", "원문 언어"),
        "译成" to listOf("Translate to", "訳す言語", "번역 언어"),
        "自动识别" to listOf("Auto detect", "自動認識", "자동 인식"),
        "在这里输入文字，或点下方麦克风直接说话" to listOf(
            "Type here, or tap the microphone below and speak",
            "ここに入力するか、下のマイクを押して話してください",
            "여기에 입력하거나 아래 마이크를 눌러 말하세요",
        ),
        "正在听…说完点「停止」" to listOf(
            "Listening… tap Stop when you finish",
            "聞き取り中…話し終わったら「停止」を押してください",
            "듣는 중… 말을 마치면 '중지'를 누르세요",
        ),
        "正在听…说完点「停止」，两个模型会各识别一遍" to listOf(
            "Listening… tap Stop, then both models will transcribe it",
            "聞き取り中…「停止」を押すと2つのモデルがそれぞれ認識します",
            "듣는 중… '중지'를 누르면 두 모델이 각각 인식합니다",
        ),
        "识别只走 SenseVoice，不支持该语言" to listOf(
            "SenseVoice only — this language is not supported",
            "SenseVoice のみ — この言語には未対応です",
            "SenseVoice만 — 이 언어는 지원하지 않습니다",
        ),
        "正在识别…" to listOf("Recognizing…", "認識中…", "인식 중…"),
        "对比完成，点「用这个」把对应结果填入原文并翻译" to listOf(
            "Comparison ready — tap “Use this” to translate a result",
            "比較完了 —「これを使う」で訳文を作成できます",
            "비교 완료 — '이것 사용'을 눌러 번역하세요",
        ),
        "双模型对比结果" to listOf("Both models", "2モデルの結果", "두 모델 결과"),
        "用这个" to listOf("Use this", "これを使う", "이것 사용"),
        "加载 %d ms" to listOf("load %d ms", "読込 %d ms", "로드 %d ms"),
        "%d ms" to listOf("%d ms", "%d ms", "%d ms"),
        "语音识别范围" to listOf("Speech coverage", "音声認識の範囲", "음성 인식 범위"),
        "语音输入仅支持中/英/日/韩/粤，其他语言请直接输入文字" to listOf(
            "Speech input covers Chinese/English/Japanese/Korean/Cantonese — type other languages",
            "音声入力は中・英・日・韓・広東語のみです。他の言語は文字で入力してください",
            "음성 입력은 중·영·일·한·광둥어만 지원합니다. 다른 언어는 직접 입력하세요",
        ),
        "语音识别将按「%s」识别" to listOf(
            "Speech will be recognized as %s", "音声は「%s」として認識します", "음성은 '%s'로 인식합니다",
        ),
        "语音识别将按「%s」识别（Omnilingual）" to listOf(
            "Speech will be recognized as %s (Omnilingual)",
            "音声は「%s」として認識します（Omnilingual）",
            "음성은 '%s'로 인식합니다 (Omnilingual)",
        ),
        "语音识别会自动判断语言（中/英/日/韩/粤）" to listOf(
            "Speech language is detected automatically (zh/en/ja/ko/yue)",
            "音声の言語は自動判定されます（中/英/日/韓/広東語）",
            "음성 언어는 자동으로 판별합니다 (중/영/일/한/광둥어)",
        ),

        // ---------------------------------------------------------------- settings
        "翻译模型" to listOf("Translation model", "翻訳モデル", "번역 모델"),
        "当前使用" to listOf("In use", "使用中", "사용 중"),
        "语音识别模型" to listOf("Speech model", "音声認識モデル", "음성 인식 모델"),
        "界面语言" to listOf("Display language", "表示言語", "표시 언어"),
        "关于" to listOf("About", "このアプリについて", "앱 정보"),
        "诊断日志" to listOf("Diagnostics", "診断ログ", "진단 로그"),
        "查看" to listOf("View", "表示", "보기"),
        "清空" to listOf("Clear", "消去", "비우기"),
        "关闭" to listOf("Close", "閉じる", "닫기"),
        "下载" to listOf("Download", "ダウンロード", "다운로드"),
        "删除" to listOf("Delete", "削除", "삭제"),
        "暂停" to listOf("Pause", "一時停止", "일시중지"),
        "已安装" to listOf("Installed", "インストール済み", "설치됨"),
        "未安装" to listOf("Not installed", "未インストール", "미설치"),
        "自动分流" to listOf("Auto routing", "自動振り分け", "자동 분배"),
        "仅 SenseVoice" to listOf("SenseVoice only", "SenseVoice のみ", "SenseVoice만"),
        "仅 Omnilingual" to listOf("Omnilingual only", "Omnilingual のみ", "Omnilingual만"),
        "双模型对比" to listOf("Compare both", "2モデル比較", "두 모델 비교"),
        "中英日韩粤用 SenseVoice，其他语言自动用 Omnilingual" to listOf(
            "SenseVoice for zh/en/ja/ko/yue, Omnilingual for everything else",
            "中英日韓広東語は SenseVoice、それ以外は Omnilingual",
            "중·영·일·한·광둥어는 SenseVoice, 그 외는 Omnilingual",
        ),
        "只跑 SenseVoice，速度最快，仅支持中/英/日/韩/粤" to listOf(
            "SenseVoice only — fastest, Chinese/English/Japanese/Korean/Cantonese",
            "SenseVoice のみ — 最速。中・英・日・韓・広東語のみ",
            "SenseVoice만 — 가장 빠름. 중·영·일·한·광둥어 전용",
        ),
        "只跑 Omnilingual，可识别 1600 多种语言" to listOf(
            "Omnilingual only — 1600+ languages",
            "Omnilingual のみ — 1600 以上の言語",
            "Omnilingual만 — 1600개 이상 언어",
        ),
        "同一次录音两个模型各识别一遍，结果并排显示" to listOf(
            "Both models transcribe the same recording, shown side by side",
            "同じ録音を2つのモデルで認識し、結果を並べて表示します",
            "같은 녹음을 두 모델이 각각 인식해 나란히 보여줍니다",
        ),
        "需要先下载多语言语音模型（约 %d MB）" to listOf(
            "Needs the multilingual model (about %d MB) — download it first",
            "多言語音声モデル（約 %d MB）を先にダウンロードしてください",
            "다국어 음성 모델(약 %d MB)을 먼저 내려받아야 합니다",
        ),
        "多语言语音模型 · 支持俄/德/西/法等，约 %d MB" to listOf(
            "Multilingual speech model · Russian, German, Spanish… about %d MB",
            "多言語音声モデル・ロシア語/ドイツ語/スペイン語など 約 %d MB",
            "다국어 음성 모델 · 러시아어/독일어/스페인어 등, 약 %d MB",
        ),
        "正在下载 %d / %d MB" to listOf(
            "Downloading %d / %d MB", "ダウンロード中 %d / %d MB", "다운로드 중 %d / %d MB",
        ),
        "下载已暂停，再点一次可继续" to listOf(
            "Download paused — tap again to resume",
            "ダウンロードを一時停止しました。もう一度押すと再開します",
            "다운로드를 일시중지했습니다. 다시 누르면 이어집니다",
        ),

        // ---------------------------------------------------------------- about
        "完全离线的翻译助理：翻译和语音识别都在手机本地运行，不上传任何文字或录音，没有网络也能用。支持 38 种语言互译；语音输入支持中文、英语、日语、韩语、粤语，安装多语言语音模型后还可以识别俄语、德语、西班牙语等 1600 多种语言。" to listOf(
            "A fully offline translation assistant. Translation and speech recognition both run on the phone, nothing is uploaded, and it works without a network. 38 languages can be translated in any direction. Speech input covers Chinese, English, Japanese, Korean and Cantonese; with the multilingual speech model installed it also handles Russian, German, Spanish and 1600+ other languages.",
            "完全オフラインの翻訳アシスタントです。翻訳も音声認識もスマートフォン内で処理され、テキストや音声は送信されません。ネットワークがなくても使えます。38 言語の相互翻訳に対応。音声入力は中国語・英語・日本語・韓国語・広東語に対応し、多言語音声モデルを入れるとロシア語・ドイツ語・スペイン語など 1600 以上の言語も認識できます。",
            "완전 오프라인 번역 도우미입니다. 번역과 음성 인식이 모두 휴대폰에서 실행되며 어떤 텍스트나 녹음도 전송되지 않습니다. 네트워크 없이도 사용할 수 있습니다. 38개 언어 상호 번역을 지원합니다. 음성 입력은 중국어·영어·일본어·한국어·광둥어를 지원하고, 다국어 음성 모델을 설치하면 러시아어·독일어·스페인어 등 1600개 이상의 언어도 인식합니다.",
        ),
        "翻译模型：HY-MT1.5-1.8B（1.25-bit 量化，约 574 MB）" to listOf(
            "Translation model: HY-MT1.5-1.8B (1.25-bit quantized, about 574 MB)",
            "翻訳モデル：HY-MT1.5-1.8B（1.25-bit 量子化、約 574 MB）",
            "번역 모델: HY-MT1.5-1.8B (1.25-bit 양자화, 약 574 MB)",
        ),
        "语音识别：SenseVoice（中/英/日/韩/粤）+ Omnilingual（1600+ 语言，按需下载）" to listOf(
            "Speech: SenseVoice (zh/en/ja/ko/yue) + Omnilingual (1600+ languages, on demand)",
            "音声認識：SenseVoice（中/英/日/韓/広東語）＋Omnilingual（1600+ 言語、必要時ダウンロード）",
            "음성 인식: SenseVoice(중/영/일/한/광둥어) + Omnilingual(1600+ 언어, 필요 시 다운로드)",
        ),
        "制作时间" to listOf("Released", "制作", "제작"),
        "2026 年 12 月" to listOf("December 2026", "2026 年 12 月", "2026년 12월"),
        "联系邮箱" to listOf("Contact", "連絡先", "연락처"),
        "版本 %s" to listOf("Version %s", "バージョン %s", "버전 %s"),

        // ---------------------------------------------------------------- status
        "正在准备…" to listOf("Preparing…", "準備中…", "준비 중…"),
        "已就绪" to listOf("Ready", "準備完了", "준비 완료"),
        "正在翻译…" to listOf("Translating…", "翻訳中…", "번역 중…"),
        "完成" to listOf("Done", "完了", "완료"),
        "翻译失败" to listOf("Translation failed", "翻訳に失敗しました", "번역 실패"),
        "已清除" to listOf("Cleared", "クリアしました", "지웠습니다"),
        "没有找到翻译模型" to listOf(
            "No translation model found", "翻訳モデルが見つかりません", "번역 모델을 찾을 수 없습니다",
        ),
        "正在安装 %s：%d / %d MB" to listOf(
            "Installing %s: %d / %d MB", "%s をインストール中：%d / %d MB", "%s 설치 중: %d / %d MB",
        ),
        "模型已加载（%d ms）" to listOf(
            "Model loaded (%d ms)", "モデル読み込み完了（%d ms）", "모델 로드 완료(%d ms)",
        ),
        "加载失败" to listOf("Load failed", "読み込み失敗", "로드 실패"),
        "已删除多语言语音模型，释放约 %d MB" to listOf(
            "Multilingual model deleted, about %d MB freed",
            "多言語音声モデルを削除しました（約 %d MB 解放）",
            "다국어 음성 모델을 삭제했습니다(약 %d MB 확보)",
        ),
        "多语言语音模型已下载，现在可以说俄语、德语、西班牙语等了" to listOf(
            "Multilingual model ready — you can now speak Russian, German, Spanish…",
            "多言語音声モデルの準備ができました。ロシア語・ドイツ語・スペイン語などが話せます",
            "다국어 음성 모델 준비 완료 — 러시아어·독일어·스페인어 등을 말할 수 있습니다",
        ),
        "正在下载多语言语音模型…" to listOf(
            "Downloading the multilingual speech model…",
            "多言語音声モデルをダウンロード中…",
            "다국어 음성 모델 다운로드 중…",
        ),
        "下载失败" to listOf("Download failed", "ダウンロード失敗", "다운로드 실패"),
        "上一段语音还在处理中，请稍候" to listOf(
            "Still processing the previous recording", "前の音声を処理中です。少しお待ちください", "이전 음성을 처리 중입니다",
        ),
        "没有录到声音" to listOf("Nothing was recorded", "音声が録れていません", "녹음된 소리가 없습니다"),
        "没听清，请再说一次" to listOf("Didn't catch that — please repeat", "聞き取れませんでした。もう一度話してください", "듣지 못했습니다. 다시 말해 주세요"),
        "说话时间太短，请说完再点「停止」" to listOf(
            "Too short — speak, then tap Stop", "短すぎます。話し終えてから「停止」を押してください", "너무 짧습니다. 말을 마친 뒤 '중지'를 누르세요",
        ),
        "诊断日志已清空" to listOf("Diagnostics cleared", "診断ログを消去しました", "진단 로그를 비웠습니다"),
        "语音识别每一步和崩溃记录都会写在这里，遇到问题可以截图发我" to listOf(
            "Every speech step and any crash is logged here — screenshot it if something goes wrong",
            "音声認識の各ステップとクラッシュ記録がここに残ります。問題があればスクリーンショットを送ってください",
            "음성 인식 단계와 오류 기록이 여기에 남습니다. 문제가 있으면 캡처해서 보내주세요",
        ),
        "导入失败" to listOf("Import failed", "インポート失敗", "가져오기 실패"),
        "离线语音识别已就绪" to listOf(
            "Offline speech ready (zh/en/ja/ko/yue, no network needed)",
            "オフライン音声認識の準備完了（中/英/日/韓/広東語・ネット不要）",
            "오프라인 음성 인식 준비 완료 (중/영/일/한/광둥어, 네트워크 불필요)",
        ),
        "多语言语音识别已就绪" to listOf(
            "Multilingual speech ready (1600+ languages, no network needed)",
            "多言語音声認識の準備完了（1600+ 言語・ネット不要）",
            "다국어 음성 인식 준비 완료 (1600+ 언어, 네트워크 불필요)",
        ),
        "离线语音识别准备中…" to listOf(
            "Preparing offline speech…", "オフライン音声認識を準備中…", "오프라인 음성 인식 준비 중…",
        ),
        "语音识别不可用" to listOf(
            "Speech unavailable", "音声認識を利用できません", "음성 인식을 사용할 수 없습니다",
        ),
        "翻译后自动朗读" to listOf("Read translations aloud", "翻訳後に自動で読み上げ", "번역 후 자동 읽기"),
    )

    fun lookup(lang: UiLang, zh: String): String {
        if (lang == UiLang.ZH) return zh
        val row = dict[zh] ?: return zh
        return row.getOrNull(lang.ordinal - 1) ?: zh
    }
}
