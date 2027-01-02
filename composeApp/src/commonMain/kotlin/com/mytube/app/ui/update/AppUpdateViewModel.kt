package com.mytube.app.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytube.app.domain.model.AppRelease
import com.mytube.app.domain.model.AppVersion
import com.mytube.app.domain.repository.AppUpdateRepository
import com.mytube.app.domain.update.AppUpdater
import com.mytube.app.domain.update.UpdateStep
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppUpdateState(
    val current: AppVersion,
    /** False on an iPhone: [AppUpdater.installsItself]. */
    val installsItself: Boolean,
    /** The release to update to; null while this device has the newest, as far as is known. */
    val release: AppRelease? = null,
    val checking: Boolean = false,
    /** GitHub did not answer the last check. */
    val checkFailed: Boolean = false,
    /** Nobody has answered [release] on this device yet. */
    val announces: Boolean = false,
    val step: UpdateStep = UpdateStep.Idle,
)

/** This app's own updates: looked for while it is open, installed when somebody says so. */
class AppUpdateViewModel(
    private val updates: AppUpdateRepository,
    private val updater: AppUpdater,
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : ViewModel() {

    private val _state = MutableStateFlow(AppUpdateState(updater.current, updater.installsItself))
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private var checkedAt: Long? = null

    init {
        viewModelScope.launch { updater.step.collect { step -> _state.update { it.copy(step = step) } } }
    }

    /** Looks now and every half hour, for as long as it is collected: while the app is on the screen. */
    suspend fun checkWhileOpen(): Nothing {
        updater.returned()
        while (true) {
            val wait = checkedAt?.let { it + CHECK_EVERY_MILLIS - nowMillis() } ?: 0L
            if (wait > 0) delay(wait)
            check()
        }
    }

    fun checkNow() {
        if (!_state.value.checking) viewModelScope.launch { check() }
    }

    suspend fun check() {
        checkedAt = nowMillis()
        _state.update { it.copy(checking = true) }
        try {
            val newest = updates.latest().takeIf { it.code > updater.current.code }
            val announces = newest != null && newest.code > updates.answeredCode()
            _state.update { it.copy(release = newest, announces = announces, checkFailed = false) }
        } catch (e: CancellationException) {
            // Left half way: asked again when the app is back.
            checkedAt = null
            throw e
        } catch (_: Throwable) {
            _state.update { it.copy(checkFailed = true) }
        } finally {
            _state.update { it.copy(checking = false) }
        }
    }

    fun update() {
        val release = _state.value.release ?: return
        answered(release)
        when (_state.value.step) {
            is UpdateStep.Downloading, UpdateStep.Installing -> return
            else -> updater.start(release)
        }
    }

    fun later() {
        _state.value.release?.let(::answered)
    }

    private fun answered(release: AppRelease) {
        _state.update { it.copy(announces = false) }
        viewModelScope.launch { updates.setAnsweredCode(release.code) }
    }

    private companion object {
        const val CHECK_EVERY_MILLIS = 30 * 60_000L
    }
}
