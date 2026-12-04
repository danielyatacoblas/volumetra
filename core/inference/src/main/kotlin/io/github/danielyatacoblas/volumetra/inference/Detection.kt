package io.github.danielyatacoblas.volumetra.inference

/** One detected object: [box] normalized to the source image, [score] 0..1, model [classId]. */
data class Detection(val box: BoxF, val score: Float, val classId: Int, val label: String? = null)
