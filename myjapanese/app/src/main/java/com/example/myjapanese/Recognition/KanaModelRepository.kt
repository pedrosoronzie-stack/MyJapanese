package com.example.myjapanese.Recognition

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.json.JSONArray
import java.nio.FloatBuffer

/**
 * One loaded ONNX model. The session is created once and reused. Everything is read from app assets,
 * so recognition works fully offline.
 */
class KanaModelRepository(private val appContext: Context, val spec: KanaModelSpec) {
    private val lock = Any()
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var inputName: String = "input"
    private var labelSet: KanaLabelSet? = null
    @Volatile var loadError: String? = null
        private set

    val labels: KanaLabelSet? get() = labelSet

    /** Safe to call repeatedly; only the first call does work. Returns true when the model is ready. */
    fun ensureLoaded(): Boolean = synchronized(lock) {
        if (session != null && labelSet != null) return true
        if (loadError != null) return false
        try {
            val chars = parseLabels(appContext.assets.open(spec.labelsAsset).bufferedReader().use { it.readText() })
            val bytes = appContext.assets.open(spec.modelAsset).use { it.readBytes() }
            val e = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val s = e.createSession(bytes, opts)
            inputName = s.inputNames.first()
            session = s
            env = e
            labelSet = KanaLabelSet(chars)
            true
        } catch (t: Throwable) {
            loadError = "${spec.id}: ${t.javaClass.simpleName}: ${t.message ?: ""}"
            false
        }
    }

    private fun parseLabels(text: String): List<String> = when (spec.labelsFormat) {
        "lines" -> text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        "list" -> JSONArray(text).let { a -> List(a.length()) { a.getString(it) } }
        else -> { // "lt8": [{"index":0,"char":"あ",...}, ...]
            val arr = JSONArray(text)
            val out = arrayOfNulls<String>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out[o.optInt("index", i)] = o.getString("char")
            }
            out.map { it ?: "" }
        }
    }

    /** Runs the model on a ready input (size*size floats) and returns probabilities for every class. */
    fun runProbabilities(input: FloatArray): FloatArray = synchronized(lock) {
        val e = env ?: error("model not loaded")
        val s = session ?: error("model not loaded")
        val n = spec.inputSize.toLong()
        val raw = OnnxTensor.createTensor(e, FloatBuffer.wrap(input), longArrayOf(1, 1, n, n)).use { tensor ->
            s.run(mapOf(inputName to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                (result[0].value as Array<FloatArray>)[0]
            }
        }
        if (spec.output == "probs") raw else KanaGrader.softmax(raw)
    }
}
