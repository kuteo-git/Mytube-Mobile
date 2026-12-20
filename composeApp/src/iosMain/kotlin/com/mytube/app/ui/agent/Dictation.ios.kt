package com.mytube.app.ui.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.mytube.app.player.onAudioSessionQueue
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionAllowBluetooth
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeDefault
import platform.AVFAudio.AVAudioSessionRecordPermissionGranted
import platform.AVFAudio.AVAudioSessionRecordPermissionUndetermined
import platform.AVFAudio.setActive
import platform.Foundation.NSLocale
import platform.Speech.SFSpeechAudioBufferRecognitionRequest
import platform.Speech.SFSpeechRecognitionTask
import platform.Speech.SFSpeechRecognizer
import platform.Speech.SFSpeechRecognizerAuthorizationStatus
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_MSEC
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

@Composable
actual fun rememberDictation(languageCode: String): Dictation? {
    val dictation = remember(languageCode) { IosDictation(languageCode) }
    DisposableEffect(dictation) { onDispose { dictation.cancel() } }
    return if (dictation.available) dictation else null
}

/**
 * The microphone into `SFSpeechRecognizer`, through an `AVAudioEngine` tap.
 *
 * The session is the player's, category Playback: recording needs
 * PlayAndRecord, so it is switched for the hold and back after it, on the
 * player's own session queue (`setActive` waits on the hardware and never
 * runs on the main thread). The speaker stays the output, not the earpiece.
 */
@OptIn(ExperimentalForeignApi::class)
private class IosDictation(languageCode: String) : Dictation {
    private val recognizer: SFSpeechRecognizer? =
        SFSpeechRecognizer(locale = NSLocale(localeIdentifier = if (languageCode == "vi") "vi-VN" else "en-US"))
    val available: Boolean get() = recognizer != null

    private val engine = AVAudioEngine()
    private var request: SFSpeechAudioBufferRecognitionRequest? = null
    private var task: SFSpeechRecognitionTask? = null
    private var heard = ""
    private var onDone: ((String) -> Unit)? = null
    private var recording = false

    override fun start(onHeard: (String) -> Unit, onRefused: () -> Unit) {
        val speech = SFSpeechRecognizer.authorizationStatus()
        val microphone = AVAudioSession.sharedInstance().recordPermission
        if (speech == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized &&
            microphone == AVAudioSessionRecordPermissionGranted
        ) {
            begin(onHeard)
            return
        }
        // Asked now, listened to on the next hold: a question box over a held
        // button would leave the hold with nothing to end.
        if (speech == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusNotDetermined) {
            SFSpeechRecognizer.requestAuthorization { _ ->
                if (microphone == AVAudioSessionRecordPermissionUndetermined) {
                    AVAudioSession.sharedInstance().requestRecordPermission { _ -> }
                }
            }
        } else if (microphone == AVAudioSessionRecordPermissionUndetermined) {
            AVAudioSession.sharedInstance().requestRecordPermission { _ -> }
        }
        onRefused()
    }

    private fun begin(onHeard: (String) -> Unit) {
        val recognizer = recognizer ?: return
        cancel()
        heard = ""
        val asked = SFSpeechAudioBufferRecognitionRequest().apply { shouldReportPartialResults = true }
        request = asked
        onAudioSessionQueue {
            val session = AVAudioSession.sharedInstance()
            session.setCategory(
                AVAudioSessionCategoryPlayAndRecord,
                mode = AVAudioSessionModeDefault,
                options = AVAudioSessionCategoryOptionDefaultToSpeaker or AVAudioSessionCategoryOptionAllowBluetooth,
                error = null,
            )
            session.setActive(true, null)
            dispatch_async(dispatch_get_main_queue()) {
                // Let go, or another hold begun, while the session switched.
                if (request !== asked) return@dispatch_async
                val input = engine.inputNode
                input.installTapOnBus(0u, bufferSize = 1024u, format = input.outputFormatForBus(0u)) { buffer, _ ->
                    if (buffer != null) asked.appendAudioPCMBuffer(buffer)
                }
                engine.prepare()
                recording = engine.startAndReturnError(null)
                if (!recording) {
                    input.removeTapOnBus(0u)
                    ended()
                    return@dispatch_async
                }
                task = recognizer.recognitionTaskWithRequest(asked) { result, error ->
                    dispatch_async(dispatch_get_main_queue()) {
                        if (request !== asked) return@dispatch_async
                        val text = result?.bestTranscription?.formattedString.orEmpty()
                        if (text.isNotBlank()) {
                            heard = text
                            onHeard(text)
                        }
                        if (error != null || result?.isFinal() == true) ended()
                    }
                }
            }
        }
    }

    override fun finish(onDone: (String) -> Unit) {
        val asked = request
        if (asked == null) {
            onDone(heard)
            return
        }
        this.onDone = onDone
        stopRecording()
        asked.endAudio()
        // The final result normally follows within a few hundred ms; a
        // recogniser that never sends one must not hold the answer for ever.
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (FINAL_WAIT_MS * NSEC_PER_MSEC.toLong())), dispatch_get_main_queue()) {
            if (request === asked) ended()
        }
    }

    override fun cancel() {
        onDone = null
        task?.cancel()
        val wasAsking = request != null
        teardown()
        if (wasAsking) restoreSession()
    }

    /** The recogniser has said all it will: hand it over if the hold is over. */
    private fun ended() {
        val done = onDone
        if (done == null && recording) return
        onDone = null
        teardown()
        restoreSession()
        done?.invoke(heard)
    }

    private fun stopRecording() {
        if (!recording) return
        recording = false
        engine.stop()
        engine.inputNode.removeTapOnBus(0u)
    }

    private fun teardown() {
        stopRecording()
        task = null
        request = null
    }

    private fun restoreSession() = onAudioSessionQueue {
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, null)
        session.setActive(true, null)
    }

    private companion object {
        const val FINAL_WAIT_MS = 1500L
    }
}
