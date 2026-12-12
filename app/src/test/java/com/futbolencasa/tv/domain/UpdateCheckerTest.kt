package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.GitHubRelease
import com.futbolencasa.tv.domain.model.ReleaseAsset
import com.futbolencasa.tv.domain.model.SemanticVersion
import com.futbolencasa.tv.domain.model.UpdateCheckOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun parsesAndComparesSemanticVersionsStrictly() {
        assertEquals(SemanticVersion(0, 9, 0), UpdateChecker.parseVersion("v0.9.0"))
        assertEquals(SemanticVersion(0, 10, 2), UpdateChecker.parseVersion("0.10.2"))
        assertTrue(SemanticVersion(0, 9, 0) < SemanticVersion(0, 10, 0))
        assertTrue(SemanticVersion(0, 10, 0) < SemanticVersion(1, 0, 0))

        listOf(null, "", "   ", "v1.2", "0.9.0-beta.1", "v0.9.0+build", "abc").forEach { invalid ->
            assertNull("Debe rechazar versión inválida: $invalid", UpdateChecker.parseVersion(invalid))
        }
    }

    @Test
    fun allowsOnlyOfficialHttpsGitHubUrls() {
        val allowed = listOf(
            "https://api.github.com/repos/ar1amrc/futbol-libre-app/releases/latest",
            "https://github.com/ar1amrc/futbol-libre-app/releases/download/v0.9.0/app.apk",
            "https://objects.githubusercontent.com/github-production-release-asset-123/file.apk",
            "https://release-assets.githubusercontent.com/123/file.apk",
            "https://raw.githubusercontent.com/ar1amrc/futbol-libre-app/main/CHANGELOG.md"
        )
        allowed.forEach { url ->
            assertTrue("Debe permitir: $url", UpdateChecker.isAllowedGitHubUrl(url))
        }

        val blocked = listOf(
            null,
            "",
            "http://github.com/ar1amrc/futbol-libre-app",
            "https://evil.com/app.apk",
            "https://github.com.evil.com/app.apk",
            "https://ar1amrc.github.io/app.apk",
            "javascript:alert(1)"
        )
        blocked.forEach { url ->
            assertFalse("Debe bloquear: $url", UpdateChecker.isAllowedGitHubUrl(url))
        }
    }

    @Test
    fun evaluateReleaseRejectsDraftsPrereleasesAndMissingSafeApk() {
        val validAssets = listOf(
            ReleaseAsset(
                name = "futbol-en-casa-v0.9.0.apk",
                downloadUrl = "https://github.com/ar1amrc/futbol-libre-app/releases/download/v0.9.0/futbol-en-casa-v0.9.0.apk",
                sizeBytes = 4_700_000L
            )
        )

        val draft = GitHubRelease("v0.9.0", "0.9.0", "Notas", isDraft = true, isPrerelease = false, assets = validAssets)
        assertEquals(
            UpdateCheckOutcome.InvalidRelease,
            UpdateChecker.evaluateRelease("0.8.0", draft, skippedVersionRaw = null, isManualCheck = false)
        )

        val prerelease = draft.copy(isDraft = false, isPrerelease = true)
        assertEquals(
            UpdateCheckOutcome.InvalidRelease,
            UpdateChecker.evaluateRelease("0.8.0", prerelease, skippedVersionRaw = null, isManualCheck = true)
        )

        val insecureApk = GitHubRelease(
            tagName = "v0.9.0",
            name = "0.9.0",
            body = "Notas",
            isDraft = false,
            isPrerelease = false,
            assets = listOf(ReleaseAsset("app.apk", "https://attacker.example/app.apk", 100L))
        )
        assertEquals(
            UpdateCheckOutcome.InvalidRelease,
            UpdateChecker.evaluateRelease("0.8.0", insecureApk, skippedVersionRaw = null, isManualCheck = true)
        )
    }

    @Test
    fun evaluateReleaseHandlesUpToDateAndPreferredApkAndSkippedLogic() {
        val release = GitHubRelease(
            tagName = "v0.9.0",
            name = "Fútbol en Casa v0.9.0",
            body = "### Añadido\n- `Auto-actualización`\n- Soporte `SHA-256`",
            isDraft = false,
            isPrerelease = false,
            assets = listOf(
                ReleaseAsset(
                    name = "SHA256SUMS.txt",
                    downloadUrl = "https://github.com/ar1amrc/futbol-libre-app/releases/download/v0.9.0/SHA256SUMS.txt",
                    sizeBytes = 92L
                ),
                ReleaseAsset(
                    name = "futbol-en-casa-v0.9.0.apk",
                    downloadUrl = "https://github.com/ar1amrc/futbol-libre-app/releases/download/v0.9.0/futbol-en-casa-v0.9.0.apk",
                    sizeBytes = 4_800_000L
                )
            )
        )

        val upToDate = UpdateChecker.evaluateRelease("0.9.0", release, skippedVersionRaw = null, isManualCheck = true)
        assertTrue(upToDate is UpdateCheckOutcome.UpToDate)

        val ignoredAuto = UpdateChecker.evaluateRelease("0.8.0", release, skippedVersionRaw = "0.9.0", isManualCheck = false)
        assertTrue(ignoredAuto is UpdateCheckOutcome.Ignored)

        val manualOverridesSkip = UpdateChecker.evaluateRelease("0.8.0", release, skippedVersionRaw = "0.9.0", isManualCheck = true)
        assertTrue(manualOverridesSkip is UpdateCheckOutcome.UpdateAvailable)
        val available = (manualOverridesSkip as UpdateCheckOutcome.UpdateAvailable).update
        assertEquals("futbol-en-casa-v0.9.0.apk", available.apkName)
        assertTrue(available.checksumsUrl != null)
        assertTrue(available.releaseNotesSummary.contains("Auto-actualización"))

        val newerRelease = release.copy(
            tagName = "v0.10.0",
            assets = listOf(
                ReleaseAsset(
                    name = "futbol-en-casa-v0.10.0.apk",
                    downloadUrl = "https://github.com/ar1amrc/futbol-libre-app/releases/download/v0.10.0/futbol-en-casa-v0.10.0.apk",
                    sizeBytes = 4_900_000L
                )
            )
        )
        val newerOverridesOldSkip = UpdateChecker.evaluateRelease("0.8.0", newerRelease, skippedVersionRaw = "0.9.0", isManualCheck = false)
        assertTrue(newerOverridesOldSkip is UpdateCheckOutcome.UpdateAvailable)
    }

    @Test
    fun parsesAndVerifiesSha256Checksums() {
        val validHex = "7423982f2e93d234a922aeaca3324c869d7a2041ce0148a2a413b82e23355729"
        val sums = """
            corrupt line
            deadbeef  otro.apk
            $validHex  futbol-en-casa-v0.9.0.apk
        """.trimIndent()

        val parsed = UpdateChecker.parseExpectedSha256(sums, "futbol-en-casa-v0.9.0.apk")
        assertEquals(validHex, parsed)
        assertNull(UpdateChecker.parseExpectedSha256(sums, "inexistente.apk"))

        assertTrue(UpdateChecker.verifySha256(validHex, validHex.uppercase()))
        assertFalse(UpdateChecker.verifySha256(validHex, "0".repeat(64)))
        assertFalse(UpdateChecker.verifySha256("short", "short"))
    }

    @Test
    fun summarizesLongNotesAndProtectsFullscreenAndOverlaysFromAutoPrompt() {
        val longBody = (1..20).joinToString("\n") { "- Mejora número $it en la aplicación para Fire TV" }
        val summary = UpdateChecker.summarizeNotes(longBody, maxLines = 4, maxChars = 120)
        assertTrue(summary.length <= 120)
        assertTrue(summary.endsWith("…"))

        assertTrue(
            UpdateChecker.shouldShowAutoPrompt(
                isFullscreenVideo = false,
                isMenuOpen = false,
                isErrorVisible = false,
                isSettingsOpen = false,
                isDismissedThisSession = false
            )
        )
        assertFalse(UpdateChecker.shouldShowAutoPrompt(true, false, false, false, false))
        assertFalse(UpdateChecker.shouldShowAutoPrompt(false, true, false, false, false))
        assertTrue(UpdateChecker.shouldShowAutoPrompt(false, false, true, false, false))
        assertFalse(UpdateChecker.shouldShowAutoPrompt(false, false, false, true, false))
        assertFalse(UpdateChecker.shouldShowAutoPrompt(false, false, false, false, true))
    }

    @Test
    fun parsesReleaseTagFromOfficialGitHubRedirectUrlAndRejectsUnsafeUrls() {
        assertEquals(
            "v1.4.0",
            UpdateChecker.parseReleaseTagFromRedirectUrl(
                "https://github.com/ar1amrc/futbol-libre-app/releases/tag/v1.4.0"
            )
        )
        assertEquals(
            "v1.4.0",
            UpdateChecker.parseReleaseTagFromRedirectUrl(
                "https://github.com/ar1amrc/futbol-libre-app/releases/tag/v1.4.0/?foo=1#top"
            )
        )

        listOf(
            null,
            "",
            "   ",
            "http://github.com/ar1amrc/futbol-libre-app/releases/tag/v1.4.0",
            "https://evil.com/ar1amrc/futbol-libre-app/releases/tag/v1.4.0",
            "https://github.com/ar1amrc/futbol-libre-app/releases/latest",
            "https://github.com/ar1amrc/futbol-libre-app/releases/tag/v1.4.0-beta.1",
            "https://github.com/ar1amrc/futbol-libre-app/releases/tag/latest",
            "https://github.com/ar1amrc/futbol-libre-app/releases/tag/v1.4.0/extra"
        ).forEach { invalid ->
            assertNull(
                "Debe rechazar redirección inválida: $invalid",
                UpdateChecker.parseReleaseTagFromRedirectUrl(invalid)
            )
        }
    }

    @Test
    fun buildsFallbackReleaseWithOfficialDeterministicAssetUrls() {
        val release = UpdateChecker.buildFallbackRelease("v1.4.0")
        assertTrue(release != null)
        release!!
        assertFalse(release.isDraft)
        assertFalse(release.isPrerelease)

        val outcome = UpdateChecker.evaluateRelease(
            currentVersionRaw = "1.3.0",
            release = release,
            skippedVersionRaw = null,
            isManualCheck = false
        )
        assertTrue(outcome is UpdateCheckOutcome.UpdateAvailable)
        val update = (outcome as UpdateCheckOutcome.UpdateAvailable).update
        assertEquals("futbol-en-casa-v1.4.0.apk", update.apkName)
        assertEquals(
            "https://github.com/ar1amrc/futbol-libre-app/releases/download/v1.4.0/futbol-en-casa-v1.4.0.apk",
            update.apkUrl
        )
        assertEquals(
            "https://github.com/ar1amrc/futbol-libre-app/releases/download/v1.4.0/SHA256SUMS.txt",
            update.checksumsUrl
        )

        assertNull(UpdateChecker.buildFallbackRelease("beta"))
        assertNull(UpdateChecker.buildFallbackRelease("v1.4.0", "https://evil.com/repo"))
    }
}
