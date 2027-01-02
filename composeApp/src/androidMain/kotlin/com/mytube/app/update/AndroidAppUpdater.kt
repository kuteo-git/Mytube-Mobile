package com.mytube.app.update

import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.mytube.app.domain.model.AppRelease
import com.mytube.app.domain.model.AppVersion
import com.mytube.app.domain.model.InstallFile
import com.mytube.app.domain.update.AppUpdater
import com.mytube.app.domain.update.UpdateFailure
import com.mytube.app.domain.update.UpdateStep
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Downloads a release's APK, checks it against the SHA-256 the release names,
 * and installs it over this app through a [PackageInstaller] session, as
 * ps5upload does. Android checks the signing key itself.
 *
 * The release's compile profile goes in the same session, so the app is
 * compiled as it is installed: a sideloaded APK alone runs interpreted until
 * the device's nightly maintenance (`tools/tv-install.sh`).
 *
 * One for the process ([com.mytube.app.MytubeApp]), so a download outlives the
 * page it was started from.
 */
class AndroidAppUpdater(private val context: Context) : AppUpdater {

    override val current: AppVersion = context.packageManager.getPackageInfo(context.packageName, 0).let {
        @Suppress("DEPRECATION") // longVersionCode is API 28; this app's codes are small.
        AppVersion(it.versionName.orEmpty(), it.versionCode)
    }

    override val installsItself = true

    private val _step = MutableStateFlow<UpdateStep>(UpdateStep.Idle)
    override val step: StateFlow<UpdateStep> = _step.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val folder = File(context.cacheDir, "updates")
    private var work: Job? = null

    /** The install waited for; 0 in the version just installed, which waits for none. */
    @Volatile private var session = 0

    /** What to go on with once the setting that allows installing is on. */
    private var awaitingPermission: AppRelease? = null

    init {
        // What this version was installed from.
        scope.launch { folder.listFiles()?.filter { it.name.startsWith("${current.code}-") }?.forEach(File::delete) }
    }

    override fun start(release: AppRelease) {
        if (work?.isActive == true) return
        if (!context.packageManager.canRequestPackageInstalls()) return askPermission(release)
        _step.value = UpdateStep.Downloading(0, release.apk.bytes)
        work = scope.launch {
            // What comes after is the system's answer, through [InstallResult].
            try {
                install(release)
            } catch (e: Exception) {
                Log.w(TAG, e)
                _step.value = UpdateStep.Failed(
                    when {
                        e is DamagedDownload -> UpdateFailure.Damaged
                        _step.value is UpdateStep.Downloading -> UpdateFailure.Download
                        // PackageInstaller's own refusals.
                        else -> UpdateFailure.Refused(e.message.orEmpty())
                    },
                )
            }
        }
    }

    override fun returned() {
        val release = awaitingPermission ?: return
        awaitingPermission = null
        if (context.packageManager.canRequestPackageInstalls()) start(release) else _step.value = UpdateStep.Idle
    }

    private fun askPermission(release: AppRelease) {
        awaitingPermission = release
        _step.value = UpdateStep.NeedsPermission
        val setting = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(setting)
        } catch (e: RuntimeException) {
            // A television may have no such page.
            awaitingPermission = null
            _step.value = UpdateStep.Failed(UpdateFailure.Refused(e.message.orEmpty()))
        }
    }

    private fun install(release: AppRelease) {
        folder.mkdirs()
        folder.listFiles()?.filterNot { it.name.startsWith("${release.code}-") }?.forEach(File::delete)
        val apk = File(folder, "${release.code}-base.apk")
        fetch(release.apk, apk) { _step.value = UpdateStep.Downloading(it, release.apk.bytes) }
        // Without it the app installs all the same, only slower until tonight.
        val profile = release.profileFor(Build.VERSION.SDK_INT)?.let { file ->
            try {
                File(folder, "${release.code}-base.dm").also { fetch(file, it) {} }
            } catch (e: IOException) {
                Log.w(TAG, e)
                null
            }
        }
        _step.value = UpdateStep.Installing
        commit(apk, profile)
    }

    /** [into] holds [file] whole and checked when this returns; a part left by an earlier try is carried on. */
    private fun fetch(file: InstallFile, into: File, received: (Long) -> Unit) {
        if (into.isFile && into.sha256() == file.sha256) return
        val part = File(into.path + ".part")
        if (part.length() >= file.bytes) part.delete()
        val connection = URL(file.url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MILLIS
        connection.readTimeout = TIMEOUT_MILLIS
        try {
            if (part.length() > 0) connection.setRequestProperty("Range", "bytes=${part.length()}-")
            val carriesOn = when (connection.responseCode) {
                HttpURLConnection.HTTP_PARTIAL -> true
                HttpURLConnection.HTTP_OK -> false
                else -> throw IOException("${file.url} answered ${connection.responseCode}")
            }
            var at = if (carriesOn) part.length() else 0L
            java.io.FileOutputStream(part, carriesOn).use { out ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(BUFFER)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        at += read
                        received(at)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        if (part.length() < file.bytes) throw IOException("${file.url} stopped at ${part.length()} of ${file.bytes}")
        if (part.sha256() != file.sha256) {
            part.delete()
            throw DamagedDownload(file.url)
        }
        if (!part.renameTo(into)) throw IOException("could not keep $into")
    }

    private fun commit(apk: File, profile: File?) {
        val installer = context.packageManager.packageInstaller
        // One left without an answer, at Android's own question.
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            // Update was pressed here: from Android 12 an app that updates
            // itself need not be asked about again. Android may ask all the same.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        session = id
        try {
            installer.openSession(id).use { session ->
                session.write("base.apk", apk)
                if (profile != null) session.write("base.dm", profile)
                // Mutable: the installer writes its answer into the intent.
                val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val answer = PendingIntent.getBroadcast(
                    context, id, Intent(context, InstallResult::class.java).putExtra(REOPENS, isInFront()), PendingIntent.FLAG_UPDATE_CURRENT or mutable,
                )
                session.commit(answer.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    private fun PackageInstaller.Session.write(name: String, file: File) =
        openWrite(name, 0, file.length()).use { out ->
            file.inputStream().use { it.copyTo(out, BUFFER) }
            fsync(out)
        }

    private fun isInFront(): Boolean = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        .importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

    /** What the system said of the session, from [InstallResult]. */
    internal fun answered(answer: Intent) {
        // An abandoned session answers too, late.
        if (session != 0 && answer.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0) != session) return
        when (val status = answer.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") // The typed one is API 33.
                val question = answer.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                _step.value = UpdateStep.Confirming
                question?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let(context::startActivity)
            }
            // Heard by the new version: Android closed the old one. It opens
            // again if it was in front, never over what somebody went on to,
            // and where Android lets it: on a device whose key filter it is
            // (RemoteMicrophoneKeys). The Chromecast refuses without a word.
            PackageInstaller.STATUS_SUCCESS -> if (answer.getBooleanExtra(REOPENS, false)) {
                context.packageManager.getLaunchIntentForPackage(context.packageName)?.let(context::startActivity)
            }
            // Somebody said no to Android's question.
            PackageInstaller.STATUS_FAILURE_ABORTED -> _step.value = UpdateStep.Idle
            else -> {
                val reason = answer.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Log.w(TAG, "refused with $status: $reason")
                _step.value = UpdateStep.Failed(UpdateFailure.Refused(reason))
            }
        }
    }

    private class DamagedDownload(url: String) : IOException("$url is not the file the release names")

    private companion object {
        const val TAG = "AppUpdater"
        const val REOPENS = "com.mytube.app.update.REOPENS"
        const val TIMEOUT_MILLIS = 20_000
        const val BUFFER = 1 shl 16
    }
}

private fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(1 shl 16)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
