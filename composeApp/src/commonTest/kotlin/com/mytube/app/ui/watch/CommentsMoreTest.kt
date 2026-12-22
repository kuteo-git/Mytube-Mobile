package com.mytube.app.ui.watch

import kotlin.test.Test
import kotlin.test.assertEquals

class CommentsMoreTest {
    @Test
    fun `a refusal is offered again even with no page to ask for`() {
        assertEquals(CommentsMore.Refused, commentsMore(hasMore = false, refused = true))
    }

    @Test
    fun `more to read is read at the end`() {
        assertEquals(CommentsMore.Next, commentsMore(hasMore = true, refused = false))
    }

    @Test
    fun `nothing follows the last page`() {
        assertEquals(CommentsMore.None, commentsMore(hasMore = false, refused = false))
    }
}
