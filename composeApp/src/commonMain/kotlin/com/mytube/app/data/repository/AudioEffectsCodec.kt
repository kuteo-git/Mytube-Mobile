package com.mytube.app.data.repository

import com.mytube.app.domain.model.AudioEffects
import com.mytube.app.domain.model.EQ_BANDS_HZ
import com.mytube.app.domain.model.Equalizer
import com.mytube.app.domain.model.Reverb
import com.mytube.app.domain.model.ReverbRoom
import com.mytube.app.domain.model.clampBand
import com.mytube.app.domain.model.clampPreamp
import com.mytube.app.domain.model.clampWet

/*
 * The equaliser and the room as one line of the settings file:
 *
 *   eq=on;gains=6,5,4,2,0,0,0,0,0,0;preamp=-6;reverb=off;room=Hall;wet=0.25
 *
 * Words, like every other value in that file, so somebody looking at why a
 * phone sounds odd can read it. Read defensively for the same reason the levels
 * are: a hand-edited value leaves the app playing, at worst with the effects off.
 */

internal fun encodeAudioEffects(effects: AudioEffects): String = listOf(
    "eq=${onOff(effects.equalizer.on)}",
    "gains=${effects.equalizer.gainsDb.joinToString(",") { it.toString() }}",
    "preamp=${effects.equalizer.preampDb}",
    "reverb=${onOff(effects.reverb.on)}",
    "room=${effects.reverb.room.name}",
    "wet=${effects.reverb.wet}",
).joinToString(";")

internal fun decodeAudioEffects(stored: String): AudioEffects {
    if (stored.isBlank()) return AudioEffects.Off
    val fields = stored.split(';')
        .mapNotNull { part ->
            val at = part.indexOf('=')
            if (at <= 0) null else part.substring(0, at).trim() to part.substring(at + 1).trim()
        }
        .toMap()
    val off = AudioEffects.Off

    // A curve with the wrong number of bands is not a curve: the bands would
    // land on the wrong frequencies. Flat rather than a guess.
    val gains = fields["gains"]
        ?.split(',')
        ?.map { it.trim().toFloatOrNull() }
        ?.takeIf { list -> list.size == EQ_BANDS_HZ.size && list.all { it != null } }
        ?.map { clampBand(it!!) }
        ?: off.equalizer.gainsDb

    return AudioEffects(
        equalizer = Equalizer(
            on = fields["eq"] == "on",
            gainsDb = gains,
            preampDb = fields["preamp"]?.toFloatOrNull()?.let(::clampPreamp) ?: off.equalizer.preampDb,
        ),
        reverb = Reverb(
            on = fields["reverb"] == "on",
            room = ReverbRoom.entries.firstOrNull { it.name == fields["room"] } ?: off.reverb.room,
            wet = fields["wet"]?.toFloatOrNull()?.let(::clampWet) ?: off.reverb.wet,
        ),
    )
}

private fun onOff(on: Boolean) = if (on) "on" else "off"
