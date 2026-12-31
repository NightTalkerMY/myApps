package my.nighttalker.sidea

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

class PureSoundTest {
    private fun PureSound.render(samples: ShortArray, profile: SoundProfile): ShortArray {
        val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        val output = ByteBuffer.allocateDirect(input.capacity()).order(ByteOrder.nativeOrder())
        input.asShortBuffer().put(samples)
        process(input, output, profile)
        assertFalse(input.hasRemaining())
        assertEquals(input.capacity(), output.position())
        output.flip()
        return ShortArray(samples.size) { output.short }
    }

    @Test fun originalAcceptsSharedEmptyBufferAndPreservesEverySample() {
        val engine = PureSound(44100, 2, SoundProfile.ORIGINAL)
        val empty = ByteBuffer.allocateDirect(0)
        engine.process(empty, empty, SoundProfile.ORIGINAL)
        val ramp = ShortArray(65536) { it.toShort() }
        assertArrayEquals(ramp, engine.render(ramp, SoundProfile.ORIGINAL))
    }

    @Test fun allProfilesRoundTripAndUnknownKeysDefaultToOriginal() {
        for (profile in SoundProfile.entries) assertEquals(profile, SoundProfile.fromKey(profile.name))
        assertEquals(SoundProfile.ORIGINAL, SoundProfile.fromKey(null))
        assertEquals(SoundProfile.ORIGINAL, SoundProfile.fromKey("missing"))
    }

    @Test fun presetsHaveDistinctResponsesAtTheirTargetFrequencies() {
        fun gain(profile: SoundProfile, frequency: Int): Double {
            val input = ShortArray(24000) { (sin(2 * PI * frequency * it / 48000) * 8000).toInt().toShort() }
            val out = PureSound(48000, 1, profile).render(input, profile)
            return out.takeLast(12000).maxOf { abs(it.toInt()) } / 8000.0
        }
        assertTrue(gain(SoundProfile.BLUETOOTH, 2600) > gain(SoundProfile.BLUETOOTH, 320))
        assertTrue(gain(SoundProfile.WIRED, 320) > gain(SoundProfile.WIRED, 8200))
        assertTrue(gain(SoundProfile.OVER_EAR, 95) > 1.1)
        assertTrue(gain(SoundProfile.CAR, 2600) > 1.1)
        assertTrue(gain(SoundProfile.PHONE, 95) < 0.6)
        assertEquals(6, SoundProfile.entries.map { gain(it, 95) }.distinct().size)
    }

    @Test fun noChannelBleedOrOverflowAtFullScale() {
        for (rate in listOf(8000, 44100, 48000, 96000)) {
            for (profile in SoundProfile.entries.drop(1)) {
                val engine = PureSound(rate, 2, profile)
                val input = ShortArray(8192) { if (it % 4 == 0) Short.MAX_VALUE else 0 }
                val out = engine.render(input, profile)
                assertTrue(out.indices.all { it % 2 == 0 || out[it].toInt() == 0 })
                assertTrue(out.all { abs(it.toInt()) < 32767 })
                assertTrue(out[0] > 0)
            }
        }
    }

    @Test fun switchingToOriginalFadesAcrossMultipleBuffersThenBypasses() {
        val engine = PureSound(48000, 1, SoundProfile.ORIGINAL)
        val block = ShortArray(400) { 10000 }
        val first = engine.render(block, SoundProfile.PHONE)
        assertEquals(10000.0, first[0].toDouble(), 5.0)
        repeat(4) { engine.render(block, SoundProfile.PHONE) }
        val back = engine.render(block, SoundProfile.ORIGINAL)
        assertTrue(back[0] in 8990..9010)
        repeat(2) { engine.render(block, SoundProfile.ORIGINAL) }
        assertArrayEquals(block, engine.render(block, SoundProfile.ORIGINAL))
    }
}
