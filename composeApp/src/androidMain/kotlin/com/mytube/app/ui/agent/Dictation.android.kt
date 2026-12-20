package com.mytube.app.ui.agent

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberDictation(languageCode: String): Dictation? {
    val context = LocalContext.current
    val available = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val dictation = remember(languageCode) {
        AndroidDictation(context, languageCode) { permission.launch(Manifest.permission.RECORD_AUDIO) }
    }
    DisposableEffect(dictation) { onDispose { dictation.cancel() } }
    return if (available) dictation else null
}

/**
 * One `SpeechRecognizer` per hold, destroyed when its answer is in.
 *
 * The recogniser may end on its own (a pause in speech) while the button is
 * still held: what it heard is kept and handed over on the release.
 */
private class AndroidDictation(
    private val context: Context,
    private val language: String,
    private val askPermission: () -> Unit,
) : Dictation {
    private var recognizer: SpeechRecognizer? = null
    private var heard = ""
    private var ended = false
    private var onHeard: (String) -> Unit = {}
    private var onDone: ((String) -> Unit)? = null

    override fun start(onHeard: (String) -> Unit, onRefused: () -> Unit) {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            askPermission()
            onRefused()
            return
        }
        cancel()
        heard = ""
        ended = false
        this.onHeard = onHeard
        val created = SpeechRecognizer.createSpeechRecognizer(context)
        created.setRecognitionListener(listener)
        created.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
        )
        recognizer = created
    }

    override fun finish(onDone: (String) -> Unit) {
        val running = recognizer
        if (running == null || ended) {
            release()
            onDone(heard)
            return
        }
        this.onDone = onDone
        running.stopListening()
    }

    override fun cancel() {
        onDone = null
        recognizer?.cancel()
        release()
    }

    private fun release() {
        recognizer?.destroy()
        recognizer = null
    }

    /** The recogniser has said all it will: hand it over if the hold is over. */
    private fun ended() {
        ended = true
        val done = onDone ?: return
        onDone = null
        release()
        done(heard)
    }

    private val listener = object : RecognitionListener {
        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults.firstResult()
            if (text.isNotBlank()) {
                heard = text
                onHeard(text)
            }
        }

        override fun onResults(results: Bundle?) {
            results.firstResult().takeIf { it.isNotBlank() }?.let { heard = it }
            ended()
        }

        override fun onError(error: Int) = ended()
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}

private fun Bundle?.firstResult(): String =
    this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
