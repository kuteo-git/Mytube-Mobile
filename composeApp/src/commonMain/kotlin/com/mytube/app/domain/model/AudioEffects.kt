package com.mytube.app.domain.model

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * How this device shapes the sound of a video: the equaliser and the room.
 *
 * Copied from the web app's `eq-presets.ts` and `reverb-presets.ts` — the same
 * ten bands, the same limits and the same presets — so a curve means the same
 * thing in both clients. The web keeps it in `localStorage`, per device, and so
 * does this: **an equaliser corrects for the speakers**, and a phone's speaker,
 * its earbuds and the television's soundbar want different curves. It is not a
 * statement about taste for the household, which is why it is not on the server.
 *
 * Only the iPhone draws it (see `VideoPlayerFactory.shapesSound`): AVPlayer has
 * no way to shape HLS audio, so on iOS the video is handed to VLC while either
 * half is on. See the changelog, "The equaliser plays through VLC on iOS".
 */
data class AudioEffects(
    val equalizer: Equalizer,
    val reverb: Reverb,
) {
    /** Whether anything shapes the sound at all — the one question the player asks. */
    val isActive: Boolean get() = equalizer.on || reverb.on

    /** A preset picked is a preset heard: choosing one switches the equaliser on. */
    fun withPreset(preset: EqPreset): AudioEffects =
        copy(equalizer = Equalizer(on = true, gainsDb = preset.gainsDb, preampDb = preset.preampDb))

    /** Moving a band is wanting the equaliser, the same as the web's faders. */
    fun withBand(index: Int, db: Float): AudioEffects {
        if (index !in EQ_BANDS_HZ.indices) return this
        val gains = equalizer.gainsDb.toMutableList().also { it[index] = clampBand(db) }
        return copy(equalizer = equalizer.copy(on = true, gainsDb = gains))
    }

    fun withPreamp(db: Float): AudioEffects =
        copy(equalizer = equalizer.copy(on = true, preampDb = clampPreamp(db)))

    fun withEqualizer(on: Boolean): AudioEffects = copy(equalizer = equalizer.copy(on = on))

    fun withReverb(on: Boolean): AudioEffects = copy(reverb = reverb.copy(on = on))

    /** Picking a room is wanting one. */
    fun withRoom(room: ReverbRoom): AudioEffects = copy(reverb = reverb.copy(on = true, room = room))

    fun withWet(wet: Float): AudioEffects = copy(reverb = reverb.copy(on = true, wet = clampWet(wet)))

    companion object {
        /** A fresh install: both off, the curve flat, the room the smallest. */
        val Off = AudioEffects(
            equalizer = Equalizer(on = false, gainsDb = EqPreset.Flat.gainsDb, preampDb = 0f),
            reverb = Reverb(on = false, room = ReverbRoom.Room, wet = DEFAULT_WET),
        )
    }
}

data class Equalizer(
    val on: Boolean,
    /** One gain per entry in [EQ_BANDS_HZ], in decibels. */
    val gainsDb: List<Float>,
    /** Output trim, at most 0: boosting bands adds gain to audio that may already be loud. */
    val preampDb: Float,
) {
    /**
     * Which preset these values are, or [EqPreset.Custom] once anything moved.
     *
     * Derived rather than stored, as the web's `identifyPreset` does: a curve
     * dragged back onto a preset *is* that preset, and a stored name would say
     * otherwise.
     */
    val preset: EqPreset
        get() = EqPreset.choices.firstOrNull { it.matches(gainsDb, preampDb) } ?: EqPreset.Custom
}

data class Reverb(
    val on: Boolean,
    val room: ReverbRoom,
    /** How much of what is heard is the room, 0..1. */
    val wet: Float,
)

/**
 * The web's presets, in its order. `Custom` is not a choice — it is the name of
 * a curve that is none of them, and it carries no values of its own.
 */
enum class EqPreset(val gainsDb: List<Float>, val preampDb: Float) {
    Flat(listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0f),
    Bass(listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f), -6f),
    Vocal(listOf(-2f, -2f, -1f, 0f, 2f, 3f, 3f, 2f, 0f, 0f), -3f),
    Treble(listOf(0f, 0f, 0f, 0f, 0f, 1f, 2f, 4f, 5f, 5f), -5f),
    Loudness(listOf(6f, 5f, 3f, 0f, -2f, -2f, 0f, 3f, 5f, 6f), -6f),
    Custom(emptyList(), 0f),
    ;

    internal fun matches(gains: List<Float>, preamp: Float): Boolean =
        gains.size == gainsDb.size &&
            gains.zip(gainsDb).all { (a, b) -> abs(a - b) < PRESET_TOLERANCE_DB } &&
            abs(preamp - preampDb) < PRESET_TOLERANCE_DB

    companion object {
        /** What a person can pick. */
        val choices: List<EqPreset> = entries.filter { it != Custom }
    }
}

/** The web's four rooms. How each sounds is the player's business, not this one's. */
enum class ReverbRoom { Room, Plate, Hall, Cathedral }

/**
 * Ten ISO bands. The bottom and top are shelves on the web, so "bass boost"
 * lifts everything under 32 Hz rather than a narrow bell; the label is the
 * centre frequency either way.
 */
val EQ_BANDS_HZ: List<Int> = listOf(32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

const val MAX_BAND_DB = 12f
const val MIN_PREAMP_DB = -12f
const val MAX_PREAMP_DB = 0f
const val DEFAULT_WET = 0.25f

/**
 * Half a decibel. A finger on a slider lands between whole numbers, and a curve
 * that is 0.02 dB from Bass Boost is Bass Boost to anybody listening.
 */
private const val PRESET_TOLERANCE_DB = 0.25f

/** Bands move in half decibels, so a readout says "+3.5 dB" rather than "+3.4712". */
fun clampBand(db: Float): Float =
    if (db.isNaN()) 0f else roundToHalf(db.coerceIn(-MAX_BAND_DB, MAX_BAND_DB))

fun clampPreamp(db: Float): Float =
    if (db.isNaN()) 0f else roundToHalf(db.coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB))

fun clampWet(wet: Float): Float = if (wet.isNaN()) DEFAULT_WET else wet.coerceIn(0f, 1f)

private fun roundToHalf(db: Float): Float = (db * 2).roundToInt() / 2f
