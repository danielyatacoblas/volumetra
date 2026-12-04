package io.github.danielyatacoblas.volumetra.feature.measure

import io.github.danielyatacoblas.volumetra.spatial.BoxDimensions
import io.github.danielyatacoblas.volumetra.spatial.FaceSize
import io.github.danielyatacoblas.volumetra.spatial.ReferenceMeasurer
import io.github.danielyatacoblas.volumetra.spatial.Vec2

/**
 * No-AR flow with an ID-1 card (85.60 × 53.98 mm) as scale reference.
 *
 * Two captures: top face, then a side face. In each, the user taps the card's 4 corners
 * (TL, TR, BR, BL) and the face's 4 corners. Points are image pixels of the frozen frame.
 * Card and face must lie on the same plane; the IMU only guides the user to hold the phone level.
 */
class ReferenceFlow {
    enum class Step(val prompt: String) {
        TOP_CARD("Cara superior: toca las 4 esquinas de la tarjeta (sup-izq, sup-der, inf-der, inf-izq)"),
        TOP_FACE("Cara superior: toca las 4 esquinas de la caja"),
        SIDE_CARD("Cara lateral: apoya la tarjeta en un lado y toca sus 4 esquinas"),
        SIDE_FACE("Cara lateral: toca las 4 esquinas de ese lado"),
        DONE("Listo"),
        FAILED("No se pudo calcular: repite con la tarjeta bien visible")
    }

    var step: Step = Step.TOP_CARD
        private set

    private val points = mutableListOf<Vec2>()
    private var topCard: List<Vec2> = emptyList()
    private var top: FaceSize? = null
    private var sideCard: List<Vec2> = emptyList()

    var result: BoxDimensions? = null
        private set

    /** Taps collected in the current step. */
    val currentPoints: List<Vec2> get() = points.toList()

    fun tap(p: Vec2): Step {
        if (step == Step.DONE || step == Step.FAILED) return step
        points += p
        if (points.size < CORNERS) return step
        val quad = points.toList()
        points.clear()
        step = when (step) {
            Step.TOP_CARD -> {
                topCard = quad
                Step.TOP_FACE
            }

            Step.TOP_FACE -> {
                top = ReferenceMeasurer.measureFace(topCard, quad)
                if (top == null) Step.FAILED else Step.SIDE_CARD
            }

            Step.SIDE_CARD -> {
                sideCard = quad
                Step.SIDE_FACE
            }

            Step.SIDE_FACE -> {
                val side = ReferenceMeasurer.measureFace(sideCard, quad)
                val t = top
                if (side == null || t == null) {
                    Step.FAILED
                } else {
                    result = ReferenceMeasurer.combine(t, side)
                    Step.DONE
                }
            }

            Step.DONE, Step.FAILED -> step
        }
        return step
    }

    fun undo() {
        if (points.isNotEmpty()) points.removeAt(points.lastIndex)
    }

    fun reset() {
        step = Step.TOP_CARD
        points.clear()
        topCard = emptyList()
        sideCard = emptyList()
        top = null
        result = null
    }

    private companion object {
        const val CORNERS = 4
    }
}
