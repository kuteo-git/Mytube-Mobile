package com.mytube.app.data

import com.mytube.app.data.repository.decodeFilmChoice
import com.mytube.app.data.repository.encodeFilmChoice
import com.mytube.app.domain.model.AudioPick
import com.mytube.app.domain.model.FilmChoice
import com.mytube.app.domain.model.FilmQuality
import kotlin.test.Test
import kotlin.test.assertEquals

class FilmChoiceCodecTest {

    @Test
    fun aChoiceReadsBackAsItWasWritten() {
        val choices = listOf(
            FilmChoice.Chosen(FilmQuality.P720, AudioPick.Track(2), subtitles = "vi", narrating = true),
            FilmChoice.Chosen(FilmQuality.Original, AudioPick.FileDefault, subtitles = "", narrating = false),
        )
        for (choice in choices) assertEquals(choice, decodeFilmChoice(encodeFilmChoice(choice)))
    }

    @Test
    fun anythingElseIsUnchosen() {
        for (raw in listOf("", "P720|2|vi", "P480|2|vi|1", "P720|x|vi|1", "P720|2|vi|yes")) {
            assertEquals(FilmChoice.Unchosen, decodeFilmChoice(raw), raw)
        }
    }
}
