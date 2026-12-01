package com.futbolencasa.tv.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePlatformPolicyTest {

    @Test
    fun detectsFireTvDevicesPreservingTransparentSurfaceProfile() {
        val devices = listOf(
            Triple("Amazon", "AFTKA", "kara"),
            Triple("Amazon", "AFTS", "sloane"),
            Triple("AMAZON", "Fire TV Stick 4K", "mantis"),
            Triple("Generic", "AFTMM", null),
            Triple(null, "Custom", "FireTV Box")
        )

        devices.forEach { (manufacturer, model, product) ->
            val profile = DevicePlatformPolicy.resolve(manufacturer, model, product)
            assertTrue("Expected Fire TV for $manufacturer/$model/$product", profile.isFireTv)
            assertTrue(profile.requiresTransparentWebView)
            assertTrue(profile.requiresFullscreenSurfaceAlignment)
            assertFalse(profile.useOpaqueFullscreenBackdrop)
        }
    }

    @Test
    fun detectsAndroidTvGoogleTvAndGenericTvBoxesWithOpaqueBackdropProfile() {
        val devices = listOf(
            Triple("Google", "Chromecast", "sabrina"),
            Triple("NVIDIA", "SHIELD Android TV", "mdarcy"),
            Triple("Xiaomi", "MIBOX4", "oneday"),
            Triple("Sony", "BRAVIA 4K UR3", "BRAVIA_UR3"),
            Triple("TCL", "BeyondTV", "beyondtv"),
            Triple(null, null, null)
        )

        devices.forEach { (manufacturer, model, product) ->
            val profile = DevicePlatformPolicy.resolve(manufacturer, model, product)
            assertFalse("Expected non-Fire TV for $manufacturer/$model/$product", profile.isFireTv)
            assertFalse(profile.requiresTransparentWebView)
            assertFalse(profile.requiresFullscreenSurfaceAlignment)
            assertTrue(profile.useOpaqueFullscreenBackdrop)
        }
    }
}
