package com.example.myjapanese.Recognition

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max

/** One touch sample, in canvas pixels. Pure Kotlin so the whole pipeline can be unit-tested on the JVM. */
data class StrokePoint(val x: Float, val y: Float)

/** Ink mask cropped to the tight bounding box of the writing. */
class InkMask(val width: Int, val height: Int, val data: BooleanArray) {
    fun at(x: Int, y: Int): Boolean = data[y * width + x]
}

/**
 * Turns the strokes drawn on the canvas into the model's input:
 * rasterize -> grayscale ink mask -> tight bounding box crop -> pad to a square (character stays centered,
 * aspect ratio preserved) -> area-average resize to 128x128 -> dark ink on a white background, values 0..255.
 */
object KanaImagePreprocessor {
    const val MODEL_SIZE = 128
    private const val WORK_LONG_SIDE = 384f
    private const val PAD_FACTOR = 1.25f

    /** Draws the strokes with a round pen of [strokeWidthPx] (canvas pixels) and crops to the ink. Null if nothing was drawn. */
    fun rasterize(
        strokes: List<List<StrokePoint>>,
        canvasW: Float,
        canvasH: Float,
        strokeWidthPx: Float
    ): InkMask? {
        val pts = strokes.filter { it.isNotEmpty() }
        if (pts.isEmpty() || canvasW < 1f || canvasH < 1f) return null
        val scale = WORK_LONG_SIDE / max(canvasW, canvasH)
        val w = (canvasW * scale).toInt() + 2
        val h = (canvasH * scale).toInt() + 2
        val radius = max(1.5f, strokeWidthPx * scale / 2f)
        val grid = BooleanArray(w * h)

        fun stamp(cx: Float, cy: Float) {
            val x0 = max(0, floor(cx - radius).toInt())
            val x1 = minOf(w - 1, ceil(cx + radius).toInt())
            val y0 = max(0, floor(cy - radius).toInt())
            val y1 = minOf(h - 1, ceil(cy + radius).toInt())
            val r2 = radius * radius
            for (y in y0..y1) for (x in x0..x1) {
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                if (dx * dx + dy * dy <= r2) grid[y * w + x] = true
            }
        }

        val step = max(0.75f, radius * 0.5f)
        for (stroke in pts) {
            var px = stroke[0].x * scale
            var py = stroke[0].y * scale
            stamp(px, py)
            for (i in 1 until stroke.size) {
                val nx = stroke[i].x * scale
                val ny = stroke[i].y * scale
                val dist = hypot(nx - px, ny - py)
                val n = max(1, ceil(dist / step).toInt())
                for (k in 1..n) stamp(px + (nx - px) * k / n, py + (ny - py) * k / n)
                px = nx; py = ny
            }
        }
        return cropToInk(grid, w, h)
    }

    /** Same crop, from a grayscale bitmap's pixels (dark ink on any light background). [luma] values are 0..255. */
    fun maskFromLuma(luma: IntArray, w: Int, h: Int, inkBelow: Int = 128): InkMask? =
        cropToInk(BooleanArray(w * h) { luma[it] < inkBelow }, w, h)

    private fun cropToInk(grid: BooleanArray, w: Int, h: Int): InkMask? {
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (y in 0 until h) for (x in 0 until w) if (grid[y * w + x]) {
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        if (maxX < 0) return null
        val cw = maxX - minX + 1
        val ch = maxY - minY + 1
        val out = BooleanArray(cw * ch)
        for (y in 0 until ch) for (x in 0 until cw) out[y * cw + x] = grid[(y + minY) * w + (x + minX)]
        return InkMask(cw, ch, out)
    }

    /** Model input: size*size floats (default 128), row-major, 0 = ink, 255 = paper. */
    fun toModelInput(mask: InkMask, size: Int = MODEL_SIZE, padFactor: Float = PAD_FACTOR): FloatArray {
        val side = (max(mask.width, mask.height) * padFactor).toInt() + 2
        val ox = (side - mask.width) / 2
        val oy = (side - mask.height) / 2

        // Summed-area table of the ink so each output pixel is an exact area average.
        val sw = mask.width + 1
        val sat = IntArray(sw * (mask.height + 1))
        for (y in 0 until mask.height) {
            var row = 0
            for (x in 0 until mask.width) {
                row += if (mask.at(x, y)) 1 else 0
                sat[(y + 1) * sw + (x + 1)] = sat[y * sw + (x + 1)] + row
            }
        }
        fun inkIn(x0: Int, y0: Int, x1: Int, y1: Int): Int { // [x0,x1) x [y0,y1) in mask coordinates, clamped
            val a = x0.coerceIn(0, mask.width); val b = x1.coerceIn(0, mask.width)
            val c = y0.coerceIn(0, mask.height); val d = y1.coerceIn(0, mask.height)
            if (b <= a || d <= c) return 0
            return sat[d * sw + b] - sat[c * sw + b] - sat[d * sw + a] + sat[c * sw + a]
        }

        val out = FloatArray(size * size)
        val ratio = side.toFloat() / size
        for (j in 0 until size) {
            val sy0 = floor(j * ratio).toInt()
            val sy1 = max(sy0 + 1, ceil((j + 1) * ratio).toInt())
            for (i in 0 until size) {
                val sx0 = floor(i * ratio).toInt()
                val sx1 = max(sx0 + 1, ceil((i + 1) * ratio).toInt())
                val area = (sx1 - sx0) * (sy1 - sy0)
                val ink = inkIn(sx0 - ox, sy0 - oy, sx1 - ox, sy1 - oy)
                out[j * size + i] = 255f * (1f - ink.toFloat() / area)
            }
        }
        return out
    }
}

/** How a model wants its pixels. All start from "0 = ink, 255 = paper". */
enum class KanaInputMode {
    /** 0..255, dark ink on white (the bundled model). */
    RAW_255,
    /** 0..1, dark ink on white. */
    UNIT,
    /** 0..1, white ink on black (MNIST style). */
    UNIT_INVERTED
}

object KanaInputConverter {
    fun convert(pixels255: FloatArray, mode: KanaInputMode, mean: Float = 0f, std: Float = 1f): FloatArray =
        FloatArray(pixels255.size) {
            val v = when (mode) {
                KanaInputMode.RAW_255 -> pixels255[it]
                KanaInputMode.UNIT -> pixels255[it] / 255f
                KanaInputMode.UNIT_INVERTED -> 1f - pixels255[it] / 255f
            }
            (v - mean) / std
        }
}
