package com.mytube.app.domain.player

import kotlin.math.floor
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One of the deck's players and the picture it draws into, for good. */
interface ClipPicture {
    /** Fetches [clip] and draws its frame at [at] seconds, standing there. */
    fun open(clip: DeckClip, at: Double)

    /** From where it stands, round and round. */
    fun play()
    fun pause()
    fun seekTo(seconds: Double)
    val positionSeconds: Double
    var volume: Float

    /** Frees what it is held open with. It draws nothing until it is opened again. */
    fun letGo()

    /** Whether what is on the picture is a frame of what was opened last. */
    val hasFrame: Boolean
    val hasFailed: Boolean

    /** Called when either of those changes, on the main thread. */
    var onChange: () -> Unit
}

data class DeckClip(
    val id: String,
    val url: String,
    /** Width over height, known before a frame of it is. */
    val aspect: Float,
)

/**
 * A clip made for a phone may fill it, a little cut from its sides. One wider
 * than that is always whole: a landscape clip filled would lose two thirds of
 * itself.
 */
fun mayFillTheScreen(aspect: Float): Boolean = aspect in 0.01f..0.65f

/**
 * How much larger than whole a clip is drawn, on a screen [screenAspect] wide
 * for its height: with [fill] at 0 all of it shows, at 1 no bar is left.
 */
fun clipScale(aspect: Float, screenAspect: Float, fill: Float): Float {
    if (!mayFillTheScreen(aspect) || screenAspect <= 0f) return 1f
    val covering = maxOf(aspect / screenAspect, screenAspect / aspect)
    return 1f + (covering - 1f) * fill
}

/** The deck's three pictures as the platform draws them, and the sound they share. */
interface ClipPlayers {
    val pictures: List<ClipPicture>

    /** The device is too weak to have all three open at once. */
    val twoAtMost: Boolean

    /** A call, another app or the headphones coming out took the sound. */
    var onSilenced: () -> Unit

    /** Asks the system for the sound. False when it will not give it. */
    fun takeSound(): Boolean
    fun leaveSound()

    /** The narrator's speakers, ducking [sound]; the platform's to let go with the rest. */
    fun narrationHost(sound: VideoSound): NarrationHost
    fun release()
}

fun interface ClipPlayersFactory {
    fun create(): ClipPlayers
}

/** The previous clip, the one showing and the next. */
const val DECK_PICTURES = 3

/**
 * The picture a page is drawn in, for as long as the page lives.
 *
 * Fixed by the page's number, so any three pages in a row have one each and a
 * swipe never hands a player to another picture or adds a view to the screen.
 */
fun pictureOf(page: Int): Int = page.mod(DECK_PICTURES)

/** The page nearest [position] that picture [index] draws. */
fun pageIn(index: Int, position: Float): Int {
    val nearest = floor(position + 0.5f).toInt()
    return (nearest - 1..nearest + 1).first { pictureOf(it) == index }
}

/**
 * Three players for the clip showing and its neighbours: the next is open and
 * on its first frame before it is asked for, so turning to it is only play.
 *
 * On a device too weak for three, [neighbours] is the next alone; for a clip
 * on its own, none.
 *
 * What it sounds like is the clip on the current page.
 *
 * Main thread, all of it.
 */
class ClipDeck(
    private val pictures: List<ClipPicture>,
    private val scope: CoroutineScope,
    /** Where a clip was left, for the one on the current page to go on from; 0 is its start. */
    private val leftAt: (DeckClip) -> Double,
    /** The clip on the current page will not play; the screen goes on to the next. */
    private val onGivenUp: (page: Int) -> Unit,
    /** Which clips beside the one showing are kept open, the one wanted first to begin with. */
    private val neighbours: List<Int>,
    /** What the pictures come with from the deck that had them, all null when they are new. */
    open: List<DeckClip?>,
    private val time: TimeSource = TimeSource.Monotonic,
) : VideoSound {
    init {
        require(pictures.size == DECK_PICTURES)
    }

    private val held = open.toTypedArray()
    private var clips: List<DeckClip> = emptyList()
    private var page = -1
    // What was handed over may be playing, and is stopped like any other if nothing here plays it.
    private var playing = open.any { it != null }
    private var watchdog: Job? = null

    /** One clip has been given up with no picture seen since: the next is not its own fault. */
    private var gaveUpLast = false

    private var watchedMillis = 0L
    private var playingSince: TimeMark? = null

    private val _framed = MutableStateFlow<Set<String>>(emptySet())

    /** The clip on the current page; empty with none. */
    val clipId: String get() = clips.getOrNull(page)?.id.orEmpty()

    /** Clips whose own picture is up, so their cover can go. */
    val framed: StateFlow<Set<String>> = _framed.asStateFlow()

    /** Seconds the current clip has been seen moving. */
    val watchedSeconds: Double
        get() = (watchedMillis + (playingSince?.elapsedNow()?.inWholeMilliseconds ?: 0)) / 1000.0

    init {
        pictures.forEach { it.onChange = ::refresh }
    }

    private val current: ClipPicture? get() = if (page in clips.indices) pictures[pictureOf(page)] else null

    override val isPlaying: Boolean get() = playing && current?.let { it.hasFrame && !it.hasFailed } == true
    override val positionSeconds: Double get() = current?.positionSeconds ?: 0.0
    override var volume: Float
        get() = current?.volume ?: 1f
        set(level) {
            current?.volume = level
        }

    fun seekTo(seconds: Double) {
        current?.seekTo(seconds)
    }

    /** The list as it is now. A clip already open stays open; another in the current page's place starts. */
    fun deal(clips: List<DeckClip>) {
        val was = this.clips.getOrNull(page)
        val now = clips.getOrNull(page)
        this.clips = clips
        if (now == was) return
        if (now != null) start() else pictures[pictureOf(page)].pause()
    }

    /** Plays [page], and quiets the one it leaves. Cheap: a finger has just lifted. */
    fun turnTo(page: Int) {
        if (page == this.page) return
        val left = this.page
        this.page = page
        watchedMillis = 0
        playingSince = null
        if (left in clips.indices) pictures[pictureOf(left)].run {
            pause()
            volume = 1f
        }
        if (page !in clips.indices) {
            watchdog?.cancel()
            return
        }
        if (neighbours.size < BOTH) keepOnly(left, page)
        start()
    }

    private fun start() {
        hold(page, leftAt(clips[page]))
        if (playing) pictures[pictureOf(page)].play()
        refresh()
        watch()
    }

    /** Opens the clip below, while the swipe to this one still settles: the next may be a moment away. */
    fun openNext() {
        // The clip just left is still on its way out of sight, and open.
        if (neighbours.size < BOTH || page < 0 || page + 1 !in clips.indices) return
        hold(page + 1, at = 0.0)
        refresh()
    }

    /** Opens the neighbours, on their first frames. For when the page rests: the one just left is out of sight. */
    fun openNeighbours() {
        // Before any is turned to, the first clip is nobody's neighbour.
        if (page < 0) return
        val beside = neighbours.map { page + it }
        if (neighbours.size < BOTH) keepOnly(page, *beside.toIntArray())
        for (near in beside) {
            if (near !in clips.indices) continue
            if (!hold(near, at = 0.0)) pictures[pictureOf(near)].seekTo(0.0)
        }
        refresh()
    }

    private fun keepOnly(vararg pages: Int) {
        for (index in held.indices) {
            if (held[index] == null || pages.any { it in clips.indices && held[index] == clips[it] }) continue
            held[index] = null
            pictures[index].letGo()
        }
        refresh()
    }

    /** Frees every picture; [reopen] opens the current one again, where it was left. */
    fun letGo() {
        setPlaying(false)
        keepOnly()
    }

    fun setPlaying(playing: Boolean) {
        if (this.playing == playing) return
        this.playing = playing
        if (playing && page in clips.indices && held[pictureOf(page)] == null) return reopen()
        current?.run { if (playing) play() else pause() }
        refresh()
        watch()
    }

    /** After [letGo], the current clip and its neighbours open again, playing or not. */
    fun reopen() {
        if (page !in clips.indices || held[pictureOf(page)] != null) return
        start()
        openNeighbours()
    }

    /** The pictures as they are, playing or not, for another deck: this one has none from here on. */
    fun handOver(): List<DeckClip?> {
        val open = held.toList()
        isHandedOver = true
        watchdog?.cancel()
        pictures.forEach { it.onChange = {} }
        held.fill(null)
        clips = emptyList()
        page = -1
        return open
    }

    var isHandedOver = false
        private set

    /** Lets go of the players, which are the platform's to release. */
    fun close() {
        watchdog?.cancel()
        pictures.forEach { it.onChange = {} }
        held.fill(null)
        _framed.value = emptySet()
    }

    /** True when the page's clip had to be opened, which it is at [at]. */
    private fun hold(page: Int, at: Double): Boolean {
        val index = pictureOf(page)
        if (held[index] == clips[page] && !pictures[index].hasFailed) return false
        held[index] = clips[page]
        pictures[index].open(clips[page], at)
        return true
    }

    private fun refresh() {
        // The page it was on still shows what it showed, until it is gone.
        if (isHandedOver) return
        _framed.value = held.indices.filter { pictures[it].hasFrame }.mapNotNull { held[it]?.id }.toSet()
        val moving = isPlaying
        if (moving) gaveUpLast = false
        // One that stops half way, long after it was last watched for.
        if (playing && current?.hasFailed == true && watchdog?.isActive != true) watch()
        if (moving && playingSince == null) playingSince = time.markNow()
        if (!moving) playingSince?.let {
            watchedMillis += it.elapsedNow().inWholeMilliseconds
            playingSince = null
        }
    }

    /**
     * A clip with no picture is opened once more, then given up, or its cover
     * would stand there for ever. Two in a row is no fault of the clips but the
     * wifi: that one is tried until it is back, or every clip waiting would be
     * passed, and counted as seen, with nobody watching.
     */
    private fun watch() {
        watchdog?.cancel()
        if (!playing || page !in clips.indices) return
        val watched = page
        val index = pictureOf(watched)
        watchdog = scope.launch {
            var openedAgain = false
            while (true) {
                delay(NO_PICTURE_MILLIS.milliseconds)
                val picture = pictures[index]
                if (picture.hasFrame && !picture.hasFailed) return@launch
                if (openedAgain && !gaveUpLast) break
                if (!openedAgain || picture.hasFailed) {
                    openedAgain = true
                    // One that failed may have lost its place with its picture.
                    val stood = picture.positionSeconds.takeIf { it > 0 } ?: leftAt(clips[watched])
                    picture.open(clips[watched], stood)
                    picture.play()
                }
            }
            gaveUpLast = true
            onGivenUp(watched)
        }
    }
}

private const val BOTH = 2

const val NO_PICTURE_MILLIS = 4_000L
