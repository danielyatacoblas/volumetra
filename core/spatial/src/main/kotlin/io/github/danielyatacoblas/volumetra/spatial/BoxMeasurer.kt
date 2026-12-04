package io.github.danielyatacoblas.volumetra.spatial

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min

/**
 * Tuning of [BoxMeasurer]. Distances in meters.
 *
 * @property minHeightAboveGroundM points at or below this height are treated as floor.
 * @property heightPercentile percentile of point heights that seeds the top-face height.
 * @property trimFraction fraction trimmed at each end when fitting the footprint.
 * @property clusterCellM grid cell size for the 2D flood-fill clustering.
 * @property minPoints minimum number of box points required for a result.
 */
data class BoxMeasureParams(
    val minHeightAboveGroundM: Double = 0.015,
    val heightPercentile: Double = 0.97,
    val trimFraction: Double = 0.02,
    val clusterCellM: Double = 0.02,
    val minPoints: Int = 40
)

/**
 * A measured box: dimensions, footprint corners on the ground and top corners (world, CCW seen
 * from above), number of box points used, and a 0..1 confidence.
 */
data class BoxMeasurement(
    val dimensions: BoxDimensions,
    val footprint: List<Vec3>,
    val topCorners: List<Vec3>,
    val pointCount: Int,
    val confidence: Double
)

/**
 * Measures a box resting on a ground plane from a world-space point cloud.
 *
 * Steps: keep points higher than [BoxMeasureParams.minHeightAboveGroundM]; express them in a 2D
 * orthonormal basis of the ground; flood-fill cluster on a grid of [BoxMeasureParams.clusterCellM];
 * keep the cluster containing (or nearest to) the seed projection, or the largest without seed.
 * Height: the [BoxMeasureParams.heightPercentile] of cluster heights, refined to the median of the
 * heights within one cluster cell of it (the top face). Footprint: [MinAreaRect] of the cluster.
 *
 * Confidence heuristic = countScore * spreadScore, where countScore = min(1, n / (10 * minPoints))
 * and spreadScore = exp(-sigma / 1 cm) with sigma the robust (MAD) spread of top-face heights.
 */
class BoxMeasurer(private val params: BoxMeasureParams = BoxMeasureParams()) {
    /** Measures the box nearest to [seed] (or the largest); null when fewer than minPoints remain. */
    fun measure(points: List<Vec3>, ground: Plane, seed: Vec3? = null): BoxMeasurement? {
        if (points.size < params.minPoints) return null
        val basis = GroundBasis.of(ground)
        val coords = ArrayList<Vec2>()
        val heights = ArrayList<Double>()
        for (p in points) {
            val h = basis.heightOf(p)
            if (h > params.minHeightAboveGroundM) {
                coords.add(basis.to2D(p))
                heights.add(h)
            }
        }
        if (coords.size < params.minPoints) return null
        val clusters = clusterGrid(coords).filter { it.indices.size >= params.minPoints }
        val chosen = pickCluster(clusters, coords, seed?.let { basis.to2D(it) }) ?: return null

        val clusterPoints = chosen.indices.map { coords[it] }
        val clusterHeights = DoubleArray(chosen.indices.size) { heights[chosen.indices[it]] }
        clusterHeights.sort()
        val seedHeight = quantileSorted(clusterHeights, params.heightPercentile.coerceIn(0.0, 1.0))
        val topBand = clusterHeights.filter { abs(it - seedHeight) <= params.clusterCellM }.toDoubleArray()
        val height = if (topBand.isEmpty()) seedHeight else medianOf(topBand)
        if (height <= 0.0) return null

        val rect = MinAreaRect.fit(clusterPoints, params.trimFraction) ?: return null
        val footprint = rect.corners.map { basis.to3D(it, 0.0) }
        val top = rect.corners.map { basis.to3D(it, height) }

        val countScore = min(1.0, chosen.indices.size / (10.0 * params.minPoints))
        val spreadScore = exp(-robustSigmaOf(topBand) / SPREAD_SCALE_M)
        val confidence = (countScore * spreadScore).coerceIn(0.0, 1.0)

        return BoxMeasurement(
            dimensions = BoxDimensions(rect.length, rect.width, height),
            footprint = footprint,
            topCorners = top,
            pointCount = chosen.indices.size,
            confidence = confidence
        )
    }

    private class Cluster(val cells: Set<Long>, val indices: List<Int>)

    private fun keyOf(p: Vec2): Long {
        val ix = floor(p.x / params.clusterCellM).toInt()
        val iy = floor(p.y / params.clusterCellM).toInt()
        return cellKey(ix, iy)
    }

    private fun cellKey(ix: Int, iy: Int): Long = (ix.toLong() shl 32) or (iy.toLong() and 0xFFFFFFFFL)

    private fun clusterGrid(coords: List<Vec2>): List<Cluster> {
        val grid = HashMap<Long, MutableList<Int>>()
        for (i in coords.indices) {
            grid.getOrPut(keyOf(coords[i])) { ArrayList() }.add(i)
        }
        val visited = HashSet<Long>()
        val result = ArrayList<Cluster>()
        for (start in grid.keys) {
            if (!visited.add(start)) continue
            val cells = HashSet<Long>()
            val indices = ArrayList<Int>()
            val queue = ArrayDeque<Long>()
            queue.addLast(start)
            while (queue.isNotEmpty()) {
                val key = queue.removeFirst()
                cells.add(key)
                indices.addAll(grid.getValue(key))
                val ix = (key shr 32).toInt()
                val iy = key.toInt()
                for (dx in -1..1) {
                    for (dy in -1..1) {
                        val next = cellKey(ix + dx, iy + dy)
                        if (next in grid && visited.add(next)) queue.addLast(next)
                    }
                }
            }
            result.add(Cluster(cells, indices))
        }
        return result
    }

    private fun pickCluster(clusters: List<Cluster>, coords: List<Vec2>, seed2: Vec2?): Cluster? {
        if (clusters.isEmpty()) return null
        if (seed2 == null) return clusters.maxByOrNull { it.indices.size }
        val key = keyOf(seed2)
        val containing = clusters.firstOrNull { key in it.cells }
        if (containing != null) return containing
        return clusters.minByOrNull { c -> c.indices.minOf { i -> coords[i].distanceTo(seed2) } }
    }

    private companion object {
        const val SPREAD_SCALE_M = 0.01
    }
}

/**
 * Orthonormal frame on a ground plane: origin on the plane, in-plane axes [e1], [e2] and the
 * upward unit [normal] (e1 x e2 = normal, so CCW in 2D is CCW seen from above).
 */
internal class GroundBasis private constructor(
    val origin: Vec3,
    val e1: Vec3,
    val e2: Vec3,
    val normal: Vec3
) {
    fun heightOf(p: Vec3): Double = (p - origin) dot normal

    fun to2D(p: Vec3): Vec2 {
        val q = p - origin
        return Vec2(q dot e1, q dot e2)
    }

    fun to3D(p: Vec2, height: Double): Vec3 = origin + e1 * p.x + e2 * p.y + normal * height

    companion object {
        fun of(ground: Plane): GroundBasis {
            val unit = ground.normalized()
            val plane = if (unit.normal.y < 0.0) unit.flipped() else unit
            val n = plane.normal
            val origin = plane.closestPointToOrigin()
            val ref = if (abs(n.x) < 0.9) Vec3(1.0, 0.0, 0.0) else Vec3(0.0, 0.0, 1.0)
            val e1 = (ref - n * (n dot ref)).normalized()
            val e2 = n cross e1
            return GroundBasis(origin, e1, e2, n)
        }
    }
}
