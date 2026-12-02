package com.example.myjapanese.Recognition

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.json.JSONArray
import java.nio.FloatBuffer

/**
 * Loads the bundled ONNX handwriting model once and keeps the session for the life of the process.
 * Everything comes from app assets, so recognition works fully offline.
 */
class KanaModelRepository(private val appContext: Context) {
    private val lock = Any()
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var labelSet: KanaLabelSet? = null
    @Volatile var loadError: String? = null
        private set

    val labels: KanaLabelSet? get() = labelSet

    /** Safe to call repeatedly; only the first call does work. Returns true when the model is ready. */
    fun ensureLoaded(): Boolean = synchronized(lock) {
        if (session != null && labelSet != null) return true
        if (loadError != null) return false
        try {
            val chars = appContext.assets.open(LABELS_ASSET).bufferedReader().use { it.readText() }.let { json ->
                val arr = JSONArray(json)
                // labels.json is a list ordered by output index: [{"index":0,"char":"あ",...}, ...]
                val out = arrayOfNulls<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out[o.optInt("index", i)] = o.getString("char")
                }
                out.map { it ?: "" }
            }
            val bytes = appContext.assets.open(MODEL_ASSET).use { it.readBytes() }
            val e = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            session = e.createSession(bytes, opts)
            env = e
            labelSet = KanaLabelSet(chars)
            true
        } catch (t: Throwable) {
            loadError = t.javaClass.simpleName + ": " + (t.message ?: "")
            false
        }
    }

    /** Runs the model on a 128x128 image (0..255, dark ink on white) and returns raw logits for every class. */
    fun runLogits(input: FloatArray): FloatArray = synchronized(lock) {
        val e = env ?: error("model not loaded")
        val s = session ?: error("model not loaded")
        OnnxTensor.createTensor(
            e, FloatBuffer.wrap(input),
            longArrayOf(1, 1, KanaImagePreprocessor.MODEL_SIZE.toLong(), KanaImagePreprocessor.MODEL_SIZE.toLong())
        ).use { tensor ->
            s.run(mapOf("input" to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val logits = result[0].value as Array<FloatArray>
                logits[0]
            }
        }
    }

    companion object {
        const val MODEL_ASSET = "models/kana_handwriting.fp16.onnx"
        const val LABELS_ASSET = "models/kana_labels.json"
    }
}
