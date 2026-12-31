package my.nighttalker.sidea

import kotlin.math.min

internal enum class Greeting { WAITING, ARRIVING, CHEERING }

internal fun catMarker(index: Int) = .18f + index * .32f

// Keep the greeting brief on long tracks and separate the three jumps on short ones.
internal fun greetingOffset(index: Int, position: Float, duration: Long): Float {
    if (duration <= 0) return Float.NEGATIVE_INFINITY
    val window = min(850f, duration * .075f)
    return (position - duration * catMarker(index)) / window
}

internal fun greetingAt(offset: Float) = when {
    offset < -1f -> Greeting.WAITING
    offset <= 1f -> Greeting.ARRIVING
    else -> Greeting.CHEERING
}

internal fun jumpTarget(position: Long, duration: Long, direction: Int) =
    (position + direction * 10_000L).coerceIn(0, duration.coerceAtLeast(0))

