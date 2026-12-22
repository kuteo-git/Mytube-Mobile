package com.mytube.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The manifest's promises that no type can hold.
 *
 * # Why this exists
 *
 * Measured on the household's Chromecast: Home, then the app's tile again, and
 * the task held **two** `MainActivity`s. The launcher's intent did not match the
 * one the task was started with, so Android stacked a second activity on the
 * first — and each activity composes its own player, with its own pair of
 * narration speakers listening to the one shared video. Pressing play started
 * both: two voices reading the same line, and switching narration off silenced
 * only the new one. Reported exactly that way.
 *
 * This app is one activity holding one sitting. A second instance is never
 * right, so the manifest says so and this says the manifest does.
 */
class ManifestGuardTest {

    @Test
    fun theOnlyActivityIsASingleInstance() {
        val manifest = File("src/androidMain/AndroidManifest.xml").readText()
        val activity = Regex("""<activity\b[^>]*android:name="\.MainActivity"[^>]*>""")
            .find(manifest)?.value.orEmpty()
        assertTrue(
            activity.contains("""android:launchMode="singleTask""""),
            "MainActivity must declare android:launchMode=\"singleTask\" — a second instance " +
                "is a second player and a second narrator over the same video:\n$activity",
        )
    }
    /**
     * Measured on the household's Xiaomi TV (Android 11, `ro.config.low_ram`,
     * 2026-12-22): a low-RAM device ignores voice interaction services, so
     * `add-role-holder ASSISTANT` refused Mytube ("missing service and missing
     * activity") and the remote's microphone stayed Google's. There, only an
     * activity answering `ACTION_ASSIST` qualifies, and it must be the one
     * activity, or the press would open a second player.
     */
    @Test
    fun theOneActivityAnswersTheAssistIntent() {
        val manifest = File("src/androidMain/AndroidManifest.xml").readText()
        val activity = Regex("""<activity\b[^>]*android:name="\.MainActivity".*?</activity>""", RegexOption.DOT_MATCHES_ALL)
            .find(manifest)?.value.orEmpty()
        assertTrue(
            """<action android:name="android.intent.action.ASSIST" />""" in activity &&
                """<category android:name="android.intent.category.DEFAULT" />""" in activity,
            "MainActivity must answer android.intent.action.ASSIST (category DEFAULT): a low-RAM " +
                "television qualifies an assistant only by that activity:\n$activity",
        )
    }

    /**
     * Measured on the Chromecast (2026-12-21): `startAssistantActivity` puts
     * the activity in the assistant's own kind of task, where singleTask finds
     * no Mytube, and the remote's microphone pressed from the TV's home screen
     * made a second MainActivity beside the stopped one. The stopped one took
     * the press, listened and spoke; the one in front showed no overlay, 4 of
     * 4 times. The session starts the activity as any app does.
     */
    @Test
    fun theAssistantOpensTheOneActivityItself() {
        val session = File("src/androidMain/kotlin/com/mytube/app/voice/AssistantServices.kt").readLines()
            .filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") }
        assertTrue(
            session.none { "startAssistantActivity(" in it },
            "AssistantSession must not use startAssistantActivity: it makes a second MainActivity",
        )
    }
}
