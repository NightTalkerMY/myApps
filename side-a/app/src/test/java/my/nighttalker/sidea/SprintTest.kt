package my.nighttalker.sidea

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class SprintTest {
    private val route = DashRoute(42)
    private val start = Scene(300f, route, 600f)

    private fun assertSameScene(a: Scene, b: Scene) {
        assertEquals(a.clock, b.clock, .001f)
        assertEquals(a.duration, b.duration, .001f)
        val delta = b.seconds - a.seconds
        assertEquals(0f, delta - 4 * kotlin.math.round(delta / 4), .001f)
        for (i in 0..10) {
            val offset = i * .32f
            assertEquals(a.lane(a.seconds + offset), b.lane(b.seconds + offset), .001f)
            assertEquals(a.mix { it.route.pose(a.seconds + it.offset + offset).x },
                b.mix { it.route.pose(b.seconds + it.offset + offset).x }, .001f)
            assertEquals(a.coinHeight(route.coinGroupStart(a.seconds) + i),
                b.coinHeight(route.coinGroupStart(b.seconds) + i), .001f)
        }
    }

    @Test fun longSeeksStartAtTheRenderedSceneAndEndOnThePlaybackClock() {
        for (delta in listOf(-240.123f, -10f, -3f, 3f, 10f, 240.123f)) {
            val jump = Jump(delta.compareTo(0f), start.seconds + delta)
            val motion = Sprint(start, jump, 0, 0f, 0f)
            val first = motion.sample(0f, 0f, route, 600f)
            assertSameScene(start, first)
            val travel = (jump.target - first.seconds) * jump.direction
            assertTrue(travel in 1f..5f)
            val last = motion.sample(1f, jump.target + .4f, route, 600f)
            assertSameScene(Scene(jump.target + .4f, route, 600f), last)
        }
    }

    @Test fun alternatingTapsAndSongChangesKeepTheVisibleScene() {
        var scene = start
        for (index in 0..5) {
            val next = DashRoute(index)
            val jump = Jump(if (index % 2 == 0) 1 else -1, if (index == 0) 310f else 0f)
            val motion = Sprint(scene, jump, 0L, .8f, .7f)
            assertSameScene(scene, motion.sample(0f, jump.target, next, 15f))
            scene = motion.sample(.41f, jump.target + .41f, next, 15f)
        }
    }

    @Test fun movementIsIndependentOfScreenRefreshRate() {
        val motion = Sprint(start, Jump(-1, 290f), 0L, 1f, 0f)
        for (hz in listOf(60, 90, 120)) {
            var last = motion.sample(0f, 290f, route, 600f)
            for (i in 1..hz * 2) {
                val seconds = i.toFloat() / hz
                val t = motion.fraction(i * 1_000_000_000L / hz)
                val scene = motion.sample(t, 290f + seconds, route, 600f)
                assertTrue(abs(scene.seconds - last.seconds) < 4f / hz)
                last = scene
            }
            assertEquals(292f, last.seconds, 0f)
        }
    }

    @Test fun audioClockCorrectionDoesNotJoltTheStartOfASeek() {
        for (playing in listOf(false, true)) {
            val sprint = Sprint(start, Jump(1, 310f), 0L, 0f, 0f, playing)
            assertEquals(sprint.sample(.32f, 310f, route, 600f).seconds,
                sprint.sample(.32f, 310.32f, route, 600f).seconds, 0f)
            assertEquals(310f, sprint.sample(1f, 310f, route, 600f).seconds, 0f)
        }
    }

    @Test fun sustainedTappingKeepsTheBlendBounded() {
        var scene = start
        repeat(150) {
            val jump = Jump(1, 310f + it * 10f)
            scene = Sprint(scene, jump, 0L, 1f, .8f).sample(.2f, jump.target, route, 3000f)
            assertTrue(scene.layers.size <= 9)
            assertEquals(1f, scene.mix { 1f }, .0001f)
        }
    }
}
