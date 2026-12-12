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
        if (s.vpnReachable) return Decision(Target.VPN, enableBluetooth = away)
        return Decision(null, connectVpn = s.autoConnect && !s.vpnActive, enableBluetooth = away)
    }

    /**
     * Sem endereço, ou na VPN com Wi-Fi disponível (talvez seja o de casa e o primeiro teste tenha
     * falhado com a rede ainda subindo), continua testando; senão ficaria preso na VPN.
     */
    fun keepChecking(decision: Decision, wifiAvailable: Boolean): Boolean =
        decision.target == null || (decision.target == Target.VPN && wifiAvailable)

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
