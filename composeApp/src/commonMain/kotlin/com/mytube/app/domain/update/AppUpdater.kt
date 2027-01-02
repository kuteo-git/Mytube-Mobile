package com.mytube.app.domain.update

import com.mytube.app.domain.model.AppRelease
import com.mytube.app.domain.model.AppVersion
import kotlinx.coroutines.flow.StateFlow

/** Where an update being installed is. */
sealed interface UpdateStep {
    data object Idle : UpdateStep

    /** Android's "install unknown apps" is off for this app; its setting was opened. */
    data object NeedsPermission : UpdateStep

    data class Downloading(val received: Long, val total: Long) : UpdateStep

    /** Handed to the system, which closes the app when it is done. */
    data object Installing : UpdateStep

    /** The system's own "Update?" is up, or was left without an answer. */
    data object Confirming : UpdateStep

    data class Failed(val why: UpdateFailure) : UpdateStep
}

sealed interface UpdateFailure {
    /** It did not arrive whole. */
    data object Download : UpdateFailure

    /** What arrived is not the file the release named. */
    data object Damaged : UpdateFailure

    /** The system would not install it; [reason] is its own words, empty when it gave none. */
    data class Refused(val reason: String) : UpdateFailure

    /** Nothing on this iPhone opened the release. */
    data object NothingOpened : UpdateFailure
}

/**
 * Puts a release on this device: Android downloads and installs it, an iPhone
 * can only open it in AltStore.
 */
interface AppUpdater {
    val current: AppVersion
    /** False on an iPhone, where AltStore installs it. */
    val installsItself: Boolean
    val step: StateFlow<UpdateStep>

    fun start(release: AppRelease)

    /** The app is in front again, perhaps back from the setting [start] opened. */
    fun returned()
}
