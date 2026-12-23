package com.mytube.app.data

import com.mytube.app.data.repository.decodeSeenCards
import com.mytube.app.data.repository.encodeSeenCards
import com.mytube.app.domain.model.SeenCards
import kotlin.test.Test
import kotlin.test.assertEquals

class SeenCardsCodecTest {

    @Test
    fun whatIsWrittenIsReadBack() {
        val cards = SeenCards(mapOf("XPIgB281wgU" to 1_797_983_347_000L, "plex-973" to 1L))
        assertEquals(cards, decodeSeenCards(encodeSeenCards(cards)))
    }

    @Test
    fun nothingStoredIsNothingSeen() {
        assertEquals(SeenCards.None, decodeSeenCards(""))
    }

    @Test
    fun aLineThatCannotBeReadIsSkipped() {
        assertEquals(
            SeenCards(mapOf("ok" to 5L)),
            decodeSeenCards("ok\t5\nbroken\nnot\ta-number\n\t7\nthree\t1\t2"),
        )
    }
}
