package com.futbolencasa.tv.domain

import java.util.Locale

data class DeviceCompatibilityProfile(
    val isFireTv: Boolean,
    val requiresTransparentWebView: Boolean,
    val requiresFullscreenSurfaceAlignment: Boolean,
    val useOpaqueFullscreenBackdrop: Boolean
)

object DevicePlatformPolicy {

    fun resolve(
        manufacturer: String?,
        model: String?,
        product: String? = null
    ): DeviceCompatibilityProfile {
        val mfg = manufacturer.orEmpty().trim().lowercase(Locale.ROOT)
        val mdl = model.orEmpty().trim().lowercase(Locale.ROOT)
        val prd = product.orEmpty().trim().lowercase(Locale.ROOT)

        val isFireTv = mfg.contains("amazon") ||
            mdl.startsWith("aft") ||
            prd.startsWith("aft") ||
            mdl.contains("firetv") ||
            mdl.contains("fire tv") ||
            prd.contains("firetv") ||
            prd.contains("fire tv")

        return if (isFireTv) {
            DeviceCompatibilityProfile(
                isFireTv = true,
                requiresTransparentWebView = true,
                requiresFullscreenSurfaceAlignment = true,
                useOpaqueFullscreenBackdrop = false
            )
        } else {
            DeviceCompatibilityProfile(
                isFireTv = false,
                requiresTransparentWebView = false,
                requiresFullscreenSurfaceAlignment = false,
                useOpaqueFullscreenBackdrop = true
            )
        }
    }
}
