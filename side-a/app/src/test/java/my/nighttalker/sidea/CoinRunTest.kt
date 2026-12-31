package my.nighttalker.sidea

import org.junit.Assert.*
import org.junit.Test

class CoinRunTest {
    private val route = DashRoute(0)
    private val game = CoinRun()

    @Test fun missMutesAndTheNextHitBringsMusicBack() {
        game.advance(route, 0f, 60f, 0)
        game.advance(route, .33f, 60f, 330)
        assertEquals(CoinScore(1, 1, 1), game.score)
        assertFalse(game.score.muted)
        game.advance(route, .69f, 60f, 690)
        assertTrue(game.score.muted)
        assertEquals(CoinScore(1, 2, 0), game.score)
        game.swipe(-1)
        game.move(.2f)
        game.advance(route, 1.15f, 60f, 1150)
        assertFalse(game.score.muted)
        assertEquals(CoinScore(2, 3, 1), game.score)
    }

    @Test fun steeringIsBoundedAndContinuesAfterRelease() {
        game.swipe(1)
        game.move(.04f)
        assertTrue(game.lane in .1f.. .5f)
        repeat(24) { game.move(.04f) }
        assertEquals(1f, game.lane, .001f)
        game.swipe(1)
        assertEquals(1f, game.target, .001f)
        game.swipe(-1)
        assertEquals(0f, game.target, .001f)
        game.move(.05f)
        game.swipe(-1)
        game.move(1f)
        assertEquals(-1f, game.lane, .001f)
    }

    @Test fun horizontalSwipesIgnoreTapsAndVerticalMotion() {
        assertEquals(0, swipeDirection(0f, 0f, 18f))
        assertEquals(0, swipeDirection(11f, 0f, 18f))
        assertEquals(0, swipeDirection(22f, 40f, 18f))
        assertEquals(1, swipeDirection(90f, 12f, 18f))
        assertEquals(-1, swipeDirection(-55f, 12f, 18f))
    }

    @Test fun shortMissMutesWithoutStartingTheReaction() {
        for (i in 0..14) game.advance(route, i / 10f, 60f, i * 100L)
        assertTrue(game.score.muted)
        assertFalse(game.waiting)
        assertNull(lookBack(game.missedFor))
        game.advance(route, 1.51f, 60f, 1510L)
        assertFalse(game.score.muted)
        assertEquals(0f, game.missedFor, 0f)
    }

    @Test fun sustainedMissProducesOneWaveAndNoRestarts() {
        game.swipe(-1)
        game.move(.2f)
        for (i in 11..28) game.advance(route, i / 10f, 60f, i * 100L)
        assertTrue(game.score.muted)
        assertFalse(game.waiting)
        for (i in 29..41) game.advance(route, i / 10f, 60f, i * 100L)
        assertTrue(game.waiting)
        assertTrue(lookBack(game.missedFor)!!.wave > .5f)
        val elapsed = game.missedFor
        game.suspendScoring()
        game.advance(route, 4.1f, 60f, 18000L)
        assertEquals(elapsed, game.missedFor, 0f)
        for (i in 42..62) game.advance(route, i / 10f, 60f, i * 100L)
        assertTrue(game.waiting)
        assertNull(lookBack(game.missedFor))
        game.advance(route, 6.4f, 60f, 20500L)
        assertFalse(game.waiting)
        assertFalse(game.score.muted)
    }

    @Test fun playCoinsMatchTheThreeSwipeLanes() {
        for (seed in 0..23) {
            val path = DashRoute(seed)
            val lanes = (0..500).map { path.playLane(path.coinTime(it)) }
            assertEquals(setOf(-1f, 0f, 1f), lanes.toSet())
            assertTrue(lanes.zipWithNext().all { (a,b) -> kotlin.math.abs(a - b) <= 1f })
        }
    }

    @Test fun noPhantomHitsOrMissesOnSeeksOrDuringPause() {
        for (time in listOf(0f, 15f, 15f, 9f, 9f)) game.advance(route, time, 60f, 0)
        game.suspendScoring()
        game.advance(route, 9.2f, 60f, 0)
        assertEquals(0, game.score.attempts)
        assertNull(game.last)
    }

    @Test fun animationFramesCannotDoubleCountOrSkipCoinCrossings() {
        game.advance(route, .25f, 60f, 0)
        game.advance(route, .71f, 60f, 460)
        repeat(10) { game.advance(route, .71f, 60f, 460) }
        assertEquals(CoinScore(1, 2, 0), game.score)
        assertEquals(Pickup(2, false, 460), game.last)
    }

    @Test fun finishStretchNeverCountsAsAMiss() {
        for (i in 0..6) game.advance(route, 13.7f + i * .2f, 15f, 0)
        assertEquals(CoinScore(), game.score)
    }
}
