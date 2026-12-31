package my.nighttalker.sidea

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

internal class Jump(val direction: Int, val target: Float)

// A layer is a song's route aligned with the visible scenery. Offsets are
// whole four-second cycles shared by the trees, road markings and coin groups.
internal data class RouteLayer(
    val route: DashRoute, val duration: Float, val offset: Float = 0f, val weight: Float = 1f,
)

internal data class Scene(val seconds: Float, val layers: List<RouteLayer>) {
    constructor(seconds: Float, route: DashRoute, duration: Float) :
        this(seconds, listOf(RouteLayer(route, duration)))

    inline fun mix(value: (RouteLayer) -> Float): Float {
        var total = 0f
        for (i in layers.indices) total += layers[i].weight * value(layers[i])
        return total
    }

    // Round the tightest slaloms at sprint speed. Coins and the kitten share
    // this path, and the exact authored lanes return as the sprint eases out.
    fun lane(at: Float, boost: Float = 0f) = mix {
        val x = at + it.offset
        val center = it.route.laneAt(x, it.duration)
        if (boost == 0f) center else {
            val span = .34f * boost
            .5f * center + .25f * (it.route.laneAt(x - span, it.duration) + it.route.laneAt(x + span, it.duration))
        }
    }
    fun coinHeight(index: Int) = mix { it.route.coinHeight(index + it.route.coinGroupStart(it.offset)) }
    val clock get() = seconds + mix { it.offset }
    val duration get() = mix { it.duration }
}

// Start from the last rendered scene, including any partial route blend. The
// player seeks immediately, but its new position never becomes the start pose.
internal class Sprint(
    scene: Scene, val jump: Jump, val startNanos: Long, velocity: Float, private val initialBoost: Float,
    private val playing: Boolean = true,
) {
    private val distance = (jump.target - scene.seconds) * jump.direction
    private val cycles = if (distance in -.5f..5f) 0f else floor((distance - 1f) / 4f)
    private val skipped = 4f * cycles * jump.direction
    private val start = scene.seconds + skipped
    private val travel = jump.target - start
    val duration = (.65f + abs(travel) * .185f).coerceAtMost(1.58f)
    private val tangent = velocity.coerceIn(-4f, 4f) * duration
    // Keep the work per frame bounded when the buttons are tapped continuously.
    private val source = scene.layers.let { layers ->
        val kept = if (layers.size <= 8) layers else layers.sortedByDescending { it.weight }.take(8)
        val total = kept.sumOf { it.weight.toDouble() }.toFloat()
        kept.map { it.copy(offset = it.offset - skipped, weight = it.weight / total) }
    }

    fun fraction(nanos: Long) = ((nanos - startNanos) * 1e-9f / duration).coerceIn(0f, 1f)

    fun boost(t: Float) = (initialBoost * (1f - t) + sin(Math.PI.toFloat() * t)).coerceIn(0f, 1f)

    fun sample(t: Float, clock: Float, route: DashRoute, duration: Float): Scene {
        if (t >= 1f) return Scene(clock, route, duration)
        val ease = t * t * (3f - 2f * t)
        val remaining = 1f - t
        // Cubic Hermite motion preserves momentum on repeated taps. Fade the
        // live clock in gradually to absorb jumps while the audio seek settles.
        val predicted = if (playing) this.duration * t else 0f
        val sync = (2f * t - 1f).coerceAtLeast(0f)
        val elapsed = predicted + (clock - jump.target - predicted) * sync * sync * (3f - 2f * sync)
        val time = start + travel * ease + tangent * t * remaining * remaining +
            elapsed * t * (2f - t)
        val layers = buildList {
            for (layer in source) add(layer.copy(weight = layer.weight * (1f - ease)))
            add(RouteLayer(route, duration, weight = ease))
        }
        return Scene(time, layers)
    }
}
