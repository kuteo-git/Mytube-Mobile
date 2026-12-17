package com.mytube.app.ui

import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.FilmShelf
import com.mytube.app.domain.model.FilmShelfKind
import com.mytube.app.ui.films.PinnedHeading
import com.mytube.app.ui.films.SeenItem
import com.mytube.app.ui.films.headingIndices
import com.mytube.app.ui.films.pinnedHeading
import com.mytube.app.ui.films.shelfPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FilmSectionsTest {

    private fun movies(n: Int) = (1..n).map { FilmCard.Movie("plex-$it", "M$it", 2025, "", 0f, "", 0) }

    /** "grid là 3x2 (6 item) nếu số lượng phim lớn hơn 6 thì item cuối cùng là cái item có button [>]" */
    @Test
    fun aShelfOfMoreThanSixShowsFiveAndSeeAll() {
        val seven = shelfPreview(FilmShelf("m", FilmShelfKind.Movies, movies(7), 7))
        assertEquals(5, seven.cards.size)
        assertTrue(seven.seeAll)
        // The gateway sends twenty of a larger library: its total decides.
        val previewed = shelfPreview(FilmShelf("m", FilmShelfKind.Movies, movies(4), 30))
        assertEquals(4, previewed.cards.size)
        assertTrue(previewed.seeAll)
    }

    @Test
    fun aShelfOfSixOrFewerShowsAllOfItAndNoSeeAll() {
        val six = shelfPreview(FilmShelf("m", FilmShelfKind.Movies, movies(6), 6))
        assertEquals(6, six.cards.size)
        assertFalse(six.seeAll)
    }

    @Test
    fun headingsComeAfterTheLeadAndEachSectionsItems() {
        assertEquals(listOf(1, 5, 7), headingIndices(listOf(3, 1, 4), leading = 1))
        assertEquals(listOf(0, 7), headingIndices(listOf(6, 2), leading = 0))
        assertEquals(emptyList(), headingIndices(emptyList(), leading = 0))
    }

    // Two sections: heading 0, three rows of posters (1..3), heading 4, posters 5..
    private val headings = listOf(0, 4)
    private val line = 100
    private val height = 48

    @Test
    fun nothingIsPinnedWhileTheFirstHeadingIsBelowTheLine() {
        val seen = listOf(SeenItem(0, 120, 48), SeenItem(1, 180, 200))
        assertNull(pinnedHeading(headings, seen, line, height))
    }

    @Test
    fun aHeadingScrolledPastTheLineStaysPinnedOnIt() {
        val seen = listOf(SeenItem(0, 60, 48), SeenItem(1, 120, 200), SeenItem(2, 332, 200))
        assertEquals(PinnedHeading(0, line), pinnedHeading(headings, seen, line, height))
        // Its own heading gone from the screen altogether.
        val later = listOf(SeenItem(2, 40, 200), SeenItem(3, 252, 200))
        assertEquals(PinnedHeading(0, line), pinnedHeading(headings, later, line, height))
    }

    /** "nó sẽ dính lên top khi có 1 section mới thì nó sẽ bị đẩy" */
    @Test
    fun theNextHeadingPushesThePinnedOneUp() {
        val seen = listOf(SeenItem(3, -50, 200), SeenItem(4, 130, 48))
        assertEquals(PinnedHeading(0, 130 - height), pinnedHeading(headings, seen, line, height))
    }

    @Test
    fun theNextHeadingTakesThePinOnceItReachesTheLine() {
        val seen = listOf(SeenItem(3, -200, 200), SeenItem(4, 90, 48), SeenItem(5, 150, 200))
        assertEquals(PinnedHeading(1, line), pinnedHeading(headings, seen, line, height))
    }

    /** The line in the gap before the next heading, or on it: the pin is pushed, never gone for a frame. */
    @Test
    fun theLineBetweenASectionAndTheNextHeadingKeepsThePushedPin() {
        val gap = listOf(SeenItem(3, -150, 200), SeenItem(4, 105, 48))
        assertEquals(PinnedHeading(0, 105 - height), pinnedHeading(headings, gap, line, height))
        val on = listOf(SeenItem(3, -150, 200), SeenItem(4, line, 48))
        assertEquals(PinnedHeading(0, line - height), pinnedHeading(headings, on, line, height))
    }

    @Test
    fun aLeadAboveTheSectionsPinsNothing() {
        val seen = listOf(SeenItem(0, 60, 80), SeenItem(1, 152, 48))
        assertNull(pinnedHeading(listOf(1), seen, line, height))
    }
}
