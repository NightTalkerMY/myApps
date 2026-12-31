package my.nighttalker.sidea

import org.junit.Assert.*
import org.junit.Test

class KittenRendererTest {
    private val model = KittenRenderer(180)

    @Test fun djLetsGoTurnsAndLandsFacingDownTheRoad() {
        val beat = DjBeat(.4f, .7f)
        assertEquals(1f, beat.pose().turn, 0f)
        assertEquals(1f, beat.pose().dj!!.reach, 0f)
        assertNull(beat.pose(.25f).dj)
        assertEquals(.5f, beat.pose(.33f).turn, .001f)
        assertEquals(1f, beat.pose(.33f).jump, 0f)
        assertEquals(KittenPose(), beat.pose(1f, 0f))
    }

    @Test fun deckHidesLegsAndLeavesBothPawsOverTheVinyl() {
        for (i in 0..24) {
            model.render(DjBeat(i * .12f, .8f).pose())
            for (side in 0..1) {
                val start = 90 * side
                assertTrue((115..141).any { y ->
                    (start until start + 90).any { x -> model.pixels[180 * y + x] != 0 }
                })
            }
            assertTrue(model.pixels.takeLast(30 * 180).all { it == 0 })
        }
    }

    @Test fun nearestSurfaceWinsInEitherDrawOrder() {
        val near = Rig().at(0f, 0f, 5f)
        val far = Rig().at(0f, 0f, -5f)
        val orange = Paint3D(0xff9011)
        val purple = Paint3D(0x8648b9)
        model.clear()
        model.solid(near, 10f, 12f, 11f, orange)
        val front = model.pixels.clone()
        model.solid(far, 10f, 12f, 11f, purple)
        assertArrayEquals(front, model.pixels)
        model.clear()
        model.solid(far, 10f, 12f, 11f, purple)
        model.solid(near, 10f, 12f, 11f, orange)
        assertArrayEquals(front, model.pixels)
    }

    @Test fun silhouetteHasDepthThroughTurnsAndFlips() {
        for (i in 0..24) {
            val t = i / 24f
            for (pose in listOf(KittenPose(turn = t, stride = 2f, running = true),
                KittenPose(flip = t, jump = 1f))) {
                model.render(pose)
                assertTrue(model.pixels.count { it != 0 } > 4400)
                assertTrue(model.pixels.take(180).all { it == 0 })
                assertTrue(model.pixels.takeLast(180).all { it == 0 })
            }
        }
    }
}
