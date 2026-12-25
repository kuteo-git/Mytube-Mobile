package com.mytube.app.ui.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentSource
import com.mytube.app.domain.model.Channel
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.Video
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * "ko scroll hết offset dưới khi chat vs agent": the newest answer's cards
 * went on under the chips and the field, their titles hidden, while it was
 * written and when the overlay was opened again. The conversation rests on
 * its end, as a chat does, and the X sits beside the field (no microphone,
 * nothing over the top of the conversation).
 */
@OptIn(ExperimentalComposeUiApi::class)
class AgentConversationEndTest {

    private fun video(id: String, title: String) = Video(
        id = id, title = title,
        channel = Channel(id = "", name = "Kênh", handle = "", avatarPath = ""),
        durationSeconds = 600, viewCount = 1000, publishedAt = "", thumbnailPath = "",
    )

    private val cards = listOf(
        AgentCard.OfVideo(video("a", "LAST CARD ONE"), AgentSource.YouTube, StartAt.Resume, number = 0),
        AgentCard.OfVideo(video("b", "LAST CARD TWO"), AgentSource.YouTube, StartAt.Resume, number = 0),
    )

    private val earlier = AgentExchange(
        number = 1, question = "earlier question", answer = "An earlier answer. ".repeat(20),
        cards = listOf(AgentCard.OfVideo(video("e", "EARLIER CARD"), AgentSource.YouTube, StartAt.Resume, number = 0)),
        status = ExchangeStatus.Answered,
    )

    private val answer =
        "Here is a long answer that runs over several lines, the way a story does, so that the cards under it " +
            "are pushed well below the middle of the screen ⟦1⟧ and ⟦2⟧ with some more words after them. " +
            "It goes on for a while longer, about the people in it and what they did next, ".repeat(20)

    private class Scene(state: () -> AgentState, onDismiss: () -> Unit = {}, onInput: (TextFieldValue) -> Unit = {}) {
        val height = 844 * 3
        var t = 0L
        val scene = ImageComposeScene(width = 390 * 3, height = height, density = Density(3f)) {
            MytubeTheme {
                Box(Modifier.fillMaxSize()) {
                    AgentOverlay(
                        state(), visible = true, backdrop = null, mediaBaseUrl = "", focusRequest = 0,
                        hour = 20, opening = "", actions = actionsClosing(onDismiss, onInput),
                    )
                }
            }
        }

        fun frames(n: Int) = repeat(n) { scene.render(t); t += 16_000_000L }

        /**
         * Closed with every snapshot change already sent: one left for
         * Compose's global snapshot manager read the overlay's transition
         * after the scene had dropped its animations, an
         * IndexOutOfBoundsException in `Transition.calculateTotalDurationNanos`
         * reported in whichever coroutine test ran next.
         */
        fun close() {
            Snapshot.sendApplyNotifications()
            scene.close()
        }

        private fun nodes() = scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.descendants() }

        /** Where [text] is drawn; none while it is not placed (a zero rectangle). */
        fun textBounds(text: String): Rect? = nodes().firstOrNull { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true &&
                node.boundsInRoot.height > 0f
        }?.boundsInRoot

        fun fieldTop(): Float = assertNotNull(
            nodes().firstOrNull { it.config.getOrNull(SemanticsProperties.EditableText) != null },
            "the field is drawn",
        ).boundsInRoot.top

        fun labelled(label: String): Rect? = nodes().firstOrNull { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true
        }?.boundsInRoot

        /** Drawn whole, between the top of the screen and the field. */
        fun shownAboveField(text: String): Boolean {
            val b = textBounds(text) ?: return false
            return b.top >= 0f && b.bottom <= fieldTop()
        }

        private fun SemanticsNode.descendants(): List<SemanticsNode> =
            listOf(this) + children.flatMap { it.descendants() }
    }

    @Test
    fun openedAgainTheNewestQuestionIsAtTheTop() {
        coilReady
        // Opened, the kept conversation arrives a moment later from the gateway.
        var state by mutableStateOf(AgentState())
        val s = Scene({ state })
        try {
            s.frames(3)
            state = AgentState(
                exchanges = listOf(
                    earlier,
                    AgentExchange(number = 2, question = "tell me a story", answer = answer, cards = cards, status = ExchangeStatus.Answered),
                ),
            )
            s.frames(30)
            val question = assertNotNull(s.textBounds("tell me a story"), "the newest question is placed")
            assertTrue(question.top >= 0f && question.top < s.height / 4f, "the newest question is at the top (at ${question.top})")
        } finally {
            s.close()
        }
    }

    /**
     * "phần streaming nó append text xong nó scroll xuống hẳn thay vì giữ
     * nguyên offset": as in Claude's app, the question stays where it is and
     * the answer grows down under it, nothing scrolled by its arrival.
     */
    @Test
    fun anAnswerBeingWrittenLeavesItsQuestionWhereItIs() {
        coilReady
        var state by mutableStateOf(
            AgentState(exchanges = listOf(earlier, AgentExchange(number = 2, question = "tell me a story"))),
        )
        val s = Scene({ state })
        try {
            s.frames(5)
            fun newest(change: (AgentExchange) -> AgentExchange) {
                state = state.copy(exchanges = state.exchanges.dropLast(1) + change(state.exchanges.last()))
                s.frames(3)
            }
            newest { it.copy(reply = "Looking…") }
            val asked = assertNotNull(s.textBounds("tell me a story"), "the question is placed").top
            assertTrue(asked < s.height / 4f, "a question sent goes to the top (at $asked)")
            newest { it.copy(cards = cards) }
            for (end in 20..answer.length step 20) {
                newest { it.copy(answer = answer.take(end)) }
                val now = assertNotNull(s.textBounds("tell me a story"), "the question stays placed at ${end} characters").top
                assertEquals(asked, now, 1f, "the question does not move while the answer is written ($end characters)")
            }
            newest { it.copy(answer = answer, status = ExchangeStatus.Answered) }
            s.frames(30)
            assertEquals(asked, assertNotNull(s.textBounds("tell me a story")).top, 1f, "nor once it is written")
        } finally {
            s.close()
        }
    }

    /**
     * A follow-up asked after an answer taller than the screen: the new
     * question is appended below what is shown, never composed before the
     * scroll, and the room under it was sized for the answer above.
     */
    @Test
    fun aFollowUpAfterALongAnswerRestsAtTheTop() {
        coilReady
        var state by mutableStateOf(
            AgentState(
                exchanges = listOf(
                    earlier,
                    AgentExchange(number = 2, question = "tell me a story", answer = answer, cards = cards, status = ExchangeStatus.Answered),
                ),
            ),
        )
        val s = Scene({ state })
        try {
            s.frames(30)
            state = state.copy(exchanges = state.exchanges + AgentExchange(number = 3, question = "and what happened next"))
            s.frames(30)
            val asked = assertNotNull(s.textBounds("and what happened next"), "the follow-up is placed")
            assertTrue(asked.top >= 0f && asked.top < s.height / 4f, "the follow-up rests at the top (at ${asked.top})")
        } finally {
            s.close()
        }
    }

    private val short = AgentExchange(number = 1, question = "short one", answer = "A short answer.", status = ExchangeStatus.Answered)

    @Test
    fun aTapOnTheEmptyFrostUnderTheConversationClosesIt() {
        coilReady
        var closed = 0
        val s = Scene({ AgentState(exchanges = listOf(short)) }, onDismiss = { closed++ })
        try {
            s.frames(5)
            fun tap(at: Offset) {
                s.scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = s.t / 1_000_000)
                s.frames(1)
                s.scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = s.t / 1_000_000)
                s.frames(3)
            }
            val question = assertNotNull(s.textBounds("short one"))
            tap(question.center)
            assertEquals(0, closed, "a tap on the conversation keeps it open")
            val answered = assertNotNull(s.textBounds("A short answer."))
            tap(Offset(540f, (answered.bottom + s.fieldTop()) / 2))
            assertEquals(1, closed, "a tap on the frost under it closes it")
        } finally {
            s.close()
        }
    }

    @Test
    fun aPullDownPastTheStartClosesIt() {
        coilReady
        var closed = 0
        val s = Scene({ AgentState(exchanges = listOf(short)) }, onDismiss = { closed++ })
        try {
            s.frames(5)
            val from = assertNotNull(s.textBounds("A short answer.")).center
            s.scene.sendPointerEvent(PointerEventType.Press, from, timeMillis = s.t / 1_000_000, type = PointerType.Touch)
            s.frames(1)
            for (step in 1..20) {
                s.scene.sendPointerEvent(PointerEventType.Move, from + Offset(0f, step * 30f), timeMillis = s.t / 1_000_000, type = PointerType.Touch)
                s.frames(1)
            }
            s.scene.sendPointerEvent(PointerEventType.Release, from + Offset(0f, 600f), timeMillis = s.t / 1_000_000, type = PointerType.Touch)
            s.frames(5)
            assertEquals(1, closed, "pulled down by 600 px, it closes")
        } finally {
            s.close()
        }
    }

    @Test
    fun somethingTypedIsClearedByTheCrossInsideTheField() {
        coilReady
        var typed by mutableStateOf("gggggggggg")
        val s = Scene(
            { AgentState(exchanges = listOf(short), input = TextFieldValue(typed)) },
            onInput = { typed = it.text },
        )
        try {
            s.frames(5)
            val clear = assertNotNull(s.labelled(EnglishStrings.clear), "typed, the field wears a clear cross")
            val send = assertNotNull(s.labelled(EnglishStrings.agentSend), "and the send button beside it")
            assertTrue(clear.right <= send.left, "the cross is inside the field, left of the send button")
            s.scene.sendPointerEvent(PointerEventType.Press, clear.center, timeMillis = s.t / 1_000_000)
            s.frames(1)
            s.scene.sendPointerEvent(PointerEventType.Release, clear.center, timeMillis = s.t / 1_000_000)
            s.frames(3)
            assertEquals("", typed, "the cross empties the field")
            assertTrue(s.labelled(EnglishStrings.clear) == null, "empty, the field wears no cross")
        } finally {
            s.close()
        }
    }

    @Test
    fun theCloseButtonSitsBesideTheFieldAndTheMicrophoneIsGone() {
        coilReady
        val s = Scene({ AgentState(exchanges = listOf(earlier)) })
        try {
            s.frames(5)
            val close = assertNotNull(s.labelled(EnglishStrings.close), "a close button is drawn")
            assertTrue(close.top >= s.fieldTop() - 1f, "the X is in the field's row, not over the conversation's top")
            assertTrue(s.labelled("Hold to speak") == null, "no microphone beside the field")
        } finally {
            s.close()
        }
    }
}

private fun actionsClosing(onDismiss: () -> Unit, onInput: (TextFieldValue) -> Unit = {}) = AgentActions(
    onInput = onInput, onSend = {}, onAsk = {}, onRetry = {},
    onOpenCard = { _, _ -> }, onPlayAll = {}, onSave = {}, onSeeMore = {}, onOpenVideo = {},
    onDismiss = onDismiss,
)
