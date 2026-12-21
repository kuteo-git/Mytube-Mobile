package com.mytube.app.qa

import com.mytube.app.domain.model.AnswerPart
import com.mytube.app.domain.model.answerMoments
import com.mytube.app.domain.model.answerParts
import com.mytube.app.domain.model.withoutCues
import com.mytube.app.ui.agent.AgentExchange
import com.mytube.app.ui.agent.ExchangeStatus
import com.mytube.app.ui.tv.TvAgentRowItem
import com.mytube.app.ui.tv.tvAgentRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Independent QA of 2026-12-21: edge cases of what an answer shows, hides and points at. */
class AgentAnswerQaTest {
    @Test
    fun everyCueVariantIsHiddenAndTheSentenceStaysWhole() {
        assertEquals("Hay quá.", withoutCues("[cười] Hay quá."))
        assertEquals("Hay quá.", withoutCues("[thở dài] Hay quá."))
        assertEquals("Hay quá.", withoutCues("[hắng giọng]   Hay quá."))
        assertEquals("Hay quá.", withoutCues("[Cười nhẹ] Hay quá."), "a model's variant is the same sound")
        assertEquals("Hay quá.", withoutCues("[ cười ] Hay quá."), "spaces inside the bracket")
        assertEquals("Hay quá.", withoutCues("[hắng  giọng một cái] Hay quá."))
    }

    @Test
    fun aTitlesOwnBracketsStayEvenWhenTheyLookLikeWords() {
        assertEquals("Mở [Official MV] nhé", withoutCues("Mở [Official MV] nhé"))
        assertEquals("Phim [Vietsub] tập 3", withoutCues("Phim [Vietsub] tập 3"))
        assertEquals("Bài [HD] hay", withoutCues("Bài [HD] hay"))
        // A number in brackets is not a cue either.
        assertEquals("Tập [12] rồi", withoutCues("Tập [12] rồi"))
    }

    @Test
    fun aCueAtTheStartOfAThinkingLineTakesTheSpacesAfterIt() {
        assertEquals("Mình tìm…", withoutCues("[cười]    Mình tìm…"))
    }

    @Test
    fun aCueBeforePunctuationTakesTheSpaceBeforeIt() {
        assertEquals("Ok.", withoutCues("Ok [cười]."))
        assertEquals("Ok, rồi", withoutCues("Ok [thở dài], rồi"))
    }

    @Test
    fun aCueStillArrivingAtTheEndIsHeldBackNeverShownAsAStrayBracket() {
        assertEquals("Xin chào", withoutCues("Xin chào [cư"))
        assertEquals("Xin chào", withoutCues("Xin chào [thở d"))
        assertEquals("Xin chào", withoutCues("Xin chào ["))
        // Once the bracket closes with the rest of the cue it is a cue, not words.
        assertEquals("Xin chào", withoutCues("Xin chào [cười]"))
    }

    @Test
    fun anAnswersLastCueIsHiddenWhenItArrivesInPieces() {
        val whole = "Hay lắm [cười] vậy đó"
        for (cut in whole.indices) {
            val shown = withoutCues(whole.substring(0, cut))
            assertTrue("[" !in shown, "a half cue was shown at $cut: '$shown'")
        }
    }

    @Test
    fun aMarkerStillArrivingIsHeldBack() {
        assertEquals(listOf(AnswerPart.Words("Xem ")), answerParts("Xem ⟦@7", cards = 0))
        assertEquals(listOf(AnswerPart.Words("Xem ")), answerParts("Xem ⟦", cards = 0))
        assertEquals(listOf(AnswerPart.Words("Xem "), AnswerPart.Moment(75)), answerParts("Xem ⟦@75⟧", cards = 0))
    }

    @Test
    fun aCiteOfACardTheAnswerLacksIsLeftOut() {
        assertEquals(listOf(AnswerPart.Words("A "), AnswerPart.Cite(2)), answerParts("A ⟦2⟧", cards = 2))
        assertEquals(listOf(AnswerPart.Words("A ")), answerParts("A ⟦3⟧", cards = 2))
        assertEquals(listOf(AnswerPart.Words("A ")), answerParts("A ⟦0⟧", cards = 2))
    }

    @Test
    fun aMomentIsKeptWithNoCards() {
        assertEquals(listOf(AnswerPart.Moment(0)), answerParts("⟦@0⟧", cards = 0))
    }

    @Test
    fun anAbsurdlyLargeMomentDoesNotCrash() {
        // 99999999999 overflows Int: it must not throw.
        val parts = answerParts("Xem ⟦@99999999999⟧ nhé", cards = 0)
        assertTrue(parts.none { it is AnswerPart.Moment && it.seconds < 0 }, "an overflowed moment seeks to a negative time: $parts")
    }

    @Test
    fun theSameMomentSaidTwiceIsOneRow() {
        val rows = answerMoments("Pha knock-out ở ⟦@754⟧ rất hay, và lúc ⟦@754⟧ nữa, còn ⟦@80⟧ mở màn.", cards = 0)
        assertEquals(listOf(754, 80), rows.map { it.first })
    }

    @Test
    fun aMomentsLabelNeverHoldsTheColonOfATimeOrACue() {
        val rows = answerMoments("[cười] Đoạn gay cấn nhất là lúc 12:30 ⟦@750⟧, hay.", cards = 0)
        assertEquals(1, rows.size)
        val label = rows.single().second
        assertTrue("cười" !in label, "cue leaked into label: '$label'")
        assertTrue("⟦" !in label)
    }

    @Test
    fun noAnswerNoMoments() {
        assertEquals(emptyList(), answerMoments("", cards = 3))
        assertEquals(emptyList(), answerMoments("Không có gì.", cards = 3))
    }

    // ---- tvAgentRow ----

    private fun exchange(answer: String, status: ExchangeStatus = ExchangeStatus.Answered) =
        AgentExchange(number = 1, question = "q", answer = answer, status = status)

    @Test
    fun tvRowListsMomentsInTheOrderTheAnswerSaysThem() {
        val row = tvAgentRow(exchange("Đầu ⟦@10⟧ rồi giữa ⟦@300⟧ rồi cuối ⟦@900⟧."), overVideo = true)
        assertEquals(listOf(10, 300, 900), row.filterIsInstance<TvAgentRowItem.Moment>().map { it.seconds })
    }

    @Test
    fun tvRowFailedOrAskingExchangeOffersNothing() {
        assertTrue(tvAgentRow(exchange("⟦@10⟧", ExchangeStatus.Failed), overVideo = true).isEmpty())
        assertTrue(tvAgentRow(exchange("⟦@10⟧", ExchangeStatus.Asking), overVideo = true).isEmpty())
    }

    @Test
    fun tvRowAnAnswerWithNoTimesAndNoCardsIsEmptyOverAVideoToo() {
        assertTrue(tvAgentRow(exchange("Không có đoạn nào."), overVideo = true).isEmpty())
    }
}
