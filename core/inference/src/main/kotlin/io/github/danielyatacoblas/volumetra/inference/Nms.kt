package io.github.danielyatacoblas.volumetra.inference

/** Greedy non-maximum suppression. */
object Nms {
    /**
     * Keeps detections by descending score, dropping any whose IoU with a kept one is above [iouThreshold]
     * (only same class when [classAgnostic] is false). Returns at most [maxDetections]; NaN scores are dropped.
     */
    fun run(
        detections: List<Detection>,
        iouThreshold: Float = 0.5f,
        maxDetections: Int = 10,
        classAgnostic: Boolean = true
    ): List<Detection> {
        require(maxDetections >= 0) { "maxDetections must be >= 0" }
        if (detections.isEmpty() || maxDetections == 0) return emptyList()
        val sorted = detections.filter { !it.score.isNaN() }.sortedByDescending { it.score }
        val kept = ArrayList<Detection>(minOf(maxDetections, sorted.size))
        for (candidate in sorted) {
            if (kept.size >= maxDetections) break
            val suppressed = kept.any { k ->
                (classAgnostic || k.classId == candidate.classId) && k.box.iou(candidate.box) > iouThreshold
            }
            if (!suppressed) kept.add(candidate)
        }
        return kept
    }
}
