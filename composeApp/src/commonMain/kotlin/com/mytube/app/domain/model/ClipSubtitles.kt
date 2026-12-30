package com.mytube.app.domain.model

/** Which words are written over a clip or a video: a row each of the captions menu. */
enum class ClipSubtitles { Off, Original, Vietnamese }

/**
 * What the subtitle language chosen on this device, which a video and a clip
 * share, means for a clip with [captions]. A clip has two tracks at most: its
 * own words, and those in Vietnamese.
 */
fun clipSubtitles(stored: String, captions: ClipCaptions.Spoken): ClipSubtitles = when {
    stored.isEmpty() -> ClipSubtitles.Off
    stored.isVietnamese() && captions.isTranslated -> ClipSubtitles.Vietnamese
    else -> ClipSubtitles.Original
}

/**
 * The language to keep for [chosen]. One that means it already stays as it is:
 * a video's own Vietnamese track is not the machine's.
 */
fun storedSubtitles(chosen: ClipSubtitles, stored: String, captions: ClipCaptions.Spoken): String = when {
    clipSubtitles(stored, captions) == chosen -> stored
    chosen == ClipSubtitles.Off -> ""
    chosen == ClipSubtitles.Vietnamese -> MACHINE_SUBTITLES
    captions.isTranslated -> "en"
    else -> "vi"
}

/**
 * Whether a video with captions in [languages] is read in the machine's
 * translation: it has captions, and none of its own in Vietnamese.
 */
fun isTranslated(languages: List<String>): Boolean = languages.isNotEmpty() && ownVietnamese(languages) == null

/** What the captions menu offers for a video with captions in [languages], translated already or not. */
fun offeredSubtitles(languages: List<String>): List<ClipSubtitles> =
    if (languages.any { !it.isVietnamese() }) ClipSubtitles.entries else listOf(ClipSubtitles.Off, ClipSubtitles.Original)

/** Which of [offeredSubtitles] [stored], the language showing, is. */
fun shownSubtitles(stored: String, languages: List<String>): ClipSubtitles = when {
    stored.isEmpty() -> ClipSubtitles.Off
    stored.isVietnamese() && ClipSubtitles.Vietnamese in offeredSubtitles(languages) -> ClipSubtitles.Vietnamese
    else -> ClipSubtitles.Original
}

/** The language [chosen] shows on a video; [stored] when that is what is showing. */
fun subtitleLanguage(chosen: ClipSubtitles, stored: String, languages: List<String>): String = when (chosen) {
    shownSubtitles(stored, languages) -> stored
    ClipSubtitles.Off -> ""
    ClipSubtitles.Vietnamese -> ownVietnamese(languages) ?: MACHINE_SUBTITLES
    // Of a film's many, the one its translation is made from.
    ClipSubtitles.Original -> "en".takeIf { it in languages }
        ?: languages.firstOrNull { !it.isVietnamese() }
        ?: languages.firstOrNull().orEmpty()
}

private fun ownVietnamese(languages: List<String>) = languages.firstOrNull { it.isVietnamese() && it != MACHINE_SUBTITLES }
