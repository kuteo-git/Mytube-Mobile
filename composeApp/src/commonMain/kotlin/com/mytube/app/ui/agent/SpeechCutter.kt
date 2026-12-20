package com.mytube.app.ui.agent

/**
 * Cuts an answer into the pieces it is said in while it is still being
 * written, as the household's R1 speaker does (xiaozhi-server's
 * `_get_segment_text`). The first piece ends at the earliest sentence end, so
 * it is heard soonest, and never at a comma: the R1 tried that, and a sentence
 * cut there is said in two breaths. After it, each piece is as many whole
 * sentences as fit in [maxChars]. A sentence longer than that is cut at its
 * last comma inside them, or said whole when it has none: cut at a space it
 * was a title broken by a pause and a new breath (measured 2026-12-20). Only
 * words with no mark for [LONGEST] letters are cut at a space.
 */
class SpeechCutter(private val maxChars: Int = 80) {
    private var taken = 0
    private var first = true

    /** Whether any piece has been cut yet. */
    var cutAny = false
        private set

    /**
     * The pieces of [text], the answer written so far, not handed out before.
     * Once the answer is [finished] the rest is the last piece, sentence end
     * or not.
     */
    fun cut(text: String, finished: Boolean): List<String> {
        val pieces = mutableListOf<String>()
        while (taken < text.length) {
            val rest = text.substring(taken)
            var end = if (first) firstEnd(rest) else lastEnd(rest, maxChars)
            if ((end < 0 || end >= maxChars) && rest.length > maxChars) end = longEnd(rest)
            if (end < 0) {
                if (finished) {
                    taken = text.length
                    keep(pieces, rest)
                }
                break
            }
            taken += end + 1
            first = false
            keep(pieces, rest.substring(0, end + 1))
        }
        return pieces
    }

    private fun keep(pieces: MutableList<String>, raw: String) {
        val piece = raw.trim()
        // "..." leaves ".." behind it, which is nothing to say.
        if (piece.any { it.isLetterOrDigit() }) {
            pieces += piece
            cutAny = true
        }
    }

    private fun firstEnd(text: String): Int = text.indices.firstOrNull { endsSentence(text, it) } ?: -1

    private fun lastEnd(text: String, within: Int): Int =
        (minOf(within, text.length) - 1 downTo 0).firstOrNull { endsSentence(text, it) } ?: -1

    /** Where a sentence longer than [maxChars] ends a piece, or -1 to wait for more of it. */
    private fun longEnd(rest: String): Int {
        val comma = rest.take(maxChars).lastIndexOf(',')
        if (comma > 0) return comma
        val end = firstEnd(rest)
        if (end in 0 until LONGEST) return end
        val far = rest.take(LONGEST).lastIndexOf(',')
        if (far > 0) return far
        return if (rest.length > LONGEST) rest.take(LONGEST).lastIndexOf(' ').takeIf { it > 0 } ?: (LONGEST - 1) else -1
    }

    /**
     * Whether the mark at [at] ends a sentence: one of [SENTENCE_ENDS] with a
     * space, a closing quote or nothing yet after it. So the last dot of "..."
     * ends one and "3.5" does not; a dot after a digit with nothing yet after
     * it waits, for it may be a number still being written.
     */
    private fun endsSentence(text: String, at: Int): Boolean {
        val mark = text[at]
        if (mark !in SENTENCE_ENDS) return false
        val next = text.getOrNull(at + 1)
        if (next == null) return !(mark == '.' && text.getOrNull(at - 1)?.isDigit() == true)
        return next.isWhitespace() || next in CLOSING
    }

    private companion object {
        const val SENTENCE_ENDS = ".?!;…"
        const val CLOSING = "\"”’')»"
        // The longest piece said in one go: about 12 s of speech.
        const val LONGEST = 200
    }
}
