package my.nighttalker.sidea

import org.junit.Assert.*
import org.junit.Test

class CatMotionTest {
    @Test fun kittenFallsThenSquashesAndReboundsBeforeRunning() {
        assertEquals(1f, landingAt(420)!!.height, 0f)
        assertEquals(.75f, landingAt(685)!!.height, .001f)
        assertEquals(0f, landingAt(950)!!.height, 0f)
        assertTrue(landingAt(1000)!!.squash > .95f)
        assertTrue(landingAt(1150)!!.height > 0f)
        assertNull(landingAt(1280))
    }

    @Test fun reactionHasBoundedProgress() {
        val r = Reaction(Trick.FLIP, 20_000L)
        assertEquals(0f, r.progress(19_999L), 0f)
        assertEquals(.5f, r.progress(20_475L), 0f)
        assertEquals(1f, r.progress(21_000L), 0f)
    }
}
