package com.example.myjapanese.Recognition

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Entry point for the screens. Hiragana / katakana handwriting only.
 *
 *   val manager = KanaRecognitionManager.get(context)
 *   val result = manager.recognize("あ", strokes, canvasW, canvasH, penWidthPx)   // null => use the old grader
 */
class KanaRecognitionManager private constructor(context: Context) {
    private val repo = KanaModelRepository(context.applicationContext)

    /** Loads the model on a background thread. Call early (e.g. when a writing screen opens). */
    suspend fun warmUp(): Boolean = withContext(Dispatchers.Default) { repo.ensureLoaded() }

    val loadError: String? get() = repo.loadError

    /** True when this character is one the model knows (so the screens can fall back to the old grader otherwise). */
    suspend fun supports(char: String): Boolean = withContext(Dispatchers.Default) {
        repo.ensureLoaded() && repo.labels?.indexOf(char) != null &&
            char.isNotEmpty() && char.codePointAt(0) in 0x3040..0x30FF
    }

    /** Returns null if the model could not be loaded or nothing was drawn; callers then fall back to the old grader. */
    suspend fun recognize(
        expected: String,
        strokes: List<List<StrokePoint>>,
        canvasW: Float,
        canvasH: Float,
        penWidthPx: Float
    ): KanaRecognitionResult? = withContext(Dispatchers.Default) {
        if (!repo.ensureLoaded()) return@withContext null
        val labels = repo.labels ?: return@withContext null
        val t0 = SystemClock.elapsedRealtime()
        val mask = KanaImagePreprocessor.rasterize(strokes, canvasW, canvasH, penWidthPx)
            ?: return@withContext null
        val input = KanaImagePreprocessor.toModelInput(mask)
        val probs = KanaGrader.softmax(repo.runLogits(input))
        KanaGrader.decide(
            p = probs,
            expected = expected,
            labels = labels,
            mask = mask,
            strokeCount = strokes.count { it.isNotEmpty() },
            sharpTurns = KanaGrader.countSharpTurns(strokes),
            latencyMs = SystemClock.elapsedRealtime() - t0
        )
    }

    companion object {
        @Volatile private var instance: KanaRecognitionManager? = null
        fun get(context: Context): KanaRecognitionManager =
            instance ?: synchronized(this) {
                instance ?: KanaRecognitionManager(context.applicationContext).also { instance = it }
            }
    }
}
