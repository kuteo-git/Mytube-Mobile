package com.mytube.app

import kotlin.test.Test
import kotlin.test.fail

/**
 * A television's row of cards runs off the screen's edge.
 *
 * Reported four times on phones and televisions: a page stands in from the
 * screen's edge, the row is laid out inside that margin, and its cards are cut
 * there as if broken off. `TvEdgeRow` takes the margin inside its scroll and
 * reaches the edge by itself, so on a television it is the only sideways row.
 */
class EdgeGuardTest {

    @Test
    fun everySidewaysRowOnTheTelevisionReachesTheEdge() {
        val offenders = mutableListOf<String>()
        uiSources().filter { it.parentFile.name == "tv" && it.name != "TvEdgeRow.kt" }.forEach { file ->
            val lines = file.readText().lines()
            lines.forEachIndexed { index, line ->
                if (isComment(line) || !SIDEWAYS.containsMatchIn(line)) return@forEachIndexed
                if (EXEMPT !in lines.getOrElse(index - 1) { "" }) offenders += "${file.name}:${index + 1}  ${line.trim()}"
            }
        }
        if (offenders.isNotEmpty()) {
            fail(
                "These rows are cut at their page's margin:\n" + offenders.joinToString("\n") { "  $it" } +
                    "\nUse `TvEdgeRow`, or say why not on the line above: `// $EXEMPT <reason>`.",
            )
        }
    }

    private companion object {
        val SIDEWAYS = Regex("""\bLazyRow\(|\.horizontalScroll\(""")
        const val EXEMPT = "edge-guard:"
    }
}
