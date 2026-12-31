package my.nighttalker.sidea

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlin.math.cos

// Groups of alternating slaloms, broad sweeps and short steps. Each song
// starts at a different point, but seeking to the same time restores the route.
private val waypoints = floatArrayOf(
    0f, -1f, -.35f, .55f, 1f, 0f, .85f, -.1f,
    -.95f, -.6f, .4f, -.6f, .15f, 1f, .6f, -.3f,
    -1f, -.4f, .35f, .98f, .1f, -.85f, .12f, .8f,
)
// A full set of coin timings fits the same four-second cycle as the road markings.
private val gaps = floatArrayOf(0f, .32f, .68f, 1.14f, 1.48f, 1.99f, 2.36f, 2.72f, 3.14f, 3.50f)

internal class DashRoute(seed: Int) {
    private val offset = seed.mod(waypoints.size)
    private val start = seed.mod(32)
    private val mirror = if (seed.mod(2) == 0) 1 else -1

    fun lane(seconds: Float): Float {
        val step = seconds / .85f
        val start = floor(step).toInt()
        val t = step - start
        val eased = t * t * (3f - 2f * t)
        val from = waypoints[(start + offset).mod(waypoints.size)]
        val to = waypoints[(start + offset + 1).mod(waypoints.size)]
        return mirror * (from + (to - from) * eased)
    }

    // In Play mode the displayed coin and the collision check must agree.
    fun playLane(seconds: Float) = lane(seconds).roundToInt().toFloat()

    fun pose(seconds: Float) = Course.at(seconds + start)

    // Keep the run-in clear, then guide the kitten back to the middle.
    fun runIn(duration: Float) = minOf(1.35f, duration * .2f)

    fun hasCoin(time: Float, duration: Float) =
        time >= 0f && (duration <= 0f || time <= duration - runIn(duration))

    fun laneAt(seconds: Float, duration: Float): Float {
        if (duration <= 0f) return lane(seconds)
        val last = duration - runIn(duration)
        if (seconds <= last) return lane(seconds)
        val t = ((seconds - last) / runIn(duration)).coerceIn(0f, 1f)
        return lane(last) * (1f - t * t * (3f - 2f * t))
    }

    fun coinGroupStart(seconds: Float) = floor(seconds / 4).toInt() * gaps.size

    fun coinTime(index: Int) = Math.floorDiv(index, gaps.size) * 4f + gaps[index.mod(gaps.size)]

    fun coinHeight(index: Int): Float = when ((Math.floorDiv(index, gaps.size) + offset).mod(3)) {
        0 -> 34f + 40f * sin(PI.toFloat() * index.mod(gaps.size) / (gaps.size - 1))
        1 -> if (index.mod(2) == 0) 37f else 60f
        else -> 32f + index.mod(4) * 10f
    }
}

// Integrate headings once in world space. One unit is one second of travel.
// Opposing halves join with identical tangents and zero net lateral drift.
internal data class RoadPose(val x: Float, val z: Float, val dx: Float, val dz: Float)

private object Course {
    private const val rate = 32
    private val angles = floatArrayOf(-.19f, .19f, .19f, -.12f, .19f, -.19f, -.19f, .12f, -.19f)
    private val count = (angles.size - 1) * 4 * rate
    private val samples = buildList<RoadPose> {
        var x = 0f
        var z = 0f
        for (i in 0..count) {
            val segment = i / (4 * rate) % (angles.size - 1)
            val t = i % (4 * rate) / (4f * rate)
            val angle = angles[segment] + (angles[segment + 1] - angles[segment]) * t * t * (3 - 2 * t)
            val dx = sin(angle)
            val dz = cos(angle)
            if (i > 0) {
                val previous: RoadPose = get(i - 1)
                x += (previous.dx + dx) / (2 * rate)
                z += (previous.dz + dz) / (2 * rate)
            }
            add(RoadPose(x, z, dx, dz))
        }
    }

    fun at(distance: Float): RoadPose {
        val sample = distance * rate
        val i = floor(sample).toInt()
        val fraction = sample - i
        val index = i.mod(count)
        val a = samples[index]
        val b = samples[index + 1]
        return RoadPose(
            a.x + (b.x - a.x) * fraction,
            a.z + (b.z - a.z) * fraction + Math.floorDiv(i, count) * samples.last().z,
            a.dx + (b.dx - a.dx) * fraction,
            a.dz + (b.dz - a.dz) * fraction,
        )
    }
}
