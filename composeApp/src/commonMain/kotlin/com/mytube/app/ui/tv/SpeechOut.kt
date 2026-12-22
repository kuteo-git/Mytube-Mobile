package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable

/**
 * Where the spoken answer is heard: samples queued one behind the other, so
 * a piece is heard as it is made and the next follows it with no break. Not
 * a [com.mytube.app.ui.settings.ClipPlayer], which plays one whole file.
 */
interface SpeechOut {
    /** Queues [samples] (16-bit mono at [rate]) behind what was written; returns once they are buffered. */
    suspend fun write(samples: ShortArray, rate: Int)

    /** Returns once everything written has been heard. */
    suspend fun drained()

    /** Silent at once, whatever was queued dropped. */
    fun stop()
}

/** Null where nothing answers aloud: only the television does. Released when it leaves the composition. */
@Composable
expect fun rememberSpeechOut(): SpeechOut?
