package com.mytube.app.ui.tv

import com.mytube.app.ui.agent.AgentExchange
import com.mytube.app.ui.agent.ExchangeStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TvAgentRowTest {
    private val answered = AgentExchange(
        number = 1,
        question = "đoạn nào gay cấn",
        answer = "Pha knock-out ở ⟦@754⟧ là đoạn gay cấn nhất.",
        status = ExchangeStatus.Answered,
    )

    @Test
    fun overAVideoTheMomentsTheAnswerNamesComeFirst() {
        val row = tvAgentRow(answered, overVideo = true)
        assertEquals(listOf(754), row.filterIsInstance<TvAgentRowItem.Moment>().map { it.seconds })
    }

    @Test
    fun awayFromAVideoATimeIsNoMoment() {
        assertTrue(tvAgentRow(answered, overVideo = false).isEmpty())
    }

    @Test
    fun nothingIsOfferedWhileTheAnswerIsStillComing() {
        assertTrue(tvAgentRow(answered.copy(status = ExchangeStatus.Asking), overVideo = true).isEmpty())
    }
}
