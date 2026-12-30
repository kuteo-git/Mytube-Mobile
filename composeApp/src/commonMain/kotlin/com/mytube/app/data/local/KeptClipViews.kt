package com.mytube.app.data.local

import com.mytube.app.data.remote.GatewayException
import com.mytube.app.domain.model.ClipWatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** A clip watched on this device that the server has not heard of yet. */
@Serializable
internal data class KeptClipView(
    /** Who watched: the profile may have changed by the time it is sent. */
    val profile: String,
    val clip: String,
    val seconds: Double = 0.0,
    val loops: Int = 0,
    val picked: Boolean = false,
)

/** More than this unsent and the oldest are forgotten: a server gone for good. */
private const val MOST_KEPT = 500

private val json = Json { ignoreUnknownKeys = true }
private val views = ListSerializer(KeptClipView.serializer())

/** The views waiting for the server, on the device so that closing the app loses none. */
internal class KeptClipViews(private val settings: SettingsDataSource) {
    private val lock = Mutex()
    private val sending = Mutex()

    suspend fun waiting(): List<KeptClipView> = lock.withLock { read() }

    /** One entry a clip: the longest watch of it. */
    suspend fun keep(profile: String, watch: ClipWatch) = lock.withLock {
        val all = read()
        val known = all.firstOrNull { it.profile == profile && it.clip == watch.clipId }
        val now = KeptClipView(
            profile, watch.clipId,
            seconds = maxOf(watch.seconds, known?.seconds ?: 0.0),
            loops = maxOf(watch.loops, known?.loops ?: 0),
            picked = watch.picked || known?.picked == true,
        )
        write((all - setOfNotNull(known) + now).takeLast(MOST_KEPT))
    }

    /**
     * [tell]s the server of each, oldest first, forgetting those it took and
     * those it refuses: of a clip it no longer has, it would say the same for
     * ever, and hold up every view behind. With no answer they all wait.
     */
    suspend fun send(tell: suspend (KeptClipView) -> Unit) {
        if (!sending.tryLock()) return
        try {
            for (view in waiting()) {
                try {
                    tell(view)
                } catch (e: GatewayException) {
                    if (e.status !in 400..499) throw e
                }
                // Only as it was sent: watched on meanwhile, it has more to say.
                lock.withLock { write(read() - view) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Kept, and left out of what is asked for next.
        } finally {
            sending.unlock()
        }
    }

    private suspend fun read(): List<KeptClipView> {
        val raw = settings.get(SettingsKeys.CLIP_VIEWS).orEmpty()
        return if (raw.isEmpty()) emptyList() else runCatching { json.decodeFromString(views, raw) }.getOrDefault(emptyList())
    }

    private suspend fun write(all: List<KeptClipView>) =
        settings.set(SettingsKeys.CLIP_VIEWS, if (all.isEmpty()) "" else json.encodeToString(views, all))
}
