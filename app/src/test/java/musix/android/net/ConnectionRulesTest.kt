package musix.android.net

import musix.android.net.ConnectionRules.Decision
import musix.android.net.ConnectionRules.Situation
import musix.android.net.ConnectionRules.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConnectionRulesTest {
    private val atHome = Situation(
        localReachable = true,
        vpnReachable = false,
        vpnActive = false,
        wifiAvailable = true,
        vpnStartedByApp = false,
        autoConnect = true,
    )
    private val leftHome = atHome.copy(localReachable = false, wifiAvailable = false)

    @Test
    fun usesLocalAtHome() {
        assertEquals(Decision(Target.LOCAL), ConnectionRules.decide(atHome))
    }

    @Test
    fun leavingHomeTurnsOnVpnAndBluetooth() {
        assertEquals(Decision(null, connectVpn = true, enableBluetooth = true), ConnectionRules.decide(leftHome))
    }

    @Test
    fun usesVpnOnceItResponds() {
        val onVpn = leftHome.copy(vpnReachable = true, vpnActive = true)
        assertEquals(Decision(Target.VPN, enableBluetooth = true), ConnectionRules.decide(onVpn))
    }

    @Test
    fun anotherWifiDoesNotTouchBluetooth() {
        val elsewhere = leftHome.copy(wifiAvailable = true)
        assertEquals(Decision(null, connectVpn = true), ConnectionRules.decide(elsewhere))
    }

    @Test
    fun backHomeTurnsOffTheVpnEvenIfTheUserStartedIt() {
        val back = atHome.copy(vpnActive = true)
        assertEquals(Decision(Target.LOCAL, disconnectVpn = true), ConnectionRules.decide(back))
        assertEquals(
            Decision(Target.LOCAL, disconnectVpn = true),
            ConnectionRules.decide(back.copy(vpnStartedByApp = true)),
        )
        assertEquals(Decision(Target.LOCAL), ConnectionRules.decide(back.copy(autoConnect = false)))
    }

    @Test
    fun keepsCheckingOnVpnWhileWifiIsAvailable() {
        val vpn = Decision(Target.VPN)
        assertEquals(true, ConnectionRules.keepChecking(vpn, wifiAvailable = true))
        assertEquals(false, ConnectionRules.keepChecking(vpn, wifiAvailable = false))
        assertEquals(true, ConnectionRules.keepChecking(Decision(null), wifiAvailable = false))
        assertEquals(false, ConnectionRules.keepChecking(Decision(Target.LOCAL), wifiAvailable = true))
    }

    @Test
    fun switchOffNeverTouchesVpnOrBluetooth() {
        assertEquals(Decision(null), ConnectionRules.decide(leftHome.copy(autoConnect = false)))
    }

    @Test
    fun retriesBackOffThenStayAtFifteenSeconds() {
        assertEquals(listOf(1L, 2L, 4L, 8L, 15L, 15L), (0..5).map(ConnectionRules::retryDelaySeconds))
    }

    @Test
    fun normalizesAddresses() {
        assertEquals("http://casa:1972", ConnectionRules.normalizeUrl(" casa:1972/ "))
        assertEquals("https://musix.example", ConnectionRules.normalizeUrl("https://musix.example/rota"))
        assertNull(ConnectionRules.normalizeUrl("ftp://casa"))
        assertNull(ConnectionRules.normalizeUrl("   "))
    }

    @Test
    fun singleAddressReusesLocalForVpnAndSkipsDefaultProbeWhileVpnIsActive() {
        val single = "https://musix.example"
        assertEquals(true, ConnectionRules.sameAddress(single, ""))
        assertEquals(true, ConnectionRules.sameAddress(single, single))
        assertEquals(false, ConnectionRules.sameAddress(single, "https://vpn.example"))
        assertEquals(single, ConnectionRules.effectiveVpnUrl(single, ""))
        assertEquals("https://vpn.example", ConnectionRules.effectiveVpnUrl(single, "https://vpn.example"))

        assertEquals(true, ConnectionRules.shouldProbeLocalOnDefaultRoute(sameAddress = true, vpnActive = false))
        assertEquals(false, ConnectionRules.shouldProbeLocalOnDefaultRoute(sameAddress = true, vpnActive = true))
        assertEquals(true, ConnectionRules.shouldProbeLocalOnDefaultRoute(sameAddress = false, vpnActive = true))
    }

    @Test
    fun describesCommonNetworkErrorsWithCodeAndMeaning() {
        assertEquals(
            "DNS_NXDOMAIN: Não resolveu o endereço (DNS)",
            Reachability.describeError(java.net.UnknownHostException()),
        )
        assertEquals(
            "TIMEOUT: Tempo esgotado (rota ou servidor sem resposta)",
            Reachability.describeError(java.net.SocketTimeoutException()),
        )
        assertEquals(
            "TLS_ERROR: Certificado HTTPS recusado pelo aparelho",
            Reachability.describeError(javax.net.ssl.SSLHandshakeException("cert")),
        )
    }

    @Test
    fun returningToHomeWifiDisconnectsVpnEvenWithSingleAddress() {
        val backOnHomeWifi = Situation(
            localReachable = false,
            vpnReachable = true,
            vpnActive = true,
            wifiAvailable = true,
            vpnStartedByApp = true,
            autoConnect = true,
            onHomeWifi = true,
        )
        assertEquals(Decision(Target.VPN, disconnectVpn = true), ConnectionRules.decide(backOnHomeWifi))
        assertEquals(Decision(Target.VPN, disconnectVpn = false), ConnectionRules.decide(backOnHomeWifi.copy(onHomeWifi = false)))
        assertEquals(Decision(Target.VPN, disconnectVpn = false), ConnectionRules.decide(backOnHomeWifi.copy(autoConnect = false)))
    }

    @Test
    fun wifiSignatureNormalizesOrderAndDeduplicates() {
        assertEquals(
            "gw=192.0.2.1|dns=192.0.2.10,192.0.2.11",
            ConnectionRules.wifiSignature(listOf("192.0.2.1", " 192.0.2.1 "), listOf("192.0.2.11", "192.0.2.10")),
        )
        assertEquals("", ConnectionRules.wifiSignature(emptyList(), emptyList()))
    }
}
