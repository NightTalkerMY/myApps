package my.nighttalker.sidea

import org.junit.Assert.*
import org.junit.Test

class ProgressTest {
    @Test fun movingThePawInEitherDirectionRestoresTheCorrectStages() {
        fun stages(time: Float) = (0..2).map { greetingAt(greetingOffset(it, time, 100_000L)) }
        val before = Greeting.WAITING
        val at = Greeting.ARRIVING
        val after = Greeting.CHEERING
        assertEquals(listOf(before, before, before), stages(0f))
        assertEquals(listOf(at, before, before), stages(18000f))
        assertEquals(listOf(after, at, before), stages(50000f))
        assertEquals(listOf(after, after, at), stages(82000f))
        assertEquals(listOf(after, after, after), stages(100000f))
        assertEquals(listOf(after, before, before), stages(25000f))
    }

    @Test fun shortSongsHaveSeparateGreetingsAndUnknownDurationWaits() {
        for (i in 0..2) {
            val time = catMarker(i) * 2000
            assertEquals(1, (0..2).count { greetingAt(greetingOffset(it, time, 2000)) == Greeting.ARRIVING })
            assertEquals(Greeting.WAITING, greetingAt(greetingOffset(i, time, 0)))
        }
    }

    @Test fun jumpsStopAtTrackBoundaries() {
        assertEquals(0L, jumpTarget(3000, 32000, -1))
        assertEquals(32000L, jumpTarget(25000, 32000, 1))
        assertEquals(11000L, jumpTarget(1000, 32000, 1))
        assertEquals(1000L, jumpTarget(11000, 32000, -1))
    }

}
