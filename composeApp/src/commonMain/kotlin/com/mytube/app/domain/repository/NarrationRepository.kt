package com.mytube.app.domain.repository

import com.mytube.app.domain.model.Narration
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.domain.model.VideoTranslation

/**
 * Narration for one video, as the server prepares it.
 *
 * Its own port rather than more methods on `VideoRepository`. That one answers
 * questions about the catalogue; this one drives a job — it starts work, and it
 * is polled while the work runs. Two different kinds of thing, and a screen that
 * needs only the first should not be handed the second.
 *
 * Every pass is read in one TTS voice, `ttsVoice`: this device's, or empty for
 * the household's default. Two voices of one video are two passes, so a stop
 * or a poll names the voice of the pass it means.
 */
interface NarrationRepository {

    /** Begin, or continue, a pass. Returns as soon as the server has accepted. */
    /**
     * Begin a pass, from where the viewer is.
     *
     * [fromSeconds] is not a filter and nothing is skipped: the server speaks
     * from that moment to the end and then goes back for the beginning. A pass
     * takes minutes, and somebody who has seeked to 1:20 is waiting for 1:20 —
     * starting at zero spends all of it on lines already gone past.
     *
     * No default. A caller that does not pass one is a caller that has silently
     * asked for the beginning, and that is exactly the fault this replaces —
     * the same reason `startAtBeginning` lost its own default.
     */
    suspend fun start(videoId: String, fromSeconds: Double, ttsVoice: String)

    /**
     * Read this video in [style] from now on, for everyone who opens it, and
     * begin a pass in it from where the viewer is.
     *
     * The background sweep's draft is a local model's work, and a pass only
     * asks for lines it lacks, so without this a line the local model got
     * wrong stays wrong. A voice chosen before is read back, and one left half
     * done carries on, the draft under whatever it lacks.
     */
    suspend fun startIn(videoId: String, fromSeconds: Double, style: TranslationStyle, ttsVoice: String)

    /** Read this video in [style] from now on, for everyone who opens it, and translate nothing yet. */
    suspend fun chooseStyle(videoId: String, style: TranslationStyle): VideoTranslation

    /** The style this video is read in, and how far each style has got. */
    suspend fun translation(videoId: String): VideoTranslation

    /** What is ready so far. */
    /**
     * Stop spending on this video now.
     *
     * Not "undo it": everything already translated and spoken is on disk, and
     * the next pass picks it up. What ends is the work still to come.
     *
     * Called when a viewer closes the video, and deliberately **not** when they
     * switch narration off or shrink it to the miniplayer. Switching off is a
     * statement about this playing; the pass is writing lines the next viewing
     * would otherwise pay for again. The miniplayer is still watching. Closing
     * is the one act that means "I am done with this video", and it is the same
     * line the player already draws between `stop` and `release`.
     */
    suspend fun stop(videoId: String, ttsVoice: String)

    suspend fun state(videoId: String, ttsVoice: String): Narration
}
