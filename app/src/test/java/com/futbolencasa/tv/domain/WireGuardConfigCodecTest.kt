package com.futbolencasa.tv.domain

import com.futbolencasa.tv.domain.model.WarpProfile
import com.futbolencasa.tv.domain.model.WarpProfileSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class WireGuardConfigCodecTest {

    private val testPrivateKey = Base64.getEncoder().encodeToString(ByteArray(32) { (it + 1).toByte() })
    private val testPublicKey = WireGuardConfigCodec.CLOUDFLARE_WARP_PUBLIC_KEY

    @Test
    fun validatesWireGuardBase64KeysStrictly() {
        assertTrue(WireGuardConfigCodec.isValidWireGuardKey(testPrivateKey))
        assertTrue(WireGuardConfigCodec.isValidWireGuardKey("  $testPublicKey  "))

        assertFalse(WireGuardConfigCodec.isValidWireGuardKey(null))
        assertFalse(WireGuardConfigCodec.isValidWireGuardKey(""))
        assertFalse(WireGuardConfigCodec.isValidWireGuardKey("demasiado-corta"))
        val shortKey = Base64.getEncoder().encodeToString(ByteArray(16))
        assertFalse(WireGuardConfigCodec.isValidWireGuardKey(shortKey))
        assertFalse(WireGuardConfigCodec.isValidWireGuardKey("bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgy!="))
    }

    @Test
    fun normalizesEndpointsAndRejectsInvalidHostsOrPorts() {
        assertEquals("162.159.192.1:2408", WireGuardConfigCodec.normalizeEndpoint(" 162.159.192.1:2408 "))
        assertEquals(
            "engage.cloudflareclient.com:4500",
            WireGuardConfigCodec.normalizeEndpoint("Engage.CloudflareClient.COM:4500")
        )

        assertNull(WireGuardConfigCodec.normalizeEndpoint(null))
        assertNull(WireGuardConfigCodec.normalizeEndpoint(""))
        assertNull(WireGuardConfigCodec.normalizeEndpoint("162.159.192.1"))
        assertNull(WireGuardConfigCodec.normalizeEndpoint("162.159.192.1:0"))
        assertNull(WireGuardConfigCodec.normalizeEndpoint("162.159.192.1:70000"))
        assertNull(WireGuardConfigCodec.normalizeEndpoint("999.159.192.1:2408"))
        assertNull(WireGuardConfigCodec.normalizeEndpoint("sinpunto:2408"))
        assertNull(WireGuardConfigCodec.normalizeEndpoint("con espacios.com:2408"))
    }

    @Test
    fun parsesFullAndMinimalConfApplyingSafeDefaults() {
        val fullConf = """
            # Comentario inicial
            [Interface]
            PrivateKey = $testPrivateKey
            Address = 172.16.0.2/32, 2606:4700:110:821e:fa7:7639:c807:1c0b/128 ; inline
            DNS = 1.1.1.1, 1.0.0.1
            MTU = 1320

            [Peer]
            PublicKey = $testPublicKey
            AllowedIPs = 0.0.0.0/0, ::/0
            Endpoint = engage.cloudflareclient.com:500
        """.trimIndent()

        val parsedFull = WireGuardConfigCodec.parseConf(fullConf, WarpProfileSource.IMPORTED)
        assertTrue(parsedFull is WarpConfigParseResult.Success)
        val profile = (parsedFull as WarpConfigParseResult.Success).profile
        assertEquals(testPrivateKey, profile.privateKey)
        assertEquals("172.16.0.2/32", profile.addressV4)
        assertEquals("2606:4700:110:821e:fa7:7639:c807:1c0b/128", profile.addressV6)
        assertEquals(listOf("1.1.1.1", "1.0.0.1"), profile.dnsServers)
        assertEquals(1320, profile.mtu)
        assertEquals(listOf("0.0.0.0/0", "::/0"), profile.allowedIps)
        assertEquals("engage.cloudflareclient.com:500", profile.endpoint)
        assertEquals(WarpProfileSource.IMPORTED, profile.source)

        val minimalConf = """
            [Interface]
            PrivateKey = $testPrivateKey
            Address = 172.16.0.2/32
            [Peer]
            PublicKey = $testPublicKey
            Endpoint = 162.159.192.1:2408
        """.trimIndent()

        val parsedMinimal = WireGuardConfigCodec.parseConf(minimalConf)
        assertTrue(parsedMinimal is WarpConfigParseResult.Success)
        val minimalProfile = (parsedMinimal as WarpConfigParseResult.Success).profile
        assertEquals(WireGuardConfigCodec.DEFAULT_MTU, minimalProfile.mtu)
        assertEquals(WireGuardConfigCodec.DEFAULT_DNS, minimalProfile.dnsServers)
        assertEquals(WireGuardConfigCodec.DEFAULT_ALLOWED_IPS, minimalProfile.allowedIps)
        assertNull(minimalProfile.addressV6)
    }

    @Test
    fun rejectsMalformedConfWithSpecificErrors() {
        assertEquals(
            WarpConfigParseResult.Failure(WarpConfigError.EMPTY),
            WireGuardConfigCodec.parseConf("   ")
        )
        assertEquals(
            WarpConfigParseResult.Failure(WarpConfigError.INVALID_PRIVATE_KEY),
            WireGuardConfigCodec.parseConf("[Interface]\nPrivateKey = bad\n[Peer]")
        )
        assertEquals(
            WarpConfigParseResult.Failure(WarpConfigError.MISSING_ADDRESS),
            WireGuardConfigCodec.parseConf("[Interface]\nPrivateKey = $testPrivateKey")
        )
        assertEquals(
            WarpConfigParseResult.Failure(WarpConfigError.INVALID_ADDRESS),
            WireGuardConfigCodec.parseConf("[Interface]\nPrivateKey = $testPrivateKey\nAddress = not-cidr")
        )
        assertEquals(
            WarpConfigParseResult.Failure(WarpConfigError.INVALID_MTU),
            WireGuardConfigCodec.parseConf(
                "[Interface]\nPrivateKey = $testPrivateKey\nAddress = 172.16.0.2/32\nMTU = 900"
            )
        )
        assertEquals(
            WarpConfigParseResult.Failure(WarpConfigError.INVALID_PUBLIC_KEY),
            WireGuardConfigCodec.parseConf(
                "[Interface]\nPrivateKey = $testPrivateKey\nAddress = 172.16.0.2/32\n[Peer]\nPublicKey = nope"
            )
        )
        assertEquals(
            WarpConfigParseResult.Failure(WarpConfigError.INVALID_ENDPOINT),
            WireGuardConfigCodec.parseConf(
                "[Interface]\nPrivateKey = $testPrivateKey\nAddress = 172.16.0.2/32\n[Peer]\nPublicKey = $testPublicKey\nEndpoint = bad_endpoint"
            )
        )
    }

    @Test
    fun rendersSplitTunnelConfigWithIncludedApplicationAndUpdatesEndpoint() {
        val profile = WarpProfile(
            privateKey = testPrivateKey,
            addressV4 = "172.16.0.2/32",
            addressV6 = null,
            peerPublicKey = testPublicKey,
            endpoint = WireGuardConfigCodec.DEFAULT_ENDPOINT,
            source = WarpProfileSource.AUTO_REGISTERED
        )

        val rendered = WireGuardConfigCodec.renderWireGuardConfig(profile, "com.futbolencasa.tv")
        assertTrue(rendered.contains("IncludedApplications = com.futbolencasa.tv"))
        assertTrue(rendered.contains("MTU = 1280"))
        assertTrue(rendered.contains("Endpoint = 162.159.192.1:2408"))
        assertTrue(rendered.contains("PersistentKeepalive = 25"))

        val updated = WireGuardConfigCodec.withUpdatedEndpoint(profile, "162.159.192.1:4500")
        assertTrue(updated is WarpConfigParseResult.Success)
        assertEquals("162.159.192.1:4500", (updated as WarpConfigParseResult.Success).profile.endpoint)

        assertEquals(
            WarpConfigParseResult.Failure(WarpConfigError.INVALID_ENDPOINT),
            WireGuardConfigCodec.withUpdatedEndpoint(profile, "invalid")
        )
    }

    @Test
    fun rendersIpv6AddressOnlyWhenIpv6AllowedIpRouteIsConfigured() {
        val ipv4OnlyProfile = WarpProfile(
            privateKey = testPrivateKey,
            addressV4 = "172.16.0.2/32",
            addressV6 = "2606:4700:110::2/128",
            peerPublicKey = testPublicKey,
            allowedIps = listOf("0.0.0.0/0"),
            endpoint = WireGuardConfigCodec.DEFAULT_ENDPOINT,
            source = WarpProfileSource.AUTO_REGISTERED
        )
        val dualStackProfile = ipv4OnlyProfile.copy(allowedIps = listOf("0.0.0.0/0", "::/0"))

        val ipv4Rendered = WireGuardConfigCodec.renderWireGuardConfig(ipv4OnlyProfile, "com.futbolencasa.tv")
        assertTrue(ipv4Rendered.contains("Address = 172.16.0.2/32"))
        assertFalse(ipv4Rendered.contains("2606:4700:110::2/128"))

        val dualStackRendered = WireGuardConfigCodec.renderWireGuardConfig(dualStackProfile, "com.futbolencasa.tv")
        assertTrue(dualStackRendered.contains("Address = 172.16.0.2/32, 2606:4700:110::2/128"))
    }
}
