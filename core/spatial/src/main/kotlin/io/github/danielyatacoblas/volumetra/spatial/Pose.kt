package io.github.danielyatacoblas.volumetra.spatial

/**
 * Rigid transform mapping local (e.g. camera) coordinates to world: world = R * p + t.
 */
data class Pose(val translation: Vec3, val rotation: Quaternion) {
    /** Maps a local point to the parent/world frame. */
    fun transformPoint(p: Vec3): Vec3 = rotation.rotate(p) + translation

    /** Rotates a direction (translation is ignored). */
    fun rotateVector(v: Vec3): Vec3 = rotation.rotate(v)

    /** Inverse transform (world to local). */
    fun inverse(): Pose {
        val inv = rotation.inverse()
        return Pose(-inv.rotate(translation), inv)
    }

    /** Composition this * other: applies [other] first, then this. */
    fun compose(other: Pose): Pose = Pose(
        translation + rotation.rotate(other.translation),
        (rotation * other.rotation).normalized()
    )

    companion object {
        /** Identity transform. */
        val IDENTITY: Pose = Pose(Vec3.ZERO, Quaternion.IDENTITY)

        /** Builds a pose from ARCore's float translation and (x, y, z, w) quaternion. */
        fun fromArCore(tx: Float, ty: Float, tz: Float, qx: Float, qy: Float, qz: Float, qw: Float): Pose = Pose(
            Vec3(tx.toDouble(), ty.toDouble(), tz.toDouble()),
            Quaternion(qx.toDouble(), qy.toDouble(), qz.toDouble(), qw.toDouble()).normalized()
        )
    }
}
