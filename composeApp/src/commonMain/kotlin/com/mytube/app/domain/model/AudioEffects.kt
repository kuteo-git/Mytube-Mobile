package com.mytube.app.domain.model

import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * How this device shapes the sound of a video: the equaliser and its boost.
 *
 * Laid out like the household's R1 speaker app, which is what they reach for:
 * five bands and a boost, no presets. Per device, as on the web: **an
 * equaliser corrects for the speakers**, and a phone's speaker, its earbuds and
 * a soundbar want different curves. Not a statement about taste for the
 * household, which is why it is not on the server.
 *
 * Drawn where the player can shape sound (`VideoPlayerFactory.shapesSound`):
 * the iPhone, the Android phones and the TV, whose videos all play through
 * VLC. See the changelog, "The iPhone plays every video through VLC" and
 * "Android plays every video through VLC".
 */
data class AudioEffects(
    val equalizer: Equalizer,
) {
    /** Moving a band is wanting the equaliser. */
    fun withBand(index: Int, db: Float): AudioEffects {
        if (index !in EQ_BANDS_HZ.indices) return this
        val gains = equalizer.gainsDb.toMutableList().also { it[index] = clampBand(db) }
        return copy(equalizer = equalizer.copy(on = true, gainsDb = gains))
    }

    /** The boost stands apart from the switch, as on the R1: moving it leaves the equaliser as it is. */
    fun withBoost(db: Float): AudioEffects =
        copy(equalizer = equalizer.copy(boostDb = clampBoost(db)))

    fun withEqualizer(on: Boolean): AudioEffects = copy(equalizer = equalizer.copy(on = on))

    companion object {
        /** A fresh install: off, flat, no boost. */
        val Off = AudioEffects(
            equalizer = Equalizer(on = false, gainsDb = List(EQ_BANDS_HZ.size) { 0f }, boostDb = 0f),
        )
    }
}

data class Equalizer(
    val on: Boolean,
    /** One gain per entry in [EQ_BANDS_HZ], in decibels. */
    val gainsDb: List<Float>,
    /**
     * Everything made louder, in decibels, heard whether the equaliser is on
     * or off, as on the R1 (the household's choice, after first asking for it
     * to go with the switch).
     */
    val boostDb: Float,
) {
    /**
     * The curve at [hz]: the bands joined by straight lines on a logarithmic
     * axis, and held flat beyond the first and the last. For an engine whose
     * own bands sit at other frequencies (VLC's ten).
     */
    fun gainAt(hz: Double): Float {
        val points = EQ_BANDS_HZ.map { log2(it.toDouble()) }
        val at = log2(hz)
        if (at <= points.first()) return gainsDb.first()
        if (at >= points.last()) return gainsDb.last()
        val upper = points.indexOfFirst { it >= at }
        val f = (at - points[upper - 1]) / (points[upper] - points[upper - 1])
        return (gainsDb[upper - 1] + (gainsDb[upper] - gainsDb[upper - 1]) * f).toFloat()
    }
}

/** The R1's five bands, which are Android's own equaliser's. */
val EQ_BANDS_HZ: List<Int> = listOf(60, 230, 910, 3600, 14000)

const val MAX_BAND_DB = 15f

/**
 * Eight decibels, about 1.75 times as loud to the ear (loudness doubles near
 * ten), inside the 1.5 to 2 times asked for. It is VLC's ceiling: its preamp
 * stops at +20 dB and twelve of those only give back what its equaliser takes
 * away. The phone's own speaker can crackle before this on a loud video; the
 * note under the slider says so.
 */
const val MAX_BOOST_DB = 8f

/** Bands move in half decibels, so a readout says "+3.5 dB" rather than "+3.4712". */
fun clampBand(db: Float): Float =
    if (db.isNaN()) 0f else roundToHalf(db.coerceIn(-MAX_BAND_DB, MAX_BAND_DB))

fun clampBoost(db: Float): Float =
    if (db.isNaN()) 0f else roundToHalf(db.coerceIn(0f, MAX_BOOST_DB))

private fun roundToHalf(db: Float): Float = (db * 2).roundToInt() / 2f
