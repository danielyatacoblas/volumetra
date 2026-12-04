package io.github.danielyatacoblas.volumetra.inference

/** COCO label maps. */
object CocoLabels {
    /** The 80 contiguous COCO classes (YOLO/YOLOX order). */
    val COCO_80: List<String> = listOf(
        "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck", "boat",
        "traffic light", "fire hydrant", "stop sign", "parking meter", "bench", "bird", "cat", "dog",
        "horse", "sheep", "cow", "elephant", "bear", "zebra", "giraffe", "backpack", "umbrella",
        "handbag", "tie", "suitcase", "frisbee", "skis", "snowboard", "sports ball", "kite",
        "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket", "bottle",
        "wine glass", "cup", "fork", "knife", "spoon", "bowl", "banana", "apple", "sandwich", "orange",
        "broccoli", "carrot", "hot dog", "pizza", "donut", "cake", "chair", "couch", "potted plant",
        "bed", "dining table", "toilet", "tv", "laptop", "mouse", "remote", "keyboard", "cell phone",
        "microwave", "oven", "toaster", "sink", "refrigerator", "book", "clock", "vase", "scissors",
        "teddy bear", "hair drier", "toothbrush"
    )

    /** Original COCO ids (1..90) that have no class; shown as "???" in [COCO_90]. */
    private val MISSING_IDS = setOf(12, 26, 29, 30, 45, 66, 68, 69, 71, 83)

    /**
     * 90-entry map indexed by `cocoId - 1` with "???" gaps, as used by TFLite SSD/EfficientDet label files.
     */
    val COCO_90: List<String> = buildList {
        var next = 0
        for (id in 1..90) {
            if (id in MISSING_IDS) {
                add(UNKNOWN)
            } else {
                add(COCO_80[next])
                next++
            }
        }
    }

    /** Placeholder for unused class indices. */
    const val UNKNOWN = "???"
}
