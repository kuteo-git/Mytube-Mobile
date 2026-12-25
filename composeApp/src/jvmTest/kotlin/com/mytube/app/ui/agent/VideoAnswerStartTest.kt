package com.mytube.app.ui.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mytube.app.screenshot.coilReady
import com.mytube.app.ui.onSwing
import com.mytube.app.ui.theme.MytubeTheme
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * "scroll đến hết list là ko đúng, cái muốn đọc là nội dung tóm tắt": over a
 * video, a finished answer longer than the panel rested on its end, the row
 * of moments, and the summary itself had gone up out of sight.
 */
@OptIn(ExperimentalComposeUiApi::class)
class VideoAnswerStartTest {

    private val answer = "Bạn ơi, mình kể hết nha. Video mở đầu với Mỹ ⟦@62⟧, Liên Xô ⟦@378⟧, Anh ⟦@661⟧, Pháp ⟦@937⟧, " +
        "Trung Quốc ⟦@1188⟧, Israel ⟦@1439⟧, Ấn Độ ⟦@1730⟧, Pakistan ⟦@2017⟧ và Triều Tiên ⟦@2309⟧. " +
        "Phần cuối kể về những nước có thể muốn theo đuổi bom. ".repeat(3)

    private fun moments() = MomentActions(onMoment = {}, still = { _, modifier -> Box(modifier) })

    private class Scene(state: () -> AgentState, moments: MomentActions) {
        var t = 0L
        val scene = ImageComposeScene(width = 390 * 3, height = 520 * 3, density = Density(3f)) {
            MytubeTheme {
                Box(Modifier.fillMaxSize()) {
                    Conversation(state(), "", "", previewActions(), moments = moments, topFade = 8.dp, modifier = Modifier.fillMaxSize())
                }
            }
        }

        fun frames(n: Int) = repeat(n) { scene.render(t); t += 16_000_000L }

        fun close() {
            Snapshot.sendApplyNotifications()
            scene.close()
        }

        private fun nodes() = scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.descendants() }

        fun textBounds(text: String): Rect? = nodes().firstOrNull { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true &&
                node.boundsInRoot.height > 0f
        }?.boundsInRoot

        private fun SemanticsNode.descendants(): List<SemanticsNode> =
            listOf(this) + children.flatMap { it.descendants() }
    }

    @Test
    fun aFinishedAnswerLongerThanThePanelRestsOnItsBeginning() = onSwing {
        coilReady
        var state by mutableStateOf(AgentState(exchanges = listOf(AgentExchange(number = 1, question = "Kể hết luôn"))))
        val s = Scene({ state }, moments())
        try {
            s.frames(5)
            for (end in 20..answer.length step 40) {
                state = state.copy(exchanges = listOf(state.exchanges.last().copy(answer = answer.take(end))))
                s.frames(2)
            }
            state = state.copy(exchanges = listOf(state.exchanges.last().copy(answer = answer, status = ExchangeStatus.Answered)))
            s.frames(20)
            val question = assertNotNull(s.textBounds("Kể hết luôn"), "the question over the answer is placed")
            assertTrue(question.top >= 0f, "the answer is read from its beginning, not its row of moments (question at ${question.top})")
        } finally {
            s.close()
        }
    }

    @Test
    fun openedAgainALongAnswerIsShownFromItsBeginning() = onSwing {
        coilReady
        var state by mutableStateOf(AgentState())
        val s = Scene({ state }, moments())
        try {
            s.frames(3)
            state = AgentState(exchanges = listOf(AgentExchange(number = 1, question = "Kể hết luôn", answer = answer, status = ExchangeStatus.Answered)))
            s.frames(20)
            val question = assertNotNull(s.textBounds("Kể hết luôn"), "the question over the answer is placed")
            assertTrue(question.top >= 0f, "opened again, the newest answer is shown from its beginning (question at ${question.top})")
        } finally {
            s.close()
        }
    }
}
