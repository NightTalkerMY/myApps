package my.nighttalker.sidea

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class DashRouteTest {
    @Test fun courseHasContinuousTangentsEvenAtLoopBoundaries() {
        val route = DashRoute(17)
        val headings = (-200..1600).map {
            val time = it * .05f
            val a = route.pose(time)
            val b = route.pose(time + .05f)
            assertEquals(1f, a.dx * a.dx + a.dz * a.dz, .0001f)
            assertEquals(.05f * a.dx, b.x - a.x, .00025f)
            assertEquals(.05f * a.dz, b.z - a.z, .0001f)
            assertTrue(abs(a.dx - b.dx) < .008f)
            assertEquals(a.x, route.pose(time + 32f).x, .0001f)
            a.dx
        }
        assertTrue(headings.min() < -.18f && headings.max() > .18f)
    }

    @Test fun lastCoinLeavesRoomForTheRunInAndRewindRestoresIt() {
        val route = DashRoute(12)
        for (duration in listOf(.8f, 15f, 191.15f)) {
            val last = duration - route.runIn(duration)
            assertTrue(route.hasCoin(last, duration))
            assertFalse(route.hasCoin(last + .01f, duration))
            assertFalse(route.hasCoin(duration + 3f, duration))
            assertEquals(0f, route.laneAt(duration, duration), .0001f)
            assertEquals(route.lane(last), route.laneAt(last, duration), .0001f)
            assertTrue(route.hasCoin(0f, duration))
        }
        assertFalse(route.hasCoin(-.2f, 0f))
        assertTrue(route.hasCoin(15f, 0f))
    }

    @Test fun coinPatternsVaryAndMatchTheRunnerAcrossBothSides() {
        for (seed in listOf(-1001, 0, 42, 123456)) {
            val route = DashRoute(seed)
            val times = (-16..64).map { route.coinTime(it) }
            val lanes = times.map(route::lane)
            assertTrue(lanes.all { abs(it) <= 1.001f })
            assertTrue(lanes.min() < -.8f && lanes.max() > .8f)
            assertTrue(times.zipWithNext().all { (a, b) -> b > a })
            assertTrue((0..24).map(route::coinHeight).distinct().size > 5)
            for (time in times) {
                assertEquals(route.lane(time), DashRoute(seed).lane(time), 0f)
                assertEquals(route.lane(time), route.lane(time + .001f), .005f)
            }
        }
    }

}
