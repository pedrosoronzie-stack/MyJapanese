package com.example.myjapanese.Data

import android.content.Context
import com.example.myjapanese.Logic.DrawProgress
import org.json.JSONObject

/**
 * Remembers which characters you keep forgetting in Draw Practice. This is NOT a quiz record: no scores or times,
 * just a tiny per-character note so weak characters come back more often.
 */
class DrawPracticeStore(context: Context) {
    private val prefs = context.getSharedPreferences("myjapanese_draw_practice", Context.MODE_PRIVATE)

    fun load(): MutableMap<String, DrawProgress> {
        val out = mutableMapOf<String, DrawProgress>()
        try {
            val obj = JSONObject(prefs.getString("progress", "{}") ?: "{}")
            for (k in obj.keys()) {
                val a = obj.getJSONArray(k)
                out[k] = DrawProgress(a.getInt(0), a.getInt(1), a.getInt(2))
            }
        } catch (_: Exception) { }
        return out
    }

    fun save(map: Map<String, DrawProgress>) {
        val obj = JSONObject()
        map.forEach { (k, p) -> obj.put(k, org.json.JSONArray(listOf(p.fails, p.streak, p.seen))) }
        prefs.edit().putString("progress", obj.toString()).apply()
    }
}
