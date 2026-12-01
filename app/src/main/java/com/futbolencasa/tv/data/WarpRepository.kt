package com.futbolencasa.tv.data

import android.content.Context
import android.content.SharedPreferences
import com.futbolencasa.tv.domain.WarpConfigError
import com.futbolencasa.tv.domain.WarpConfigParseResult
import com.futbolencasa.tv.domain.WireGuardConfigCodec
import com.futbolencasa.tv.domain.model.WarpProfile
import com.futbolencasa.tv.domain.model.WarpProfileSource

class WarpRepository(context: Context) {

    private val prefs: SharedPreferences? = try {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    } catch (_: Exception) {
        null
    }

    fun getProfile(): WarpProfile? {
        return try {
            val p = prefs ?: return null
            val privateKey = p.getString(KEY_PRIVATE_KEY, null) ?: return null
            val addressV4 = p.getString(KEY_ADDRESS_V4, null) ?: return null
            val addressV6 = p.getString(KEY_ADDRESS_V6, null)
            val dnsRaw = p.getString(KEY_DNS, null)
            val mtu = p.getInt(KEY_MTU, WireGuardConfigCodec.DEFAULT_MTU)
            val peerPublicKey = p.getString(KEY_PEER_PUBLIC_KEY, null) ?: return null
            val allowedIpsRaw = p.getString(KEY_ALLOWED_IPS, null)
            val endpoint = p.getString(KEY_ENDPOINT, null) ?: WireGuardConfigCodec.DEFAULT_ENDPOINT
            val sourceName = p.getString(KEY_SOURCE, WarpProfileSource.AUTO_REGISTERED.name)
            val source = runCatching {
                WarpProfileSource.valueOf(sourceName ?: WarpProfileSource.AUTO_REGISTERED.name)
            }.getOrDefault(WarpProfileSource.AUTO_REGISTERED)

            val candidate = WarpProfile(
                privateKey = privateKey,
                addressV4 = addressV4,
                addressV6 = addressV6,
                dnsServers = dnsRaw?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                    ?: WireGuardConfigCodec.DEFAULT_DNS,
                mtu = mtu,
                peerPublicKey = peerPublicKey,
                allowedIps = allowedIpsRaw?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                    ?: WireGuardConfigCodec.DEFAULT_ALLOWED_IPS,
                endpoint = endpoint,
                source = source
            )
            when (val validated = WireGuardConfigCodec.validateProfile(candidate)) {
                is WarpConfigParseResult.Success -> validated.profile
                is WarpConfigParseResult.Failure -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun saveProfile(profile: WarpProfile): Boolean {
        val validated = (WireGuardConfigCodec.validateProfile(profile) as? WarpConfigParseResult.Success)
            ?.profile ?: return false
        return try {
            prefs?.edit()
                ?.putString(KEY_PRIVATE_KEY, validated.privateKey)
                ?.putString(KEY_ADDRESS_V4, validated.addressV4)
                ?.apply {
                    if (validated.addressV6 != null) {
                        putString(KEY_ADDRESS_V6, validated.addressV6)
                    } else {
                        remove(KEY_ADDRESS_V6)
                    }
                }
                ?.putString(KEY_DNS, validated.dnsServers.joinToString(","))
                ?.putInt(KEY_MTU, validated.mtu)
                ?.putString(KEY_PEER_PUBLIC_KEY, validated.peerPublicKey)
                ?.putString(KEY_ALLOWED_IPS, validated.allowedIps.joinToString(","))
                ?.putString(KEY_ENDPOINT, validated.endpoint)
                ?.putString(KEY_SOURCE, validated.source.name)
                ?.apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun updateEndpoint(rawEndpoint: String?): WarpConfigParseResult {
        val current = getProfile()
            ?: return WarpConfigParseResult.Failure(WarpConfigError.EMPTY)
        val result = WireGuardConfigCodec.withUpdatedEndpoint(current, rawEndpoint)
        if (result is WarpConfigParseResult.Success) {
            saveProfile(result.profile)
        }
        return result
    }

    fun clearProfile() {
        try {
            prefs?.edit()
                ?.remove(KEY_PRIVATE_KEY)
                ?.remove(KEY_ADDRESS_V4)
                ?.remove(KEY_ADDRESS_V6)
                ?.remove(KEY_DNS)
                ?.remove(KEY_MTU)
                ?.remove(KEY_PEER_PUBLIC_KEY)
                ?.remove(KEY_ALLOWED_IPS)
                ?.remove(KEY_ENDPOINT)
                ?.remove(KEY_SOURCE)
                ?.putBoolean(KEY_AUTO_CONNECT, false)
                ?.apply()
        } catch (_: Exception) {
        }
    }

    fun isAutoConnectEnabled(): Boolean = try {
        prefs?.getBoolean(KEY_AUTO_CONNECT, false) ?: false
    } catch (_: Exception) {
        false
    }

    fun setAutoConnectEnabled(enabled: Boolean) {
        try {
            prefs?.edit()?.putBoolean(KEY_AUTO_CONNECT, enabled)?.apply()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val PREFS_NAME = "futbol_en_casa_prefs"
        private const val KEY_PRIVATE_KEY = "warp_private_key"
        private const val KEY_ADDRESS_V4 = "warp_address_v4"
        private const val KEY_ADDRESS_V6 = "warp_address_v6"
        private const val KEY_DNS = "warp_dns"
        private const val KEY_MTU = "warp_mtu"
        private const val KEY_PEER_PUBLIC_KEY = "warp_peer_public_key"
        private const val KEY_ALLOWED_IPS = "warp_allowed_ips"
        private const val KEY_ENDPOINT = "warp_endpoint"
        private const val KEY_SOURCE = "warp_source"
        private const val KEY_AUTO_CONNECT = "warp_auto_connect"
    }
}
