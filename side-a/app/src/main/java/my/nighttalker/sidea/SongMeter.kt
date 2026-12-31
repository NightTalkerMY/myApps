package my.nighttalker.sidea

import java.nio.ByteBuffer
import kotlin.math.*

internal data class Voice(val hz: Float = 0f, val energy: Float = 0f) {
    val register get() = when {
        energy == 0f -> Register.REST
        hz < 200 -> Register.LOW
        hz < 510 -> Register.MIDDLE
        else -> Register.HIGH
    }
}

internal enum class Register { REST, LOW, MIDDLE, HIGH }

// Playback and the Compose UI run in the same process. Only a compact reading
// crosses threads. Neither the PCM nor the analysis history leaves the audio thread.
internal object CatChoir {
    @Volatile var voice = Voice()
}

private const val N = 512
private val quiet = Voice()
private val window = DoubleArray(N) { .5 - .5 * cos(2 * PI * it / (N - 1)) }
private val cosine = DoubleArray(N / 2) { cos(-2 * PI * it / N) }
private val sine = DoubleArray(N / 2) { sin(-2 * PI * it / N) }

internal class SongMeter(private val rate: Int, private val channels: Int) {
    private val step = (rate / 9000.0).roundToInt().coerceAtLeast(1)
    private val binHz = rate.toDouble() / (step * N)
    private val real = DoubleArray(N)
    private val imag = DoubleArray(N)
    private var sum = 0.0
    private var count = 0
    private var index = 0
    private var frames = 0L
    private var originUs = Long.MIN_VALUE

    // ExoPlayer can decode ahead of the sound coming from the speakers.
    // Store the center timestamp of each window and sample it at the sink clock.
    private val times = LongArray(96) { Long.MIN_VALUE }
    private val voices = Array(times.size) { quiet }
    private var write = 0

    fun feed(input: ByteBuffer, bufferTimeUs: Long) {
        if (originUs == Long.MIN_VALUE) originUs = bufferTimeUs
        var offset = input.position()
        val stride = channels * 2
        while (offset + stride <= input.limit()) {
            val left = input.getShort(offset).toInt()
            val right = if (channels == 2) input.getShort(offset + 2).toInt() else left
            sum += left + right
            frames++
            offset += stride
            if (++count != step) continue
            real[index++] = sum / (step * 65536.0)
            sum = 0.0
            count = 0
            if (index == N) {
                index = 0
                times[write] = originUs + (frames - N * step / 2) * 1_000_000 / rate
                voices[write] = analyze()
                write = (write + 1) % times.size
            }
        }
    }

    fun at(clockUs: Long): Voice {
        var i = (write + times.size - 1) % times.size
        repeat(times.size) {
            if (times[i] == Long.MIN_VALUE) return quiet
            if (times[i] <= clockUs) return if (clockUs - times[i] < 150_000L) voices[i] else quiet
            i = (i + times.size - 1) % times.size
        }
        return quiet
    }

    private fun analyze(): Voice {
        var power = 0.0
        val mean = real.average()
        for (i in real.indices) {
            val sample = real[i] - mean
            power += sample * sample
            real[i] = sample * window[i]
            imag[i] = 0.0
        }
        val rms = sqrt(power / N)
        if (rms < .001) return quiet
        transform()
        // Blend the strongest musical component with the log-frequency center
        // of the mix, so a persistent bass note doesn't dominate the whole song.
        var peak = 0.0
        var strongest = 0.0
        var center = 0.0
        var weight = 0.0
        for (k in 1 until N / 2) {
            val hz = k * binHz
            if (hz !in 48.0..2400.0) continue
            val amplitude = sqrt(real[k] * real[k] + imag[k] * imag[k])
            if (amplitude > peak) {
                peak = amplitude
                strongest = hz
            }
            center += amplitude * ln(hz)
            weight += amplitude
        }
        if (peak < .01) return quiet
        val pitch = exp(.45 * ln(strongest) + .55 * center / weight)
        val energy = ((20 * log10(rms) + 60) / 48).coerceIn(.08, 1.0)
        return Voice(pitch.toFloat(), energy.toFloat())
    }

    // In-place radix-2 FFT. Reuse the same buffers and twiddle factors for each window.
    private fun transform() {
        for (i in 0 until N) {
            val j = Integer.reverse(i) ushr (32 - Integer.numberOfTrailingZeros(N))
            if (j > i) {
                val tmp = real[i]
                real[i] = real[j]
                real[j] = tmp
            }
        }
        var half = 1
        while (half < N) {
            val stride = N / (half * 2)
            var start = 0
            while (start < N) {
                for (k in 0 until half) {
                    val a = start + k
                    val b = a + half
                    val c = cosine[k * stride]
                    val s = sine[k * stride]
                    val x = real[b] * c - imag[b] * s
                    val y = real[b] * s + imag[b] * c
                    real[b] = real[a] - x
                    imag[b] = imag[a] - y
                    real[a] += x
                    imag[a] += y
                }
                start += half * 2
            }
            half *= 2
        }
    }
}
