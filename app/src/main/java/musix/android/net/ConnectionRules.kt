package musix.android.net

import java.net.URI

/** Regras puras de conexão, sem Android, para poderem ser testadas na JVM. */
object ConnectionRules {
    private val retryDelaysSeconds = longArrayOf(1, 2, 4, 8)
    private const val STEADY_RETRY_SECONDS = 15L

    data class Situation(
        val localReachable: Boolean,
        val vpnReachable: Boolean,
        val vpnActive: Boolean,
        val wifiAvailable: Boolean,
        val vpnStartedByApp: Boolean,
        val autoConnect: Boolean,
        val onHomeWifi: Boolean = false,
    )

    enum class Target { LOCAL, VPN }

    data class Decision(
        val target: Target?,
        val connectVpn: Boolean = false,
        val disconnectVpn: Boolean = false,
        val enableBluetooth: Boolean = false,
    )

    fun decide(s: Situation): Decision {
        if (s.localReachable) {
            return Decision(Target.LOCAL, disconnectVpn = s.autoConnect && s.vpnActive)
        }
        val away = s.autoConnect && !s.wifiAvailable
        if (s.vpnReachable) {
            return Decision(
                Target.VPN,
                disconnectVpn = s.autoConnect && s.vpnActive && s.onHomeWifi,
                enableBluetooth = away,
            )
        }
        return Decision(null, connectVpn = s.autoConnect && !s.vpnActive, enableBluetooth = away)
    }

    /**
     * Sem endereço, ou na VPN com Wi-Fi disponível (talvez seja o de casa e o primeiro teste tenha
     * falhado com a rede ainda subindo), continua testando; senão ficaria preso na VPN.
     */
    fun keepChecking(decision: Decision, wifiAvailable: Boolean): Boolean =
        decision.target == null || (decision.target == Target.VPN && wifiAvailable)

    /** True quando o mesmo endereço é usado em casa e na VPN (ex.: domínio interno via Split DNS). */
    fun sameAddress(localUrl: String, vpnUrl: String): Boolean =
        localUrl.isNotEmpty() && (vpnUrl.isEmpty() || vpnUrl == localUrl)

    /** Endereço efetivo da VPN: quando vazio, reutiliza o endereço principal. */
    fun effectiveVpnUrl(localUrl: String, vpnUrl: String): String =
        if (sameAddress(localUrl, vpnUrl)) localUrl else vpnUrl

    /**
     * Com endereço único e VPN ativa, testar pela rota padrão passaria pela própria VPN e faria
     * o app achar que está em casa, desligando a VPN em loop. Nesse caso só vale testar pelo Wi-Fi.
     */
    fun shouldProbeLocalOnDefaultRoute(sameAddress: Boolean, vpnActive: Boolean): Boolean =
        !sameAddress || !vpnActive

    /** Assinatura determinística de uma rede Wi-Fi (gateway + DNS IPv4) sem precisar de permissão de GPS/SSID. */
    fun wifiSignature(gateways: List<String>, dnsServers: List<String>): String {
        val gw = gateways.map(String::trim).filter(String::isNotEmpty).distinct().sorted()
        val dns = dnsServers.map(String::trim).filter(String::isNotEmpty).distinct().sorted()
        if (gw.isEmpty() && dns.isEmpty()) return ""
        return "gw=${gw.joinToString(",")}|dns=${dns.joinToString(",")}"
    }

    fun retryDelaySeconds(attempt: Int): Long =
        retryDelaysSeconds.getOrElse(attempt) { STEADY_RETRY_SECONDS }

    /** Aceita "host:porta" ou uma URL completa e devolve só a origem, ou null se não servir. */
    fun normalizeUrl(input: String): String? {
        val text = input.trim()
        if (text.isEmpty()) return null
        val withScheme = if ("://" in text) text else "http://$text"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrEmpty()) return null
        val port = if (uri.port == -1) "" else ":${uri.port}"
        return "${uri.scheme}://${uri.host}$port"
    }
}
