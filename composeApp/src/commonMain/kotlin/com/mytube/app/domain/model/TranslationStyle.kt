package com.mytube.app.domain.model

/**
 * The voice one video's translation is read in, chosen from the player for
 * that video alone, and for everyone in the house who opens it.
 *
 * [Draft] is what the server's background sweep wrote with its local model
 * before anybody asked; the others are the configured model asked for a
 * register. Each keeps its own lines on the server, so a voice chosen before is
 * read straight back, and one left half done carries on from where it stopped,
 * with the draft read under whatever it lacks.
 */
enum class TranslationStyle(val wire: String) {
    Draft("draft"),
    Standard("chuan"),
    Playful("lay"),
    Crude("bua"),
    ;

    companion object {
        /** Anything this build does not know is the draft, which every video has. */
        fun fromWire(value: String): TranslationStyle =
            entries.firstOrNull { it.wire == value } ?: Draft
    }
}

/** How much of the video one style has translated. */
data class StyleProgress(
    val style: TranslationStyle,
    val translated: Int,
    val total: Int,
) {
    /**
     * Whole percent, for a voice left half done: neither begun nor finished.
     * Zero otherwise, which the menu draws as no figure at all.
     */
    val partialPercent: Int
        get() = if (total <= 0 || translated <= 0 || translated >= total) 0
        else (translated * 100 / total).coerceAtMost(99)

    val isComplete: Boolean get() = total > 0 && translated >= total
}

/**
 * The style a video is read in, and how far each style has got.
 *
 * [translates] is false for a video already in Vietnamese, or with no
 * captions: nothing is translated and no menu is drawn.
 */
data class VideoTranslation(
    val style: TranslationStyle,
    val translates: Boolean,
    val styles: List<StyleProgress>,
) {
    fun progressOf(style: TranslationStyle): StyleProgress =
        styles.firstOrNull { it.style == style } ?: StyleProgress(style, 0, 0)

    /**
     * Whether choosing [style] asks the server for anything: not when it is
     * already the voice in use and has every line.
     */
    fun choosingAsks(style: TranslationStyle): Boolean =
        style != this.style || !progressOf(style).isComplete

    companion object {
        /** Before the server has answered: the draft, nothing known. */
        val Unknown = VideoTranslation(TranslationStyle.Draft, translates = false, styles = emptyList())
    }
}
