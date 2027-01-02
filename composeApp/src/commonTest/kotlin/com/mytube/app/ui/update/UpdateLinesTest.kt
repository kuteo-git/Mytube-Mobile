package com.mytube.app.ui.update

import com.mytube.app.domain.model.AppVersion
import com.mytube.app.domain.update.UpdateFailure
import com.mytube.app.domain.update.UpdateStep
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateLinesTest {

    private val upToDate = AppUpdateState(AppVersion("0.3.35", 74), installsItself = true)
    private val offered = upToDate.copy(release = release(75, "0.3.36"))

    @Test
    fun theSettingsRowSaysTheVersionOrTheOneWaiting() {
        assertEquals("Version 0.3.35", updateRowLine(upToDate, EnglishStrings))
        assertEquals("Version 0.3.36 is ready", updateRowLine(offered, EnglishStrings))
        assertEquals("Đã có bản 0.3.36", updateRowLine(offered, VietnameseStrings))
    }

    @Test
    fun aDownloadSaysHowFarItIsAndNeverPastTheEnd() {
        assertEquals(0.5f, downloadFraction(UpdateStep.Downloading(5, 10)))
        assertEquals(1f, downloadFraction(UpdateStep.Downloading(12, 10)))
        assertEquals(0f, downloadFraction(UpdateStep.Downloading(12, 0)))
        assertEquals("Downloading… 50%", updateStatusLine(offered.copy(step = UpdateStep.Downloading(5, 10)), EnglishStrings))
    }

    @Test
    fun aRefusalSaysAndroidsOwnReasonWhenItGaveOne() {
        val said = updateStatusLine(offered.copy(step = UpdateStep.Failed(UpdateFailure.Refused("no space"))), EnglishStrings)
        assertTrue("no space" in said, said)
        val silent = updateStatusLine(offered.copy(step = UpdateStep.Failed(UpdateFailure.Refused(""))), EnglishStrings)
        assertFalse(silent.trimEnd().endsWith(":"), silent)
    }

    @Test
    fun aFailedCheckIsSaidOnlyWhenNothingIsOffered() {
        assertEquals(EnglishStrings.updateCheckFailed, updateStatusLine(upToDate.copy(checkFailed = true), EnglishStrings))
        assertEquals(EnglishStrings.updateReady("0.3.36"), updateStatusLine(offered.copy(checkFailed = true), EnglishStrings))
    }

    @Test
    fun theAlertWaitsForAVideoAndIsNeverOnATelevision() {
        val news = offered.copy(announces = true)
        assertTrue(asksToUpdate(news, television = false, watching = false))
        assertFalse(asksToUpdate(news, television = false, watching = true))
        assertFalse(asksToUpdate(news, television = true, watching = false))
        assertFalse(asksToUpdate(offered, television = false, watching = false))
    }
}
