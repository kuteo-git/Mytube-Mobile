package com.mytube.app.domain.model

enum class ClipReaction { None, Like, Dislike }

/**
 * A short TikTok video the server has on disk.
 *
 * Apart from [Video] on purpose: a clip is in no feed, history, playlist or
 * recommendation, and nothing that takes a video takes one of these.
 */
data class Clip(
    val id: String,
    /** The channel's @name, without the @. */
    val handle: String,
    val channelName: String,
    val text: String,
    /** Width over height. */
    val aspect: Float,
    val durationSeconds: Double,
    val likes: Long,
    /** Its views on TikTok, 0 when not said. */
    val viewCount: Long = 0,
    val publishedAt: String = "",
    val reaction: ClipReaction = ClipReaction.None,
    val saved: Boolean = false,
    val followed: Boolean = false,
    val captions: ClipCaptions = ClipCaptions.None,
) {
    val hasPublishedDate: Boolean get() = publishedAt.isNotEmpty()

    /** Where TikTok itself shows it, which is what is shared. */
    val originalUrl: String get() = "https://www.tiktok.com/@$handle/video/$id"
}

/** What is said in a clip, as TikTok's own captions of it. */
sealed interface ClipCaptions {
    /** Nobody speaks in it, or TikTok wrote nothing down. */
    data object None : ClipCaptions

    data class Spoken(
        /** The language it is spoken in, as `en`. */
        val language: String,
        /** What its translation and narration are asked for by, as a video's are. */
        val videoId: String,
        val path: String,
        /** Where its Vietnamese captions are once it is translated; empty for a clip in Vietnamese. */
        val vietnamesePath: String,
    ) : ClipCaptions {
        val isTranslated: Boolean get() = vietnamesePath.isNotEmpty()
    }
}

/** How long a clip was watched, for the server to learn from. */
data class ClipWatch(
    val clipId: String,
    val seconds: Double,
    val loops: Int,
    /** Chosen by its cover, so it says nothing of how the server chooses. */
    val picked: Boolean,
)

data class ClipChannel(val handle: String, val name: String)

/** A genre or a country clips may be chosen from, by the server's key, and whether it is. */
data class ClipChoice(val key: String, val chosen: Boolean)
