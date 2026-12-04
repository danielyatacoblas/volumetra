package io.github.danielyatacoblas.volumetra.frames

/**
 * 2D affine map `(x, y) → (a·x + b·y + c, d·x + e·y + f)`.
 * Used to move overlay points between image and view coordinates.
 */
data class Affine2D(
    val a: Double,
    val b: Double,
    val c: Double,
    val d: Double,
    val e: Double,
    val f: Double
) {
    fun mapX(x: Double, y: Double): Double = a * x + b * y + c

    fun mapY(x: Double, y: Double): Double = d * x + e * y + f

    fun map(x: Double, y: Double): Pair<Double, Double> = mapX(x, y) to mapY(x, y)

    /** Inverse map, or null when singular. */
    fun inverse(): Affine2D? {
        val det = a * e - b * d
        if (kotlin.math.abs(det) < EPS) return null
        val ia = e / det
        val ib = -b / det
        val id = -d / det
        val ie = a / det
        return Affine2D(ia, ib, -(ia * c + ib * f), id, ie, -(id * c + ie * f))
    }

    companion object {
        private const val EPS = 1e-12
        val IDENTITY = Affine2D(1.0, 0.0, 0.0, 0.0, 1.0, 0.0)

        /** Affine map fixed by three point pairs: (0,0)→p0, (1,0)→p1, (0,1)→p2. */
        fun fromUnitTriangle(p0x: Double, p0y: Double, p1x: Double, p1y: Double, p2x: Double, p2y: Double): Affine2D =
            Affine2D(p1x - p0x, p2x - p0x, p0x, p1y - p0y, p2y - p0y, p0y)

        /**
         * Normalized image → normalized view for a preview that rotates the sensor image by
         * [rotationDegrees] clockwise and scales it to fill the view (center crop).
         */
        fun centerCrop(
            imageWidth: Int,
            imageHeight: Int,
            rotationDegrees: Int,
            viewWidth: Int,
            viewHeight: Int
        ): Affine2D {
            val rotated = rotationDegrees % 180 != 0
            val rw = if (rotated) imageHeight.toDouble() else imageWidth.toDouble()
            val rh = if (rotated) imageWidth.toDouble() else imageHeight.toDouble()
            val scale = maxOf(viewWidth / rw, viewHeight / rh)
            val sx = rw * scale / viewWidth
            val sy = rh * scale / viewHeight
            val ox = (1 - sx) / 2
            val oy = (1 - sy) / 2
            // Rotation of normalized coords (clockwise).
            val rot = when (((rotationDegrees % 360) + 360) % 360) {
                0 -> IDENTITY
                90 -> Affine2D(0.0, -1.0, 1.0, 1.0, 0.0, 0.0)
                180 -> Affine2D(-1.0, 0.0, 1.0, 0.0, -1.0, 1.0)
                270 -> Affine2D(0.0, 1.0, 0.0, -1.0, 0.0, 1.0)
                else -> throw IllegalArgumentException("rotation must be a multiple of 90: $rotationDegrees")
            }
            val crop = Affine2D(sx, 0.0, ox, 0.0, sy, oy)
            return crop.compose(rot)
        }
    }

    /** this ∘ other: first [other], then this. */
    fun compose(other: Affine2D): Affine2D = Affine2D(
        a * other.a + b * other.d,
        a * other.b + b * other.e,
        a * other.c + b * other.f + c,
        d * other.a + e * other.d,
        d * other.b + e * other.e,
        d * other.c + e * other.f + f
    )
}
