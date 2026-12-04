package io.github.danielyatacoblas.volumetra.imaging

/**
 * Model input ready for inference: exactly one of [floats] / [bytes] is non-null (NHWC RGB,
 * `inputSize * inputSize * 3`). Arrays are owned and reused by the preprocessor: consume before the next call.
 */
class PreprocessResult(
    val floats: FloatArray?,
    val bytes: ByteArray?,
    val transform: LetterboxTransform,
    val inputSize: Int
)
