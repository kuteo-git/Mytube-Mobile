package com.mytube.app.domain.model

/**
 * Where a video opens.
 *
 * Was a `startAtBeginning` flag; a third answer arrived with the agent's
 * transcript search, which opens a video at the second a passage is said.
 */
sealed interface StartAt {
    /** Where the household left it, as the server says. Choosing a video. */
    data object Resume : StartAt

    /** At zero. Advancing to the next video. */
    data object Beginning : StartAt

    /** At [seconds]. A passage the agent found in the video's captions. */
    data class At(val seconds: Int) : StartAt
}
