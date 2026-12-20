package com.cgpatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun `isNewerVersion compares semantic version strings accurately`() {
        assertTrue(AppUpdateChecker.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.1.0", "1.0.9"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.0", "1.9.9"))

        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0.0", "1.0.1"))
        assertFalse(AppUpdateChecker.isNewerVersion("invalid", "1.0.0"))
    }

    @Test
    fun `parseReleaseResponse extracts apk download url when newer version exists`() {
        val payload = """
            {
              "tag_name": "v1.0.1",
              "name": "CGPA Tracker & Planner v1.0.1",
              "body": "- Added GitHub update check on startup and Developer Info",
              "html_url": "https://github.com/Hadiuzzaman304/CGPA-Tracker-Planner/releases/tag/v1.0.1",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "CGPA-Tracker-Planner.apk",
                  "browser_download_url": "https://github.com/Hadiuzzaman304/CGPA-Tracker-Planner/releases/download/v1.0.1/CGPA-Tracker-Planner.apk"
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateChecker.parseReleaseResponse(payload, currentVersion = "1.0.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val info = (result as UpdateCheckResult.UpdateAvailable).info
        assertEquals("1.0.0", info.currentVersion)
        assertEquals("1.0.1", info.latestVersion)
        assertEquals("v1.0.1", info.tagName)
        assertEquals(
            "https://github.com/Hadiuzzaman304/CGPA-Tracker-Planner/releases/download/v1.0.1/CGPA-Tracker-Planner.apk",
            info.apkDownloadUrl
        )
    }

    @Test
    fun `parseReleaseResponse returns UpToDate when remote matches current version`() {
        val payload = """
            {
              "tag_name": "v1.0.1",
              "html_url": "https://github.com/Hadiuzzaman304/CGPA-Tracker-Planner/releases/tag/v1.0.1",
              "draft": false,
              "prerelease": false,
              "assets": []
            }
        """.trimIndent()

        val result = AppUpdateChecker.parseReleaseResponse(payload, currentVersion = "1.0.1")
        assertEquals(UpdateCheckResult.UpToDate("1.0.1"), result)
    }

    @Test
    fun `isDailyUpdateCheckDue enforces 24 hour cooldown`() {
        val now = 1_700_000_000_000L
        val twelveHoursAgo = now - (12L * 60L * 60L * 1000L)
        val oneDayAgo = now - AppUpdateChecker.DAILY_CHECK_INTERVAL_MS

        assertTrue(AppUpdateChecker.isDailyUpdateCheckDue(0L, now))
        assertFalse(AppUpdateChecker.isDailyUpdateCheckDue(twelveHoursAgo, now))
        assertTrue(AppUpdateChecker.isDailyUpdateCheckDue(oneDayAgo, now))
    }

    @Test
    fun `buildUpdateFileName sanitizes release tags safely`() {
        assertEquals("CGPA-Tracker-Planner-v1.0.2.apk", AppUpdateChecker.buildUpdateFileName("v1.0.2"))
        assertEquals("CGPA-Tracker-Planner-v1.0_beta.apk", AppUpdateChecker.buildUpdateFileName("v1.0/beta"))
        assertEquals("CGPA-Tracker-Planner-latest.apk", AppUpdateChecker.buildUpdateFileName("   "))
    }

    @Test
    fun `web fallback helpers extract release tag and apk url accurately`() {
        assertEquals(
            "v1.0.4",
            AppUpdateChecker.extractTagFromRedirectUrl(
                "https://github.com/Hadiuzzaman304/CGPA-Tracker-Planner/releases/tag/v1.0.4?ref=latest"
            )
        )
        assertEquals(
            null,
            AppUpdateChecker.extractTagFromRedirectUrl(
                "https://github.com/Hadiuzzaman304/CGPA-Tracker-Planner/releases"
            )
        )

        val html = """
            <a href="/Hadiuzzaman304/CGPA-Tracker-Planner/releases/download/v1.0.4/CGPA-Tracker-Planner.apk" rel="nofollow">
                CGPA-Tracker-Planner.apk
            </a>
        """.trimIndent()
        assertEquals(
            "https://github.com/Hadiuzzaman304/CGPA-Tracker-Planner/releases/download/v1.0.4/CGPA-Tracker-Planner.apk",
            AppUpdateChecker.extractApkUrlFromExpandedAssets(html)
        )
    }
}
