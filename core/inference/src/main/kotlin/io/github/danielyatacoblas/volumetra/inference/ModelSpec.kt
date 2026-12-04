package io.github.danielyatacoblas.volumetra.inference

import io.github.danielyatacoblas.volumetra.imaging.InputFormat

/** Static description of a detection model asset: input, output layout, labels and default threshold. */
data class ModelSpec(
    val assetPath: String,
    val inputSize: Int,
    val format: InputFormat,
    val outputType: OutputType,
    val labels: List<String>,
    val scoreThreshold: Float = 0.4f,
    val numClasses: Int = labels.size
) {
    companion object {
        /** EfficientDet-Lite0 with TFLite postprocess; class index = COCO id - 1 (90-entry map). */
        val EFFICIENTDET_LITE0 = ModelSpec(
            assetPath = "models/efficientdet_lite0.tflite",
            inputSize = 320,
            format = InputFormat.UINT8,
            outputType = OutputType.SSD_POSTPROCESSED,
            labels = CocoLabels.COCO_90
        )

        /** YOLOX-Tiny raw head, 80 COCO classes, float input 0..1. */
        val YOLOX_TINY = ModelSpec(
            assetPath = "models/yolox_tiny.tflite",
            inputSize = 416,
            format = InputFormat.FLOAT32_0_1,
            outputType = OutputType.YOLOX_RAW,
            labels = CocoLabels.COCO_80
        )
    }
}
