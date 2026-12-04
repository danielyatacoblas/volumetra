package io.github.danielyatacoblas.volumetra.frames

import kotlinx.coroutines.flow.Flow

/**
 * A camera-like source of [CameraFrame]s. Implementations never queue frames:
 * if the consumer is slow, old frames are dropped (backpressure by dropping).
 */
interface FrameSource {
    val kind: FrameSourceKind

    /** Hot stream of the latest frames. */
    val frames: Flow<CameraFrame>

    /** Frames dropped because the consumer was busy. */
    val droppedFrames: Long
}
