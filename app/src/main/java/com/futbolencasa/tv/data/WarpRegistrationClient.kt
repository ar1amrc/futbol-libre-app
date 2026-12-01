package com.futbolencasa.tv.data

import com.futbolencasa.tv.domain.WarpConfigParseResult
import com.futbolencasa.tv.domain.WireGuardConfigCodec
import com.futbolencasa.tv.domain.model.WarpProfile
import com.futbolencasa.tv.domain.model.WarpProfileSource
import com.wireguard.crypto.KeyPair
import org.json.JSONObject
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.HttpsURLConnection
import java.net.URL

sealed class WarpRegistrationResult {
    data class Success(val profile: WarpProfile) : WarpRegistrationResult()
    data object Failed : WarpRegistrationResult()
}

class WarpRegistrationClient {

    private val random = SecureRandom()

    fun registerFreeWarpProfile(): WarpRegistrationResult {
        var connection: HttpsURLConnection? = null
        return try {
            val keyPair = KeyPair()
            val privateKey = keyPair.privateKey.toBase64()
            val publicKey = keyPair.publicKey.toBase64()

            val channel = 100 + random.nextInt(900)
            val installId = randomAlnum(22)
            val fcmToken = "$installId:APA91b${randomAlnum(134)}"
            val tos = utcIsoNow()

            val payload = JSONObject().apply {
                put("key", publicKey)
                put("install_id", installId)
                put("fcm_token", fcmToken)
                put("tos", tos)
                put("type", "Android")
                put("locale", "es_ES")
            }

            val url = URL("https://api.cloudflareclient.com/v0a$channel/reg")
            connection = (url.openConnection() as? HttpsURLConnection)
                ?: return WarpRegistrationResult.Failed
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.setRequestProperty("User-Agent", "okhttp/3.12.1")
            connection.setRequestProperty("CF-Client-Version", "a-6.33-$channel")

            connection.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            }

            if (connection.responseCode != HttpsURLConnection.HTTP_OK) {
                return WarpRegistrationResult.Failed
            }

            val responseBody = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val profile = parseResponse(responseBody, privateKey)
                ?: return WarpRegistrationResult.Failed
            WarpRegistrationResult.Success(profile)
        } catch (_: Exception) {
            WarpRegistrationResult.Failed
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseResponse(responseBody: String, privateKey: String): WarpProfile? {
        return try {
            val root = JSONObject(responseBody)
            val configObj = root.optJSONObject("config") ?: return null
            val ifaceObj = configObj.optJSONObject("interface") ?: return null
            val addressesObj = ifaceObj.optJSONObject("addresses") ?: return null

            val rawV4 = addressesObj.optString("v4", "").trim()
            if (rawV4.isEmpty()) {
                return null
            }
            val addressV4 = if ('/' in rawV4) rawV4 else "$rawV4/32"

            val rawV6 = addressesObj.optString("v6", "").trim()
            val addressV6 = if (rawV6.isNotEmpty()) {
                if ('/' in rawV6) rawV6 else "$rawV6/128"
            } else {
                null
            }

            val peersArray = configObj.optJSONArray("peers")
            val peerObj = peersArray?.optJSONObject(0)
            val peerKey = peerObj?.optString("public_key", "")?.trim()
                ?.takeIf { WireGuardConfigCodec.isValidWireGuardKey(it) }
                ?: WireGuardConfigCodec.CLOUDFLARE_WARP_PUBLIC_KEY

            val candidate = WarpProfile(
                privateKey = privateKey,
                addressV4 = addressV4,
                addressV6 = addressV6,
                dnsServers = WireGuardConfigCodec.DEFAULT_DNS,
                mtu = WireGuardConfigCodec.DEFAULT_MTU,
                peerPublicKey = peerKey,
                allowedIps = WireGuardConfigCodec.DEFAULT_ALLOWED_IPS,
                endpoint = WireGuardConfigCodec.DEFAULT_ENDPOINT,
                source = WarpProfileSource.AUTO_REGISTERED
            )

            when (val validated = WireGuardConfigCodec.validateProfile(candidate)) {
                is WarpConfigParseResult.Success -> validated.profile
                is WarpConfigParseResult.Failure -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun randomAlnum(length: Int): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(ALNUM[random.nextInt(ALNUM.length)])
        }
        return sb.toString()
    }

    private fun utcIsoNow(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("UTC")
        return formatter.format(Date())
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 12_000
        private const val ALNUM = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    }
}
