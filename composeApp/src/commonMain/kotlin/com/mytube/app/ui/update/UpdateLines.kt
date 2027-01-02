package com.mytube.app.ui.update

import com.mytube.app.domain.update.UpdateFailure
import com.mytube.app.domain.update.UpdateStep
import com.mytube.app.ui.i18n.Strings

/** The Update row's line in Settings. */
internal fun updateRowLine(state: AppUpdateState, strings: Strings): String =
    state.release?.let { strings.updateReady(it.version) } ?: strings.updateVersion(state.current.name)

/** What the Update page says is happening. */
internal fun updateStatusLine(state: AppUpdateState, strings: Strings): String = when (val step = state.step) {
    is UpdateStep.Downloading -> strings.updateDownloading((downloadFraction(step) * 100).toInt())
    UpdateStep.Installing -> strings.updateInstalling
    UpdateStep.Confirming -> strings.updateConfirm
    UpdateStep.NeedsPermission -> strings.updateNeedsPermission
    is UpdateStep.Failed -> when (val why = step.why) {
        UpdateFailure.Download -> strings.updateDownloadFailed
        UpdateFailure.Damaged -> strings.updateDamaged
        is UpdateFailure.Refused -> strings.updateRefused(why.reason)
        UpdateFailure.NothingOpened -> strings.updateNothingOpened
    }
    UpdateStep.Idle -> when {
        state.release != null -> strings.updateReady(state.release.version)
        state.checking -> strings.checkChecking
        state.checkFailed -> strings.updateCheckFailed
        else -> strings.updateNewest
    }
}

internal fun downloadFraction(step: UpdateStep.Downloading): Float =
    if (step.total <= 0) 0f else (step.received.toFloat() / step.total).coerceIn(0f, 1f)

/**
 * Whether the alert is up. Never over a video being watched, and never on a
 * television, which several people share: there a dot on Settings says it.
 */
internal fun asksToUpdate(state: AppUpdateState, television: Boolean, watching: Boolean): Boolean =
    state.announces && !television && !watching
