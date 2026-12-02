package com.example.myjapanese.Recognition

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Entry point for the screens. Hiragana / katakana handwriting only.
 *
 * Models are listed in assets/models/ensemble.json. One model = plain recognition. With two or more, the
 * "strategy" setting picks "cascade" (default: first model judges, only a confused answer goes to the next model,
 * see [KanaCascade]) or "vote" (see [KanaVotingEngine]). A model whose files are missing or fail to load is skipped, so the app keeps working
 * with whatever is available. Models run one after another and the rest are skipped once the outcome is decided.
 *
 *   val manager = KanaRecognitionManager.get(context)
 *   val result = manager.recognize("あ", strokes, canvasW, canvasH, penWidthPx)   // null => use the old grader
 */
class KanaRecognitionManager private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val repos: List<KanaModelRepository> = readManifest().map { KanaModelRepository(appContext, it) }
    private val loadWarnings = mutableListOf<String>()
    private enum class Strategy { CASCADE, VOTE }
    private val strategy: Strategy = readStrategy()

    /** Loads every model on a background thread. Call early (e.g. when a writing screen opens). */
    suspend fun warmUp(): Boolean = withContext(Dispatchers.Default) {
        // Cascade: only the first model is needed up front; the verifier loads the first time it's asked.
        if (strategy == Strategy.CASCADE) repos.any { it.ensureLoaded() } else loadedRepos().isNotEmpty()
    }

    val loadError: String? get() = (loadWarnings + repos.mapNotNull { it.loadError }).joinToString("; ").ifEmpty { null }

    /** Number of models that loaded successfully. */
    val activeModelCount: Int get() = repos.count { it.loadError == null && it.labels != null }

    @Synchronized
    private fun loadedRepos(): List<KanaModelRepository> = repos.filter { it.ensureLoaded() }

    /** True when at least one model knows this character (so screens can fall back to the old grader otherwise). */
    suspend fun supports(char: String): Boolean = withContext(Dispatchers.Default) {
        char.isNotEmpty() && char.codePointAt(0) in 0x3040..0x30FF &&
            repos.any { it.ensureLoaded() && it.labels?.indexOf(char) != null }
    }

    /** Returns null if no model could be loaded or nothing was drawn; callers then fall back to the old grader. */
    suspend fun recognize(
        expected: String,
        strokes: List<List<StrokePoint>>,
        canvasW: Float,
        canvasH: Float,
        penWidthPx: Float
    ): KanaRecognitionResult? = withContext(Dispatchers.Default) {
        val mask = KanaImagePreprocessor.rasterize(strokes, canvasW, canvasH, penWidthPx)
            ?: return@withContext null
        val strokeCount = strokes.count { it.isNotEmpty() }
        val turns = KanaGrader.countSharpTurns(strokes)

        // Runs one model on the shared ink mask; null if that model is missing, broken or doesn't know this character.
        fun runOne(repo: KanaModelRepository): ModelOpinion? {
            if (!repo.ensureLoaded() || repo.labels?.indexOf(expected) == null) return null
            val t0 = SystemClock.elapsedRealtime()
            val spec = repo.spec
            // Every model gets its own preprocessing (size, polarity, scaling).
            val pixels = KanaImagePreprocessor.toModelInput(mask, spec.inputSize, spec.padFactor)
            val input = KanaInputConverter.convert(pixels, spec.inputMode, spec.mean, spec.std)
            val probs = try { repo.runProbabilities(input) } catch (t: Throwable) { null } ?: return null
            val r = KanaGrader.decide(
                p = probs, expected = expected, labels = repo.labels!!, mask = mask,
                strokeCount = strokeCount, sharpTurns = turns,
                latencyMs = SystemClock.elapsedRealtime() - t0, th = spec.thresholds,
                extraEquivalents = spec.equivalents
            )
            return ModelOpinion(spec.id, r)
        }

        if (strategy == Strategy.VOTE) {
            val active = loadedRepos().filter { it.labels?.indexOf(expected) != null }
            val opinions = mutableListOf<ModelOpinion>()
            for (repo in active) {
                runOne(repo)?.let { opinions += it }
                if (KanaVotingEngine.isDecided(opinions, active.size)) break
            }
            return@withContext if (opinions.isEmpty()) null else KanaVotingEngine.combine(opinions, active.size)
        }

        // Cascade: the first model that works judges; only a "confused" answer goes to the next model.
        // Later models are loaded lazily, so most drawings never touch them.
        var result: KanaRecognitionResult? = null
        for (repo in repos) {
            val op = runOne(repo) ?: continue
            result = if (result == null) KanaVotingEngine.combine(listOf(op))
                     else KanaCascade.verify(result, op.result, op.modelId)
            if (!KanaCascade.needsVerification(result)) break
        }
        result
    }

    private fun readStrategy(): Strategy = try {
        val text = appContext.assets.open(MANIFEST).bufferedReader().use { it.readText() }
        if (JSONObject(text).optString("strategy", "cascade").equals("vote", ignoreCase = true)) Strategy.VOTE else Strategy.CASCADE
    } catch (t: Throwable) { Strategy.CASCADE }

    private fun readManifest(): List<KanaModelSpec> {
        val fallback = listOf(
            KanaModelSpec("lt8", "models/kana_handwriting.fp16.onnx", "models/kana_labels.json")
        )
        return try {
            val text = appContext.assets.open(MANIFEST).bufferedReader().use { it.readText() }
            val arr = JSONObject(text).getJSONArray("models")
            val specs = (0 until arr.length()).map { arr.getJSONObject(it) }.filter { it.optBoolean("enabled", true) }.map { o ->
                KanaModelSpec(
                    id = o.getString("id"),
                    modelAsset = o.getString("model"),
                    labelsAsset = o.getString("labels"),
                    labelsFormat = o.optString("labelsFormat", "lt8"),
                    inputSize = o.optInt("inputSize", 128),
                    inputMode = KanaInputMode.valueOf(o.optString("inputMode", "RAW_255")),
                    mean = o.optDouble("mean", 0.0).toFloat(),
                    std = o.optDouble("std", 1.0).toFloat(),
                    padFactor = o.optDouble("padFactor", 1.25).toFloat(),
                    output = o.optString("output", "logits"),
                    equivalents = o.optJSONObject("equivalents")?.let { eqs ->
                        eqs.keys().asSequence().associateWith { k -> eqs.getJSONArray(k).let { a -> List(a.length()) { a.getString(it) } } }
                    } ?: emptyMap(),
                    thresholds = KanaThresholds(
                        acceptP = o.optDouble("acceptP", 0.50).toFloat(),
                        multiAcceptP = o.optDouble("multiAcceptP", 0.85).toFloat(),
                        unreadableP = o.optDouble("unreadableP", 0.30).toFloat(),
                        nearMissP = o.optDouble("nearMissP", 0.20).toFloat()
                    )
                )
            }
            specs.ifEmpty { fallback }
        } catch (t: Throwable) {
            fallback
        }
    }

    companion object {
        const val MANIFEST = "models/ensemble.json"
        @Volatile private var instance: KanaRecognitionManager? = null
        fun get(context: Context): KanaRecognitionManager =
            instance ?: synchronized(this) {
                instance ?: KanaRecognitionManager(context.applicationContext).also { instance = it }
            }
    }
}
