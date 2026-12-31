package my.nighttalker.sidea

import java.time.LocalTime
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class DashLightTest {
    @Test fun dayAndNightChangeTheWholeScene() {
        val day = dashLightAt(LocalTime.NOON)
        val night = dashLightAt(LocalTime.MIDNIGHT)
        assertEquals(1f, day.sun, 0f)
        assertEquals(0f, day.moon, 0f)
        assertEquals(0f, day.night, 0f)
        assertEquals(0f, night.sun, 0f)
        assertEquals(1f, night.moon, 0f)
        assertEquals(1f, night.night, 0f)
        assertNotEquals(day.sky, night.sky)
        assertNotEquals(day.buildings, night.buildings)
        assertNotEquals(day.water, night.water)
        assertNotEquals(day.roadNear, night.roadNear)
    }

    @Test fun sunriseAndSunsetHaveDifferentColorsAndSunPositions() {
        val dawn = dashLightAt(LocalTime.of(6, 30))
        val noon = dashLightAt(LocalTime.NOON)
        val sunset = dashLightAt(LocalTime.of(18, 15))
        assertNotEquals(dawn.horizon, sunset.horizon)
        assertTrue(dawn.sunX < noon.sunX && noon.sunX < sunset.sunX)
        assertTrue(dawn.sunY > noon.sunY && sunset.sunY > noon.sunY)
        assertTrue(dawn.night < dashLightAt(LocalTime.of(6, 0)).night)
        assertTrue(sunset.night < dashLightAt(LocalTime.of(19, 0)).night)
    }

    @Test fun minuteUpdatesAreGradualIncludingAcrossMidnight() {
        var previous = dashLightAt(LocalTime.MAX)
        repeat(1440) { minute ->
            val next = dashLightAt(LocalTime.MIDNIGHT.plusMinutes(minute.toLong()))
            assertTrue(abs(next.sunX - previous.sunX) < .002f)
            assertTrue(abs(next.moonX - previous.moonX) < .002f)
            assertTrue(abs(next.night - previous.night) < .02f)
            assertTrue(abs(next.sun - previous.sun) < .02f)
            assertTrue(abs(next.moon - previous.moon) < .02f)
            assertTrue(abs(next.sky.red - previous.sky.red) < .03f)
            previous = next
        }
    }
}
