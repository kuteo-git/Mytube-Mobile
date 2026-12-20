package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlin.math.abs

/**
 * The remote's microphone button, pressed. The television sends it to its
 * assistant, and Mytube is that assistant when the household makes it one:
 * the activity is started with a listen intent, and the app opens the agent
 * listening. A press made before the app has drawn waits for it.
 */
class RemoteMicrophone {
    private val presses = Channel<Unit>(Channel.CONFLATED)

    fun pressed() {
        presses.trySend(Unit)
    }

    val pressesSeen: Flow<Unit> = presses.receiveAsFlow()
}

/**
 * Records one spoken question from the remote, or null where there is no
 * microphone to record (a phone dictates on its own; see `Dictation`).
 */
interface RemoteListener {
    /**
     * Records until [SpeechEnd] says the question is over; [onDone] gets the
     * recording as a wav, or null when nothing was said or recording failed.
     * Called on the main thread.
     */
    fun start(onDone: (ByteArray?) -> Unit)

    /** Stops at once; the pending [start]'s callback is never called. */
    fun cancel()
}

@Composable
expect fun rememberRemoteListener(): RemoteListener?

/**
 * When a question spoken into the remote is over, slice by slice. Measured on
 * the household's Chromecast: the input opens with a jump from full scale and
 * the remote's own audio joins 300-500 ms in, so nothing before
 * [SWITCHING_MILLIS] is the question. Between the two the input drifts back
 * from full scale (peaks of 3,197 at 500 ms), so the loudest sample cannot
 * tell that drift from a voice, which peaks at only 500-1,300. [loudness]
 * can: a voice steps 110-1,200 between neighbouring samples, the quiet room
 * 7-65, the drift under 8.
 */
class SpeechEnd {
    var spoke = false
        private set
    private var samples = 0L
    private var lastVoiceMillis = 0L
    private var loudBefore = false

    /**
     * Whether to stop, after the next slice of the recording, [pcm] from [from]
     * until [to]. A voice is two loud slices running: a lone one is the
     * remote's click, which once ended a recording before the question began.
     */
    fun heard(pcm: ShortArray, from: Int, to: Int): Boolean {
        samples += to - from
        val atMillis = samples * 1000 / SAMPLE_RATE
        if (atMillis < SWITCHING_MILLIS) return false
        val loud = loudness(pcm, from, to) >= VOICE_STEP
        if (loud && (loudBefore || spoke)) {
            spoke = true
            lastVoiceMillis = atMillis
        }
        loudBefore = loud
        return when {
            atMillis >= LONGEST_MILLIS -> true
            spoke -> atMillis - lastVoiceMillis >= PAUSE_MILLIS
            else -> atMillis >= SILENT_START_MILLIS
        }
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        const val SWITCHING_MILLIS = 600L
        const val VOICE_STEP = 90
        const val PAUSE_MILLIS = 1_200L
        const val SILENT_START_MILLIS = 6_000L
        const val LONGEST_MILLIS = 12_000L
    }
}

/**
 * How loud [pcm] is from [from] until [to]: the largest step between
 * neighbouring samples, which a slow drift of the input never makes.
 */
fun loudness(pcm: ShortArray, from: Int, to: Int): Int {
    var step = 0
    for (i in from + 1 until to) step = maxOf(step, kotlin.math.abs(pcm[i] - pcm[i - 1]))
    return step
}

/**
 * The chime as listening starts ([rising]) and as it ends: two short notes,
 * each faded in and out so neither clicks. Listening starts once the first has
 * played, so the chime is never in the recording.
 */
fun earcon(rising: Boolean): ByteArray {
    val rate = SpeechEnd.SAMPLE_RATE
    val notes = if (rising) listOf(660.0, 990.0) else listOf(990.0, 660.0)
    val each = rate * EARCON_NOTE_MILLIS / 1000
    val fade = rate * 8.0 / 1000
    val pcm = ShortArray(each * notes.size) { i ->
        val k = i % each
        val gain = minOf(1.0, k / fade, (each - k) / fade)
        (EARCON_LEVEL * gain * kotlin.math.sin(2 * kotlin.math.PI * notes[i / each] * i / rate)).toInt().toShort()
    }
    return wavOf(pcm, pcm.size, rate)
}

const val EARCON_NOTE_MILLIS = 80
private const val EARCON_LEVEL = 0.25 * 32_767

/** 16-bit mono PCM as a wav file. */
/**
 * [wav] with its pauses made short, as one voice reading on: VieNeu keeps
 * 180 ms of silence at each end of a piece and breathes 330-690 ms at a comma
 * (measured 2026-12-20), so an answer said piece after piece stopped and
 * started. The lead is cut to [TIGHT_LEAD_MILLIS], the tail to
 * [TIGHT_TAIL_MILLIS] and a pause to [TIGHT_PAUSE_MILLIS], keeping each
 * pause's two edges so the voice fades as it did. Anything but a 16-bit
 * mono PCM wav is given back as it came.
 */
fun tightPauses(wav: ByteArray): ByteArray {
    fun int(at: Int, size: Int) = (0 until size).fold(0) { v, i -> v or ((wav[at + i].toInt() and 0xFF) shl (8 * i)) }
    if (wav.size < 44 || wav.decodeToString(0, 4) != "RIFF" || wav.decodeToString(8, 12) != "WAVE") return wav
    var at = 12
    var rate = 0
    var mono16 = false
    var data = -1
    var size = 0
    while (at + 8 <= wav.size) {
        val id = wav.decodeToString(at, at + 4)
        val length = int(at + 4, 4)
        if (id == "fmt ") {
            mono16 = int(at + 8, 2) == 1 && int(at + 10, 2) == 1 && int(at + 22, 2) == 16
            rate = int(at + 12, 4)
        }
        if (id == "data") { data = at + 8; size = minOf(length, wav.size - data); break }
        at += 8 + length + (length and 1)
    }
    if (!mono16 || data < 0 || rate <= 0) return wav
    val samples = size / 2
    val pcm = ShortArray(samples) { int(data + it * 2, 2).toShort() }
    val window = rate / 100
    val windows = samples / window
    val quiet = BooleanArray(windows) { w -> (0 until window).all { abs(pcm[w * window + it].toInt()) < QUIET_LEVEL } }
    val kept = ArrayList<IntRange>()
    var w = 0
    while (w < windows) {
        var end = w
        while (end < windows && quiet[end] == quiet[w]) end++
        val from = w * window
        val to = if (end == windows) samples else end * window
        val keep = when {
            !quiet[w] -> to - from
            w == 0 -> minOf(to - from, TIGHT_LEAD_MILLIS * rate / 1000)
            end == windows -> minOf(to - from, TIGHT_TAIL_MILLIS * rate / 1000)
            else -> minOf(to - from, TIGHT_PAUSE_MILLIS * rate / 1000)
        }
        when {
            keep == to - from -> kept += from until to
            w == 0 -> kept += (to - keep) until to
            end == windows -> kept += from until (from + keep)
            else -> { kept += from until (from + keep / 2); kept += (to - (keep - keep / 2)) until to }
        }
        w = end
    }
    val out = ShortArray(kept.sumOf { it.last - it.first + 1 })
    var n = 0
    for (range in kept) for (i in range) out[n++] = pcm[i]
    return wavOf(out, n, rate)
}

/** Shorter pauses than VieNeu's, in a spoken answer: see [tightPauses]. */
const val TIGHT_LEAD_MILLIS = 40
const val TIGHT_TAIL_MILLIS = 120
const val TIGHT_PAUSE_MILLIS = 220

/** Below this a 10 ms window is a pause: a voice's quietest syllable peaks well above. */
private const val QUIET_LEVEL = 300

fun wavOf(pcm: ShortArray, samples: Int, rate: Int): ByteArray {
    val data = samples * 2
    val out = ByteArray(44 + data)
    fun text(at: Int, s: String) = s.forEachIndexed { i, c -> out[at + i] = c.code.toByte() }
    fun int(at: Int, v: Int) = repeat(4) { out[at + it] = (v shr (8 * it)).toByte() }
    fun short(at: Int, v: Int) = repeat(2) { out[at + it] = (v shr (8 * it)).toByte() }
    text(0, "RIFF"); int(4, 36 + data); text(8, "WAVE")
    text(12, "fmt "); int(16, 16); short(20, 1); short(22, 1)
    int(24, rate); int(28, rate * 2); short(32, 2); short(34, 16)
    text(36, "data"); int(40, data)
    for (i in 0 until samples) short(44 + i * 2, pcm[i].toInt())
    return out
}
