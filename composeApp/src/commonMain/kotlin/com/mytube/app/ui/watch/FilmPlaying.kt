package com.mytube.app.ui.watch

import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.model.FilmAudioTrack
import com.mytube.app.domain.model.FilmChoice
import com.mytube.app.domain.model.FilmDetail
import com.mytube.app.domain.model.FilmQuality
import com.mytube.app.domain.model.FilmSeason
import com.mytube.app.domain.model.FilmSource
import com.mytube.app.domain.model.playableQuality

/**
 * What the player knows about a film beyond what it knows about any video:
 * the quality it plays at, the audio track it plays in, and its page: a
 * movie's own, or an episode's show's.
 */
sealed interface FilmPlaying {
    data object NotAFilm : FilmPlaying

    data class Film(
        val source: FilmSource.Plex,
        val quality: FilmQuality,
        val audio: AudioPick,
        val page: FilmPage,
    ) : FilmPlaying {
        val url: String get() = source.urlFor(quality, audio)

        /**
         * The track the player is asked to open: the file's own by its place
         * in the file, but a conversion carries only the track it was made
         * with, and asking it for a later place is silence.
         */
        val playerAudio: AudioPick get() = if (quality == FilmQuality.Original) audio else AudioPick.FileDefault

        /** The track playing, for the menu's tick; none when the file chose. */
        val audioTrack: FilmAudioTrack? get() = source.trackAt(audio)

        /** A menu of one is not a choice. */
        val offersAudio: Boolean get() = source.audio.size > 1

        /** An episode's show, season by season; empty for a movie, and until it arrives. */
        val seasons: List<FilmSeason> get() = (page as? FilmPage.Known)?.detail?.seasons.orEmpty()

        /**
         * The qualities offered: not the file itself when the player can
         * decode none of its tracks, which would be a chip that does nothing.
         */
        val qualities: List<FilmQuality>
            get() = FilmQuality.entries.filter { it != FilmQuality.Original || source.fileAudio != null }
    }
}

/** A film's page under the picture: still on its way, or here. A failure stays out of sight. */
sealed interface FilmPage {
    data object Unknown : FilmPage
    data class Known(val detail: FilmDetail) : FilmPage
}

/**
 * The track a film's own file plays in when somebody asks for the file: the
 * one it opens with when the player decodes it, else the first it does, else
 * none.
 */
val FilmSource.Plex.fileAudio: AudioPick?
    get() = when {
        trackAt(opening)?.playsFromFile != false -> opening
        else -> audio.firstOrNull { it.playsFromFile }?.let { AudioPick.Track(it.position) }
    }

/**
 * How a film opens: as it was last left on this device, or in the server's
 * opening track at the sitting's quality. A remembered track the file no
 * longer has is forgotten, and the quality is always one that can play the
 * track ([playableQuality]).
 */
fun filmOpening(source: FilmSource.Plex, sittingQuality: FilmQuality, choice: FilmChoice): FilmPlaying.Film {
    val chosen = choice as? FilmChoice.Chosen
    val audio = chosen?.audio
        ?.takeIf { pick -> pick !is AudioPick.Track || source.trackAt(pick) != null }
        ?: source.opening
    val quality = playableQuality(chosen?.quality ?: sittingQuality, source.trackAt(audio))
    return FilmPlaying.Film(source, quality, audio, FilmPage.Unknown)
}

/**
 * Whether a film reads its own Vietnamese subtitles aloud. It then has no
 * translation to choose a voice for: the words are the subtitler's.
 */
fun readsOwnVietnamese(isFilm: Boolean, subtitleLanguages: List<String>): Boolean =
    isFilm && "vi" in subtitleLanguages

