package com.example.myjapanese.Recognition

/** Everything needed to run one recognition model. Models are listed in assets/models/ensemble.json. */
data class KanaModelSpec(
    val id: String,
    val modelAsset: String,
    val labelsAsset: String,
    /** "lt8" = [{"index":0,"char":"あ"},...]; "list" = ["あ","い",...]; "lines" = one character per line. */
    val labelsFormat: String = "lt8",
    val inputSize: Int = 128,
    val inputMode: KanaInputMode = KanaInputMode.RAW_255,
    val mean: Float = 0f,
    val std: Float = 1f,
    val padFactor: Float = 1.25f,
    /** "logits" (softmax is applied) or "probs" (already probabilities). */
    val output: String = "logits",
    val thresholds: KanaThresholds = KanaThresholds(),
    /**
     * Extra look-alike forms this model can't tell apart from the expected character, e.g. "え" -> ["ぇ"]
     * (a model with small-kana classes sees a cropped え and ぇ as the same picture).
     */
    val equivalents: Map<String, List<String>> = emptyMap(),
    val enabled: Boolean = true
)
