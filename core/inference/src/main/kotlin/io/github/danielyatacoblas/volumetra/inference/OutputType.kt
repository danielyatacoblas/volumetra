package io.github.danielyatacoblas.volumetra.inference

/** Layout of the model output tensors. */
enum class OutputType {
    /** TFLite detection postprocess: boxes, classes, scores, count. */
    SSD_POSTPROCESSED,

    /** YOLOX raw head: anchors x (x, y, w, h, obj, cls...). */
    YOLOX_RAW
}
