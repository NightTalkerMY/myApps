package my.nighttalker.sidea

import kotlin.math.PI
import kotlin.math.sin

// Drop starts as the zoom opens. Impact, compression and a small rebound
// finish before the first running stride, even if the song is paused.
internal data class Landing(val height: Float, val squash: Float, val dust: Float)

internal fun landingAt(elapsedMs: Long): Landing? {
    if (elapsedMs >= 1280) return null
    val fall = ((elapsedMs - 420) / 530f).coerceIn(0f, 1f)
    val impact = ((elapsedMs - 950) / 330f).coerceIn(0f, 1f)
    val rebound = ((impact - .32f) / .68f).coerceIn(0f, 1f)
    val squash = sin(PI.toFloat() * (impact / .32f).coerceIn(0f, 1f))
    return Landing(1f - fall * fall + .18f * rebound * (1f - rebound), squash, impact)
}

internal enum class Trick { HEARTS, FLIP, SING }

internal data class Reaction(val trick: Trick, val start: Long) {
    fun progress(now: Long) = ((now - start) / 950f).coerceIn(0f, 1f)
}

// One look over the shoulder per dry spell. The legs keep their running
// rhythm throughout. These cues never wrap back to the beginning.
internal data class LookBack(val turn: Float, val tilt: Float, val wave: Float, val blink: Boolean)

internal fun lookBack(missedFor: Float): LookBack? {
    val age = missedFor - CoinRun.STANDBY_DELAY
    if (age <= 0f || age >= 2.6f) return null
    fun ease(start: Float, length: Float): Float {
        val t = ((age - start) / length).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
    val turn = ease(0f, .34f) - ease(2.26f, .34f)
    val tilt = -13f * ease(.22f, .52f) + 22f * ease(.92f, .68f) - 9f * ease(1.85f, .42f)
    val wave = (ease(.54f, .38f) - ease(1.55f, .44f)) * (.87f + .13f * sin(age * 12f))
    return LookBack(turn, tilt, wave, age in 1.88f..1.99f)
}
