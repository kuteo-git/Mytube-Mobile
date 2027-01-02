package com.mytube.app.data

import com.mytube.app.data.remote.dto.AppReleaseDto
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.InstallFile
import com.mytube.app.domain.model.ReleaseNotes
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** What `tools/release-manifest.py` writes, read as the app reads it. */
class AppUpdateMappingTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun read(body: String) = json.decodeFromString<AppReleaseDto>(body).toDomain()

    private val whole = """
        {"version":"0.3.36","versionCode":75,
         "notes":{"en":"Updates itself.","vi":"Tự cập nhật."},
         "android":{"url":"https://x/Mytube-0.3.36.apk","sha256":"AB12","size":59305288,
           "profiles":[
             {"minApi":28,"maxApi":30,"url":"https://x/p28.dm","sha256":"01","size":14},
             {"minApi":31,"maxApi":2147483647,"url":"https://x/p31.dm","sha256":"02","size":15}]},
         "ios":{"source":"https://x/altstore.json","ipa":"https://x/Mytube-0.3.36.ipa"}}
    """

    @Test
    fun aReleaseIsReadWhole() {
        val release = read(whole)
        assertEquals("0.3.36", release.version)
        assertEquals(75, release.code)
        assertEquals(ReleaseNotes(english = "Updates itself.", vietnamese = "Tự cập nhật."), release.notes)
        assertEquals(InstallFile("https://x/Mytube-0.3.36.apk", "ab12", 59305288), release.apk)
        assertEquals("https://x/altstore.json", release.iosSource)
        assertEquals("https://x/Mytube-0.3.36.ipa", release.ipa)
    }

    @Test
    fun aDeviceTakesTheProfileOfItsOwnAndroid() {
        val release = read(whole)
        assertEquals("https://x/p28.dm", release.profileFor(30)?.url)
        assertEquals("https://x/p31.dm", release.profileFor(31)?.url)
        assertNull(release.profileFor(27))
    }

    @Test
    fun aReleaseWithoutNotesOrProfilesIsStillARelease() {
        val release = read("""{"version":"1","versionCode":2,"android":{"url":"u","sha256":"s","size":1}}""")
        assertEquals(ReleaseNotes("", ""), release.notes)
        assertNull(release.profileFor(34))
        assertEquals("", release.ipa)
    }

    @Test
    fun anAnswerWithNoVersionIsNotARelease() {
        assertFailsWith<IllegalArgumentException> { read("""{"notes":{"en":"x"}}""") }
    }
}
