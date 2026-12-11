package com.mytube.app.player

import com.mytube.app.domain.player.NarrationHost
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.setVolume
import platform.AVFoundation.seekToTime
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSURL

/**
 * AVFoundation behind [NarrationHost].
 *
 * Seven calls and no decisions: when a line is due, how far the video ducks and
 * what a pause means are all in the common `Narrator`, so this and its Android
 * counterpart cannot behave differently.
 *
 * **It must not touch `AVAudioSession`.** The session is process-wide and
 * `AvVideoPlayer` has already claimed `Playback`; a second player in the same
 * process shares it, which is exactly what lets both be heard at once. Claiming
 * it again here would interrupt the video to say a line over it.
 */
@OptIn(ExperimentalForeignApi::class)
class IosNarrationHost(private val video: VideoSound) : NarrationHost {

    /**
     * Two speakers, used in turn.
     *
     * `replaceCurrentItemWithPlayerItem` is what stops the line already running,
     * so one player cannot buffer the next while playing this one. The clip after
     * this is prepared on the idle player, and starting it is a swap rather than
     * a fetch — which is what keeps a line's tail, the server having stretched
     * its audio to fill the gap before the next line with nothing to spare.
     */
    private val speakers = listOf(AVPlayer(), AVPlayer())

    /** Which of the two is the one that may be heard. */
    private var current = 0

    /** What each player holds, so an address already loaded is not loaded again. */
    private val loaded = arrayOf("", "")

    private val idle get() = 1 - current

    /**
     * Attach an item, which is what makes AVFoundation start filling its buffer.
     *
     * An `AVPlayerItem` on its own loads nothing; only a player asks for the
     * bytes. False when the address will not parse — a clip that cannot be
     * spoken costs that line, not the video.
     */
    private fun load(slot: Int, url: String): Boolean {
        if (loaded[slot] == url) return true
        val nsUrl = NSURL.URLWithString(url) ?: return false
        speakers[slot].replaceCurrentItemWithPlayerItem(AVPlayerItem(nsUrl))
        loaded[slot] = url
        return true
    }

    override val videoIsPlaying: Boolean
        get() = video.isPlaying

    override val videoPositionSeconds: Double
        get() = video.positionSeconds

    override fun videoVolume(): Float = video.volume

    override fun setVideoVolume(level: Float) {
        video.volume = level
    }

    override fun prepare(url: String) {
        // Silent while it buffers: the item is attached to a real player, and a
        // swap arriving mid-tick must not be audible before `speak` has set the
        // viewer's level.
        speakers[idle].setVolume(0f)
        load(idle, url)
    }

    override fun speak(url: String, volume: Float) {
        // The prepared player if it is the one holding this line, otherwise the
        // current one — a seek reaches a clip nothing was buffering.
        if (loaded[idle] == url) {
            speakers[current].pause()
            current = idle
        }
        if (!load(current, url)) return
        speakers[current].seekToTime(CMTimeMake(0, 1))
        speakers[current].setVolume(volume)
        speakers[current].play()
    }

    override fun setSpeechVolume(level: Float) = speakers[current].setVolume(level)

    override fun silence() {
        speakers.forEachIndexed { slot, player ->
            player.pause()
            // Replacing with nothing, not just pausing: a paused player holds the
            // clip and its decoder for as long as the video runs.
            player.replaceCurrentItemWithPlayerItem(null)
            loaded[slot] = ""
        }
    }
}

/**
 * The video's sound as the narrator needs it: whether it plays, where, and how
 * loud — from whichever engine is playing it.
 *
 * Not the `AVPlayer` itself any more: while the sound is shaped the video plays
 * through VLC (`VlcEngine`), and a narrator that read AVPlayer's clock then
 * would wait on a paused player and duck one nobody hears.
 */
interface VideoSound {
    val isPlaying: Boolean
    val positionSeconds: Double
    var volume: Float
}

