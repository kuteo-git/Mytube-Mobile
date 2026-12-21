package com.mytube.app.voice

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionService
import com.mytube.app.MainActivity

/**
 * The television's assistant, when the household makes Mytube it
 * (`cmd role add-role-holder android.app.role.ASSISTANT com.mytube.app`): the
 * remote's microphone button starts a session here, which opens the app
 * listening. Measured on the household's Chromecast: the remote's voice then
 * reaches an `AudioRecord` as the remote submix (see `RemoteListener`).
 */
class AssistantService : VoiceInteractionService()

class AssistantSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = AssistantSession(this)
}

class AssistantSession(service: VoiceInteractionSessionService) : VoiceInteractionSession(service) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        // An ordinary start, never `startAssistantActivity`: that one puts the
        // activity in the assistant's own kind of task, where singleTask finds
        // no Mytube and makes a second MainActivity beside the stopped one.
        // Measured on the household's Chromecast from its home screen: the
        // stopped one took the press, listened and spoke, and the one in front
        // showed no overlay, every time.
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_LISTEN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        // The app draws the listening; the session has nothing of its own to show.
        hide()
    }

    companion object {
        const val ACTION_LISTEN = "com.mytube.app.LISTEN"
    }
}

/** An assistant must name a recogniser; the app records and the gateway listens. */
class AssistantRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {}
    override fun onCancel(listener: Callback?) {}
    override fun onStopListening(listener: Callback?) {}
}
