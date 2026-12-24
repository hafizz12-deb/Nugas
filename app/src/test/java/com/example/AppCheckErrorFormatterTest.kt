package com.example

import com.example.ai.formatAppCheckFailureMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCheckErrorFormatterTest {

    @Test
    fun releaseBuildAppCheckErrorDoesNotMentionDebugApkAndExposesSha256() {
        val sampleSha256 = "AA:BB:CC:DD:EE:FF"
        val formatted = formatAppCheckFailureMessage(
            isDebugBuild = false,
            rawError = "Firebase App Check token is invalid.",
            debugToken = null,
            signingSha256 = sampleSha256,
            diagnosticDetail = "Exchange token failed: 403 App attestation failed",
        )

        assertFalse(formatted.message.contains("APK debug", ignoreCase = true))
        assertTrue(formatted.message.contains("APK rilis"))
        assertTrue(formatted.message.contains("RELEASE_KEYSTORE_BASE64"))
        assertTrue(formatted.message.contains("Exchange token failed: 403 App attestation failed"))
        assertEquals(sampleSha256, formatted.copyValue)
        assertEquals("Salin SHA-256 APK", formatted.copyLabel)
    }

    @Test
    fun debugBuildAppCheckErrorRetainsDebugTokenCopyAction() {
        val formatted = formatAppCheckFailureMessage(
            isDebugBuild = true,
            rawError = "Firebase App Check token is invalid.",
            debugToken = "1234-5678-debug",
            signingSha256 = null,
            diagnosticDetail = null,
        )

        assertTrue(formatted.message.contains("Manage debug tokens"))
        assertEquals("1234-5678-debug", formatted.copyValue)
        assertEquals("Salin token debug", formatted.copyLabel)
    }
}
