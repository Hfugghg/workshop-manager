package app.workshopmanager.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class UpdateCheckerTest {
    private val releaseJson = """
        {
          "tag_name": "v0.2.0",
          "name": "Workshop Manager 0.2.0",
          "body": "## What's Changed\n* Fix things",
          "html_url": "https://github.com/Hfugghg/workshop-manager/releases/tag/v0.2.0",
          "draft": false,
          "prerelease": false,
          "assets": [
            {"name": "WorkshopManager-0.2.0.apk", "browser_download_url": "https://example.com/workshop-0.2.0.apk"},
            {"name": "WorkshopManager-0.2.0-setup.exe", "browser_download_url": "https://example.com/workshop-0.2.0-setup.exe"},
            {"name": "WorkshopManager-0.2.0-windows-x64-portable.zip", "browser_download_url": "https://example.com/portable.zip"}
          ]
        }
    """.trimIndent()

    @Test
    fun picksTheAssetForEachPlatform() {
        val android = UpdateChecker.parseRelease(releaseJson, "0.1.0", UpdateTarget.ANDROID)
        assertNotNull(android)
        assertEquals("0.2.0", android.version)
        assertEquals("Workshop Manager 0.2.0", android.title)
        assertEquals("## What's Changed\n* Fix things", android.notes)
        assertEquals("https://example.com/workshop-0.2.0.apk", android.downloadUrl)
        assertEquals("WorkshopManager-0.2.0.apk", android.assetName)

        val windows = UpdateChecker.parseRelease(releaseJson, "0.1.0", UpdateTarget.WINDOWS)
        assertEquals("https://example.com/workshop-0.2.0-setup.exe", windows?.downloadUrl)

        // No Linux package is published yet, so only the release page is available.
        val linux = UpdateChecker.parseRelease(releaseJson, "0.1.0", UpdateTarget.LINUX)
        assertNull(linux?.assetUrl)
        assertEquals("https://github.com/Hfugghg/workshop-manager/releases/tag/v0.2.0", linux?.downloadUrl)
    }

    @Test
    fun ignoresCurrentOlderAndPrereleaseVersions() {
        assertNull(UpdateChecker.parseRelease(releaseJson, "0.2.0", UpdateTarget.ANDROID))
        assertNull(UpdateChecker.parseRelease(releaseJson, "0.3.0", UpdateTarget.ANDROID))
        val pre = releaseJson.replace("\"prerelease\": false", "\"prerelease\": true")
        assertNull(UpdateChecker.parseRelease(pre, "0.1.0", UpdateTarget.ANDROID))
        assertNull(UpdateChecker.parseRelease("not json", "0.1.0", UpdateTarget.ANDROID))
    }

    @Test
    fun fallsBackToTagAndReleasePageWhenFieldsAreMissing() {
        val minimal = """{"tag_name":"v1.0.0","html_url":"https://example.com/release","assets":[]}"""
        val update = UpdateChecker.parseRelease(minimal, "0.9.0", UpdateTarget.WINDOWS)
        assertNotNull(update)
        assertEquals("v1.0.0", update.title)
        assertEquals("", update.notes)
        assertNull(update.assetUrl)
        assertEquals("https://example.com/release", update.downloadUrl)
    }

    @Test
    fun assetForTheNewVersionWinsOverOtherMatchedAssets() {
        val assets = listOf(
            "WorkshopManager-0.1.0.apk" to "https://example.com/old.apk",
            "WorkshopManager-0.2.0.apk" to "https://example.com/new.apk",
        )
        assertEquals(
            "WorkshopManager-0.2.0.apk" to "https://example.com/new.apk",
            UpdateChecker.selectAsset(assets, "0.2.0", UpdateTarget.ANDROID),
        )
    }
}
