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
    val reaction: ClipReaction = ClipReaction.None,
    val saved: Boolean = false,
    val followed: Boolean = false,
) {
    /** Where TikTok itself shows it, which is what is shared. */
    val originalUrl: String get() = "https://www.tiktok.com/@$handle/video/$id"
}

/** How long a clip was watched, for the server to learn from. */
data class ClipWatch(val clipId: String, val seconds: Double, val loops: Int)

data class ClipChannel(val handle: String, val name: String)

data class ClipGenre(val key: String, val chosen: Boolean)
