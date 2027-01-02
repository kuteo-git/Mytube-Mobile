package com.mytube.app.domain.model

/** The version running on this device. [code] is what rises with every release. */
data class AppVersion(val name: String, val code: Int)

/** A file to install from, and what it must turn out to be. [sha256] is lowercase hex. */
data class InstallFile(val url: String, val sha256: String, val bytes: Long)

/** The release's ahead-of-time compile profile for Androids [minApi] to [maxApi]. */
data class InstallProfile(val minApi: Int, val maxApi: Int, val file: InstallFile)

/** What a release brings, in the app's two languages; either may be empty. */
data class ReleaseNotes(val english: String, val vietnamese: String)

/** The newest release of this app. */
data class AppRelease(
    val version: String,
    val code: Int,
    val notes: ReleaseNotes,
    val apk: InstallFile,
    val profiles: List<InstallProfile>,
    /** The AltStore source an iPhone updates from. */
    val iosSource: String,
    /** The IPA itself, for an iPhone whose AltStore does not open. */
    val ipa: String,
) {
    fun profileFor(api: Int): InstallFile? = profiles.firstOrNull { api in it.minApi..it.maxApi }?.file
}
