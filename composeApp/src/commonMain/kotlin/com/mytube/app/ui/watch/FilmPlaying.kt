package com.mytube.app.ui.watch

import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.model.FilmAudioTrack
import com.mytube.app.domain.model.FilmQuality
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.FilmSource

/**
 * What the player knows about a film beyond what it knows about any video:
 * the quality it plays at, the audio track it plays in, and for an episode the
 * rest of its show.
 */
sealed interface FilmPlaying {
    data object NotAFilm : FilmPlaying

    data class Film(
        val source: FilmSource.Plex,
        val quality: FilmQuality,
        val audio: AudioPick,
        /** An episode's show, season by season; empty for a movie, and until it arrives. */
        val seasons: List<FilmSeason>,
    ) : FilmPlaying {
        val url: String get() = source.urlFor(quality, audio)

        /** The track playing, for the menu's tick; none when the file chose. */
        val audioTrack: FilmAudioTrack?
            get() = (audio as? AudioPick.Track)?.let { pick -> source.audio.firstOrNull { it.position == pick.position } }

        /** A menu of one is not a choice. */
        val offersAudio: Boolean get() = source.audio.size > 1
    }
}

/**
 * Whether a film reads its own Vietnamese subtitles aloud. It then has no
 * translation to choose a voice for: the words are the subtitler's.
 */
fun readsOwnVietnamese(isFilm: Boolean, subtitleLanguages: List<String>): Boolean =
    isFilm && "vi" in subtitleLanguages
