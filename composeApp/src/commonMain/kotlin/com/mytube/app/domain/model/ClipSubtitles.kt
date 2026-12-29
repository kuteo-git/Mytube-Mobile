package com.mytube.app.domain.model

/** Which of a clip's words are written over it. */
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
