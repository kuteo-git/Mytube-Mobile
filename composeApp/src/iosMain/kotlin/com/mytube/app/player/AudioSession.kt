package com.mytube.app.player

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionOptionKey
import platform.AVFAudio.AVAudioSessionInterruptionOptionShouldResume
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeEnded
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.AVFAudio.setActive
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.darwin.dispatch_async
import platform.darwin.dispatch_queue_create

/**
 * The players holding the audio session, main thread only. A video opened over
 * another has its player before the last one lets go, and a session closed then
 * stops the new video's sound: on the phone the closing takes some 600 ms, so
 * it landed before or after the new video had begun.
 */
private var holders = 0

/**
 * One player's hold on the app's audio session, for playback with the screen
 * off. The last to go closes it.
 */
@OptIn(ExperimentalForeignApi::class)
internal class AudioSessionHold {
    private var held = true

    init {
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, null)
        holders++
        activateSession(true)
    }

    /** Taken back after a call. */
    fun again() = activateSession(true)

    fun letGo() {
        if (!held) return
        held = false
        if (--holders == 0) activateSession(false)
    }
}

/** What takes the sound from a player: a call or an alarm, and the headphones coming out. */
internal class SoundInterruptions(
    onBegan: () -> Unit,
    onEnded: (mayResume: Boolean) -> Unit,
    onHeadphonesOut: () -> Unit,
) {
    private val center = NSNotificationCenter.defaultCenter

    private val interruptions: Any = center.addObserverForName(
        name = AVAudioSessionInterruptionNotification,
        `object` = AVAudioSession.sharedInstance(),
        queue = NSOperationQueue.mainQueue,
    ) { note ->
        val info = note?.userInfo
        val type = (info?.get(AVAudioSessionInterruptionTypeKey) as? NSNumber)?.unsignedLongValue
        val options = (info?.get(AVAudioSessionInterruptionOptionKey) as? NSNumber)?.unsignedLongValue ?: 0uL
        when (type) {
            AVAudioSessionInterruptionTypeBegan -> onBegan()
            AVAudioSessionInterruptionTypeEnded ->
                onEnded(options and AVAudioSessionInterruptionOptionShouldResume != 0uL)
        }
    }

    private val routes: Any = center.addObserverForName(
        name = AVAudioSessionRouteChangeNotification,
        `object` = AVAudioSession.sharedInstance(),
        queue = NSOperationQueue.mainQueue,
    ) { note ->
        val reason = (note?.userInfo?.get(AVAudioSessionRouteChangeReasonKey) as? NSNumber)?.unsignedLongValue
        if (reason == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) onHeadphonesOut()
    }

    fun stop() {
        center.removeObserver(interruptions)
        center.removeObserver(routes)
    }
}

/**
 * Every activation and deactivation of the audio session, in the order asked.
 *
 * `setActive` waits on the audio hardware: deactivating after the close button
 * held the main thread 593 and 631 ms on the iPhone, the close's last frames
 * frozen. Off the main thread, and on one serial queue so a close followed at
 * once by another video still ends active.
 */
private val sessionQueue = dispatch_queue_create("com.mytube.app.audio-session", null)

@OptIn(ExperimentalForeignApi::class)
private fun activateSession(active: Boolean) {
    dispatch_async(sessionQueue) { AVAudioSession.sharedInstance().setActive(active, null) }
}

/**
 * Other work on the audio session, in order with the player's: dictation
 * switches the category to record and back, and must not cross an activation.
 */
internal fun onAudioSessionQueue(work: () -> Unit) {
    dispatch_async(sessionQueue) { work() }
}
