package my.nighttalker.sidea

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

class SongMeterTest {
    private fun signal(hz: Int, rate: Int = 48000, channels: Int = 1, level: Int = 5000): ByteBuffer {
        val pcm = ByteBuffer.allocateDirect(rate / 4 * channels * 2).order(ByteOrder.nativeOrder())
        repeat(rate / 4) { i ->
            val value = (level * sin(2 * PI * hz * i / rate)).toInt().toShort()
            repeat(channels) { pcm.putShort(value) }
        }
        pcm.flip()
        return pcm
    }

    @Test fun recognizesPitchAcrossFormatsAndLeavesPlaybackBytesUntouched() {
        for (rate in listOf(8000, 44100, 48000, 96000)) {
            for (channels in 1..2) {
                for (hz in listOf(110, 330, 880)) {
                    val meter = SongMeter(rate, channels)
                    val data = signal(hz, rate, channels).asReadOnlyBuffer().order(ByteOrder.nativeOrder())
                    meter.feed(data, 0)
                    assertEquals(0, data.position())
                    assertEquals(hz.toFloat(), meter.at(170000).hz, 15f)
                }
            }
        }
    }

    @Test fun followsSinkTimeNotLastDecodedBuffer() {
        val meter = SongMeter(48000, 1)
        val start = 10_000_000_000L
        listOf(110, 330, 880, 0).forEachIndexed { index, hz ->
            meter.feed(signal(hz), start + index * 250000)
        }
        assertEquals(Register.REST, meter.at(start - 1).register)
        assertEquals(Register.LOW, meter.at(start + 150000).register)
        assertEquals(Register.MIDDLE, meter.at(start + 400000).register)
        assertEquals(Register.HIGH, meter.at(start + 650000).register)
        assertEquals(Register.REST, meter.at(start + 900000).register)
    }

    @Test fun silenceAndQuietNoiseRestWhileLoudNotesOpenMouthFurther() {
        fun reading(level: Int): Voice {
            val meter = SongMeter(48000, 1)
            meter.feed(signal(400, level = level), 0)
            return meter.at(130000)
        }
        assertEquals(Voice(), reading(0))
        assertEquals(Voice(), reading(5))
        assertTrue(reading(500).energy < reading(8000).energy)
    }

    @Test fun splitBuffersAndExpiredReadings() {
        val meter = SongMeter(48000, 2)
        val source = signal(600, channels = 2)
        val end = source.limit()
        while (source.position() < end) {
            source.limit(min(source.position() + 1024, end))
            meter.feed(source, 0)
            source.position(source.limit())
        }
        assertEquals(Register.HIGH, meter.at(160000).register)
        assertEquals(Register.REST, meter.at(500000).register)
    }
}
