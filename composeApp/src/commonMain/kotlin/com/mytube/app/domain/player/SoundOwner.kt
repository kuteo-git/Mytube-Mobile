package com.mytube.app.domain.player

/**
 * Whether the clips tab has the sound, or the video player.
 *
 * One for the process, as the speaker is: a video being opened has its player
 * before the last one's is gone, and a mark on either would miss the other.
 * While the clips have it, no video starts: not from its autoplay, the
 * headphones, a call ending or a speaker handing it back.
 */
object SoundOwner {
    var clipsHaveIt = false
        private set

    fun giveToClips() {
        clipsHaveIt = true
    }

    fun giveToVideo() {
        clipsHaveIt = false
    }
}

/**
 * The clips play only while their tab is what is on the screen: at rest on it,
 * not half way through a swipe, with no page, video or overlay over it.
 */
fun clipsArePlaying(onTab: Boolean, tabsMoving: Boolean, covered: Boolean): Boolean =
    onTab && !tabsMoving && !covered
