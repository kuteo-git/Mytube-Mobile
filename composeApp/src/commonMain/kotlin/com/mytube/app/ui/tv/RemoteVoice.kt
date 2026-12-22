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
 *
 * The recording starts with the R1's start sound, not after it: started
 * after its 0.97 s, the remote joining late and the switch dropped, the first
 * word of a question asked as the sound ended was lost ("mở nhạc sơn tùng"
 * heard as "nhạc sơn tùng"). Nothing during [START_SOUND_MILLIS] is taken
 * for a voice, since the remote may hear the sound, but it is kept.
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
        if (atMillis < START_SOUND_MILLIS) return false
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
        const val START_SOUND_MILLIS = 1_000L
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
 * One spoken piece's wav as it arrives, given back as samples with its pauses
 * made short, as one voice reading on: VieNeu keeps 180 ms of silence at each
 * end of a piece and breathes 330-690 ms at a comma (measured 2026-12-20), so
 * an answer said piece after piece stopped and started. The lead is cut to
 * [TIGHT_LEAD_MILLIS], the tail to [TIGHT_TAIL_MILLIS] and a pause to
 * [TIGHT_PAUSE_MILLIS], keeping each pause's two edges so the voice fades as
 * it did. A voice is given back as soon as it arrives; a pause waits until
 * the voice after it, or the end, says how much of it to keep. Anything but
 * a 16-bit mono PCM wav gives nothing, and [rate] stays 0.
 */
class TightSpeech {
    var rate = 0
        private set

    private var head = ByteArray(0)
    private var unsupported = false
    private var odd: Byte? = null
    private var window = 0
    private val partial = ShortArrayBuilder()
    private val pause = ShortArrayBuilder()
    private var spoken = false

    /** The samples [bytes] complete, ready to be heard. */
    fun push(bytes: ByteArray): ShortArray {
        if (unsupported) return EMPTY
        var data = bytes
        if (window == 0) {
            head += bytes
            val at = dataStart(head) ?: return EMPTY
            if (rate <= 0) { unsupported = true; return EMPTY }
            window = rate / 100
            data = head.copyOfRange(at, head.size)
            head = ByteArray(0)
        }
        val out = ShortArrayBuilder()
        var i = 0
        odd?.let { low ->
            if (data.isEmpty()) return EMPTY
            take(sample(low, data[0]), out)
            odd = null
            i = 1
        }
        while (i + 1 < data.size) { take(sample(data[i], data[i + 1]), out); i += 2 }
        if (i < data.size) odd = data[i]
        return out.build()
    }

    /** What was held back at the end of the piece: its tail, cut short. */
    fun finish(): ShortArray {
        if (window == 0 || unsupported || (!spoken && pause.size == 0)) return EMPTY
        val out = ShortArrayBuilder()
        if (pause.size == 0 && spoken) {
            out.addAll(partial)
        } else if (pause.size > 0 || partial.size > 0) {
            pause.addAll(partial)
            val keep = minOf(pause.size, (if (spoken) TIGHT_TAIL_MILLIS else TIGHT_LEAD_MILLIS) * rate / 1000)
            if (spoken) out.addRange(pause, 0, keep) else out.addRange(pause, pause.size - keep, pause.size)
        }
        partial.clear()
        pause.clear()
        return out.build()
    }

    private fun take(sample: Short, out: ShortArrayBuilder) {
        partial.add(sample)
        if (partial.size < window) return
        val quiet = partial.all { abs(it.toInt()) < QUIET_LEVEL }
        if (quiet) {
            pause.addAll(partial)
        } else {
            if (pause.size > 0) {
                val cap = (if (spoken) TIGHT_PAUSE_MILLIS else TIGHT_LEAD_MILLIS) * rate / 1000
                val keep = minOf(pause.size, cap)
                if (spoken) {
                    out.addRange(pause, 0, keep / 2)
                    out.addRange(pause, pause.size - (keep - keep / 2), pause.size)
                } else {
                    out.addRange(pause, pause.size - keep, pause.size)
                }
                pause.clear()
            }
            out.addAll(partial)
            spoken = true
        }
        partial.clear()
    }

    /** Where the samples begin once [head] holds the header, reading its format; null until then. */
    private fun dataStart(head: ByteArray): Int? {
        fun int(at: Int, size: Int) = (0 until size).fold(0) { v, i -> v or ((head[at + i].toInt() and 0xFF) shl (8 * i)) }
        if (head.size < 12) return null
        if (head.decodeToString(0, 4) != "RIFF" || head.decodeToString(8, 12) != "WAVE") return 0.also { rate = 0 }
        var at = 12
        while (at + 8 <= head.size) {
            val id = head.decodeToString(at, at + 4)
            val length = int(at + 4, 4)
            if (id == "data") return at + 8
            if (id == "fmt ") {
                if (at + 24 > head.size) return null
                val mono16 = int(at + 8, 2) == 1 && int(at + 10, 2) == 1 && int(at + 22, 2) == 16
                rate = if (mono16) int(at + 12, 4) else 0
            }
            at += 8 + length + (length and 1)
        }
        return null
    }

    private fun sample(low: Byte, high: Byte) = ((low.toInt() and 0xFF) or (high.toInt() shl 8)).toShort()

    private companion object {
        val EMPTY = ShortArray(0)
    }
}

/** A growing list of samples with no boxing. */
private class ShortArrayBuilder {
    private var items = ShortArray(4096)
    var size = 0
        private set

    fun add(s: Short) {
        if (size == items.size) items = items.copyOf(size * 2)
        items[size++] = s
    }

    fun addAll(other: ShortArrayBuilder) = addRange(other, 0, other.size)

    fun addRange(other: ShortArrayBuilder, from: Int, to: Int) {
        for (i in from until to) add(other.items[i])
    }

    fun all(test: (Short) -> Boolean): Boolean {
        for (i in 0 until size) if (!test(items[i])) return false
        return true
    }

    fun clear() {
        size = 0
    }

    fun build(): ShortArray = items.copyOf(size)
}

/** Shorter pauses than VieNeu's, in a spoken answer: see [TightSpeech]. */
const val TIGHT_LEAD_MILLIS = 40
const val TIGHT_TAIL_MILLIS = 120
const val TIGHT_PAUSE_MILLIS = 220

/** Below this a 10 ms window is a pause: a voice's quietest syllable peaks well above. */
private const val QUIET_LEVEL = 300

/** 16-bit mono PCM as a wav file. */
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
