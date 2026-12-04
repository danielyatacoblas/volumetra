package io.github.danielyatacoblas.volumetra.inference

import io.github.danielyatacoblas.volumetra.imaging.LetterboxTransform
import kotlin.math.exp

/**
 * Decodes a raw YOLOX head `[anchorCount x (5 + numClasses)]`, row = (x, y, w, h, obj, cls...).
 *
 * Anchors are ordered by stride, then grid row, then grid column. Per anchor: cx = (x + gx) * s,
 * cy = (y + gy) * s, w = exp(w) * s, h = exp(h) * s (model pixels); score = obj * max(cls), with obj and
 * cls already sigmoid-ed. Boxes are returned normalized to the SOURCE image. NMS is NOT applied.
 */
class YoloxDecoder(
    val inputSize: Int,
    val numClasses: Int,
    val strides: IntArray = intArrayOf(8, 16, 32)
) {
    /** Total anchors over all strides: sum of (inputSize / stride)^2. */
    val anchorCount: Int = strides.sumOf { (inputSize / it) * (inputSize / it) }

    private val rowSize = 5 + numClasses

    init {
        require(inputSize > 0 && numClasses > 0) { "Invalid inputSize/numClasses" }
        require(strides.isNotEmpty() && strides.all { it > 0 }) { "Invalid strides" }
    }

    /** Decodes [output]; keeps anchors with score >= [scoreThreshold]. */
    fun decode(
        output: FloatArray,
        scoreThreshold: Float,
        transform: LetterboxTransform,
        labels: List<String>
    ): List<Detection> {
        require(output.size >= anchorCount * rowSize) {
            "YOLOX output too small: ${output.size} < ${anchorCount * rowSize}"
        }
        val out = ArrayList<Detection>()
        var anchor = 0
        for (stride in strides) {
            val grid = inputSize / stride
            for (gy in 0 until grid) {
                for (gx in 0 until grid) {
                    val base = anchor * rowSize
                    anchor++
                    val obj = output[base + 4]
                    // cls <= 1, so obj alone bounds the score.
                    if (obj.isNaN() || obj < scoreThreshold) continue
                    var bestClass = 0
                    var bestCls = output[base + 5]
                    for (c in 1 until numClasses) {
                        val v = output[base + 5 + c]
                        if (v > bestCls) {
                            bestCls = v
                            bestClass = c
                        }
                    }
                    val score = obj * bestCls
                    if (score.isNaN() || score < scoreThreshold) continue
                    val s = stride.toDouble()
                    val cx = (output[base] + gx) * s
                    val cy = (output[base + 1] + gy) * s
                    val halfW = exp(output[base + 2].toDouble()) * s / 2.0
                    val halfH = exp(output[base + 3].toDouble()) * s / 2.0
                    val (left, top) = transform.modelPxToSourceNorm(cx - halfW, cy - halfH)
                    val (right, bottom) = transform.modelPxToSourceNorm(cx + halfW, cy + halfH)
                    if (!(right > left && bottom > top)) continue
                    out.add(
                        Detection(
                            box = BoxF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()),
                            score = score,
                            classId = bestClass,
                            label = labels.getOrNull(bestClass)
                        )
                    )
                }
            }
        }
        return out
    }
}
