package my.nighttalker.sidea

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import kotlin.math.abs
import kotlin.math.sign

internal data class CoinScore(
    val caught: Int = 0,
    val attempts: Int = 0,
    val streak: Int = 0,
) {
    val muted get() = attempts > 0 && streak == 0
    fun record(hit: Boolean) = CoinScore(
        caught + if (hit) 1 else 0, attempts + 1, if (hit) streak + 1 else 0,
    )
}

internal data class Pickup(val index: Int, val hit: Boolean, val time: Long)

// A swipe is directional and independent of where the finger lands.
internal fun swipeDirection(dx: Float, dy: Float, threshold: Float): Int =
    if (abs(dx) >= threshold && abs(dx) > abs(dy) * 1.25f) dx.sign.toInt() else 0

// The same lane units as the road renderer. At the kitten's feet the coin
// overlaps a paw when their centers are within about 0.6 lane widths.
internal class CoinRun {
    var score by mutableStateOf(CoinScore())
        private set
    var target by mutableFloatStateOf(0f)
        private set
    var lane = 0f
        private set
    var last: Pickup? = null
        private set
    // Time only advances during scored playback. Further misses do not
    // restart the look-back, and pausing or skipping does not age it.
    var missedFor = 0f
        private set
    var waiting by mutableStateOf(false)
        private set
    private var slideStart = 0f
    private var slideTime = 0f
    private var previousTime: Float? = null
    private var previousLane = 0f

    companion object {
        const val STANDBY_DELAY = 1.5f
        // Restore the run after rotation without judging any coins that passed
        // while the screen was being recreated.
        val saver = listSaver<CoinRun, Number>(
            save = { listOf(it.score.caught, it.score.attempts, it.score.streak, it.target, it.lane, it.missedFor) },
            restore = { values ->
                CoinRun().apply {
                    score = CoinScore(values[0].toInt(), values[1].toInt(), values[2].toInt())
                    target = values[3].toFloat()
                    lane = values[4].toFloat()
                    slideStart = lane
                    missedFor = values[5].toFloat()
                    waiting = missedFor >= STANDBY_DELAY
                }
            },
        )
    }

    fun swipe(direction: Int) {
        // Queue from the destination, so two quick swipes can cross both lanes.
        val next = (target + direction.coerceIn(-1, 1)).coerceIn(-1f, 1f)
        if (target == next) return
        target = next
        slideStart = lane
        slideTime = 0f
    }

    fun move(dt: Float) {
        if (lane == target) return
        slideTime += dt
        val t = (slideTime / .16f).coerceIn(0f, 1f)
        lane = if (t == 1f) target else slideStart + (target - slideStart) * t * t * (3f - 2f * t)
    }

    fun suspendScoring() {
        previousTime = null
        last = null
    }

    fun advance(route: DashRoute, seconds: Float, duration: Float, now: Long) {
        val from = previousTime
        val startLane = previousLane
        previousTime = seconds
        previousLane = lane
        // Ignore discontinuities, including seeks from the notification.
        if (from == null || seconds <= from || seconds - from > .65f) return

        if (score.muted) missedFor += seconds - from

        // Judge at the crossing itself, even if a display frame was skipped.
        var index = route.coinGroupStart(from)
        while (true) {
            val arrival = route.coinTime(index)
            if (arrival > seconds) break
            if (arrival > from && route.hasCoin(arrival, duration)) {
                val fraction = (arrival - from) / (seconds - from)
                val position = startLane + (lane - startLane) * fraction
                val hit = abs(route.playLane(arrival) - position) <= .62f
                if (hit) missedFor = 0f
                else if (!score.muted) missedFor = seconds - arrival
                score = score.record(hit)
                last = Pickup(index, hit, now)
            }
            index++
        }
        waiting = missedFor >= STANDBY_DELAY
    }
}
