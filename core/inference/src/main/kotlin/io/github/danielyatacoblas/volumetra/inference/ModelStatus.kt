package io.github.danielyatacoblas.volumetra.inference

/** State of the detector model, shown in the debug overlay. Text comes from the UI's string resources. */
sealed interface ModelStatus {
    /** No engine has been requested yet. */
    data object NotLoaded : ModelStatus

    /** The model file is not bundled: the pipeline measures under the central reticle. */
    data class Missing(val assetPath: String?) : ModelStatus

    data class Loaded(val assetPath: String, val accelerator: Accelerator?) : ModelStatus

    data class Failed(val message: String?) : ModelStatus
}
