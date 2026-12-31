package my.nighttalker.sidea

import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

// Gains in dB. These are listening preferences, not measurements of individual devices.
enum class SoundProfile(
    val title: String, val description: String,
    val bass: Double, val warmth: Double, val presence: Double, val treble: Double,
) {
    ORIGINAL("Original", "No equalization", 0.0, 0.0, 0.0, 0.0),
    BLUETOOTH("Bluetooth earbuds", "Tighter bass and clearer vocals", 1.5, -1.5, 1.8, 0.5),
    WIRED("Wired earphones / IEMs", "Light warmth and softer highs", 1.0, 0.7, 0.0, -1.8),
    OVER_EAR("Over-ear headphones", "Deeper lows and brighter detail", 2.5, -0.8, 0.5, 1.8),
    CAR("Car audio", "Less boom and more vocal presence", -2.0, -1.5, 2.5, 0.8),
    PHONE("Phone speakers", "Less deep bass and fuller midrange", -6.0, 2.0, 1.5, -0.5);

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.name == key } ?: ORIGINAL
    }
}

// Peaking EQ biquad, transposed direct form II. Each channel has independent history.
private class Peak(rate: Int, hz: Double, gainDb: Double, q: Double) {
    private val a = 10.0.pow(gainDb / 40)
    private val w = 2 * PI * hz / rate
    private val alpha = sin(w) / (2 * q)
    private val divisor = 1 + alpha / a
    private val b0 = (1 + alpha * a) / divisor
    private val b1 = -2 * cos(w) / divisor
    private val b2 = (1 - alpha * a) / divisor
    private val a2 = (1 - alpha / a) / divisor
    private var z1 = 0.0
    private var z2 = 0.0

    fun filter(input: Double): Double {
        val output = input * b0 + z1
        z1 = b1 * (input - output) + z2
        z2 = input * b2 - output * a2
        return output
    }

    fun clear() { z1 = 0.0; z2 = 0.0 }
}

private class Channel(rate: Int, profile: SoundProfile) {
    private val bands = buildList {
        fun band(hz: Double, gain: Double, q: Double) {
            if (gain != 0.0 && hz < rate * 0.45) add(Peak(rate, hz, gain, q))
        }
        band(95.0, profile.bass, 0.75)
        band(320.0, profile.warmth, 0.95)
        band(2600.0, profile.presence, 0.85)
        band(8200.0, profile.treble, 0.8)
    }

    fun clear() = bands.forEach { it.clear() }

    fun process(sample: Double): Double {
        if (bands.isEmpty()) return sample
        var output = sample * 0.9
        for (i in bands.indices) output = bands[i].filter(output)
        // Ease the strongest peaks toward full scale, leaving quiet samples linear.
        val excess = abs(output) - 0.88
        return if (excess <= 0) output else output.sign * (0.88 + 0.12 * excess / (0.12 + excess))
    }
}

/** Processes interleaved 16-bit PCM without allocating per sample or changing the frame count. */
internal class PureSound(rate: Int, private val channels: Int, initial: SoundProfile) {
    private val filters = SoundProfile.entries.map { profile -> Array(channels) { Channel(rate, profile) } }
    private val fadeFrames = (rate / 40).coerceAtLeast(1)
    private var active = initial
    private var target = initial
    private var remaining = 0

    fun process(input: ByteBuffer, output: ByteBuffer, selected: SoundProfile) {
        if (!input.hasRemaining()) return
        if (remaining == 0 && selected != active) {
            target = selected
            filters[target.ordinal].forEach { it.clear() }
            remaining = fadeFrames
        }
        if (remaining == 0 && active == SoundProfile.ORIGINAL) {
            output.put(input)
            return
        }
        while (input.hasRemaining()) {
            val mix = if (remaining > 0) 1.0 - (remaining - 1).toDouble() / fadeFrames else 0.0
            for (i in 0 until channels) {
                val sample = input.short / 32768.0
                var value = filters[active.ordinal][i].process(sample)
                if (remaining > 0) {
                    val next = filters[target.ordinal][i].process(sample)
                    value += mix * (next - value)
                }
                output.putShort((value * 32768).roundToInt().coerceIn(-32768, 32767).toShort())
            }
            if (remaining > 0 && --remaining == 0) active = target
        }
    }
}
