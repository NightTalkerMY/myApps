package my.nighttalker.sidea

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryTest {
    private val first = Track("uri:1", "Home", "Aster", "Echo", 15000)
    private val second = Track("uri:2", "Home", "Brook", "Coast", 5000)
    private val library = listOf(first, second)

    @Test fun searchIncludesAlbumAndArtist() {
        assertEquals(listOf(second), library.matching(" COAst ", emptySet(), false))
        assertEquals(listOf(first), library.matching("ASte", emptySet(), false))
    }

    @Test fun favoritesUseIdentityAndRespectSearch() {
        val saved = setOf(second.uri)
        assertEquals(listOf(second), library.matching("home", saved, true))
        assertEquals(emptyList<Track>(), library.matching("Echo", saved, true))
    }

    @Test fun emptySearchPreservesQueueOrder() {
        assertEquals(library, library.matching(" ", emptySet(), false))
    }

    @Test fun durationsIncludeHoursAndHandleUnknownValues() {
        assertEquals("0:00", formatTime(Long.MIN_VALUE))
        assertEquals("1:01", formatTime(61999))
        assertEquals("1:02:03", formatTime(3723000))
    }
}
