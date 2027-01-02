package com.mytube.app.update

import com.mytube.app.domain.model.AppRelease
import com.mytube.app.domain.model.AppVersion
import com.mytube.app.domain.update.AppUpdater
import com.mytube.app.domain.update.UpdateFailure
import com.mytube.app.domain.update.UpdateStep
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Foundation.NSBundle
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * iOS lets no app install another, itself included: this opens the release in
 * AltStore, which signs and installs it, and the IPA's own address when no
 * AltStore answers.
 */
class IosAppUpdater : AppUpdater {

    override val current = AppVersion(
        name = bundled("CFBundleShortVersionString"),
        code = bundled("CFBundleVersion").toIntOrNull() ?: 0,
    )

    override val installsItself = false

    private val _step = MutableStateFlow<UpdateStep>(UpdateStep.Idle)
    override val step: StateFlow<UpdateStep> = _step.asStateFlow()

    override fun start(release: AppRelease) {
        _step.value = UpdateStep.Idle
        open("altstore://source?url=${release.iosSource.encodeURLParameter()}") { opened ->
            if (!opened) open(release.ipa) { if (!it) _step.value = UpdateStep.Failed(UpdateFailure.NothingOpened) }
        }
    }

    override fun returned() = Unit

    private fun open(address: String, opened: (Boolean) -> Unit) {
        val url = NSURL.URLWithString(address) ?: return opened(false)
        UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), opened)
    }
}

private fun bundled(key: String): String = NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String ?: ""
