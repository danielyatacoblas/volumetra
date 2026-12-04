package io.github.danielyatacoblas.volumetra.inference

import io.github.danielyatacoblas.volumetra.imaging.LetterboxTransform

/** Decodes TFLite detection-postprocess outputs (boxes, classes, scores, count). */
object SsdOutputDecoder {
    /**
     * [boxes] is N x 4 `[ymin, xmin, ymax, xmax]` normalized to the MODEL input. Boxes are mapped to
     * source-normalized coordinates via [transform]. Skips NaN/below-[scoreThreshold] scores and empty boxes
     * (including boxes fully inside the padding). [count] is clamped to the array sizes.
     */
    fun decode(
        boxes: FloatArray,
        classes: FloatArray,
        scores: FloatArray,
        count: Int,
        scoreThreshold: Float,
        transform: LetterboxTransform,
        labels: List<String>
    ): List<Detection> {
        val n = minOf(count, boxes.size / 4, classes.size, scores.size)
        if (n <= 0) return emptyList()
        val out = ArrayList<Detection>(n)
        for (i in 0 until n) {
            val score = scores[i]
            if (score.isNaN() || score < scoreThreshold) continue
            val classValue = classes[i]
            if (classValue.isNaN()) continue
            val b = i * 4
            val ymin = boxes[b].toDouble()
            val xmin = boxes[b + 1].toDouble()
            val ymax = boxes[b + 2].toDouble()
            val xmax = boxes[b + 3].toDouble()
            if (!(xmax > xmin && ymax > ymin)) continue
            val (left, top) = transform.modelNormToSourceNorm(xmin, ymin)
            val (right, bottom) = transform.modelNormToSourceNorm(xmax, ymax)
            if (!(right > left && bottom > top)) continue
            val classId = classValue.toInt()
            out.add(
                Detection(
                    box = BoxF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()),
                    score = score,
                    classId = classId,
                    label = labels.getOrNull(classId)
                )
            )
        }
        return out
    }
}
