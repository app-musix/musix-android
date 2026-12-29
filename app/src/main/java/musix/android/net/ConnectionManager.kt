package musix.android.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.util.Log
import musix.android.Settings
import musix.android.system.BluetoothSwitch
import musix.android.system.Tailscale
import java.net.Inet4Address
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Escolhe qual endereço usar e liga/desliga a VPN. Reage a mudanças de rede em vez de ficar
 * consultando; só repete o teste enquanto o servidor não responde e alguém está usando o app.
 */
class ConnectionManager(private val context: Context, private val settings: Settings) {
    fun interface Listener {
        /** url = null quando nenhum endereço responde; error traz código e motivo da última falha. */
        fun onServer(url: String?, error: String?)
    }

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val executor = Executors.newSingleThreadScheduledExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val wifiNetworks = mutableSetOf<Network>()

    @Volatile private var listener: Listener? = null
    private var pending: ScheduledFuture<*>? = null
    private var attempt = 0
    private var bluetoothRequested = false

    private val defaultCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = recheck(DEBOUNCE_MS)
        override fun onLost(network: Network) = recheck(DEBOUNCE_MS)
    }

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            executor.execute { wifiNetworks += network }
            recheck(DEBOUNCE_MS)
        }

        override fun onLost(network: Network) {
            executor.execute { wifiNetworks -= network }
            recheck(DEBOUNCE_MS)
        }
    }

    /** Chamado quando alguém passa a usar a conexão (a tela aparece). */
    fun start(newListener: Listener) {
        listener = newListener
        connectivity.registerDefaultNetworkCallback(defaultCallback)
        val wifi = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        connectivity.registerNetworkCallback(wifi, wifiCallback)
        recheck()
    }

    fun stop() {
        listener = null
        connectivity.unregisterNetworkCallback(defaultCallback)
        connectivity.unregisterNetworkCallback(wifiCallback)
        executor.execute {
            pending?.cancel(false)
            wifiNetworks.clear()
        }
    }

    fun recheck(delayMs: Long = 0) {
        executor.execute {
            attempt = 0
            schedule(delayMs)
        }
    }

    private fun schedule(delayMs: Long) {
        pending?.cancel(false)
        pending = executor.schedule(::evaluate, delayMs, TimeUnit.MILLISECONDS)
    }

    private fun evaluate() {
        if (listener == null) return
        val local = settings.localUrl
        val configuredVpn = settings.vpnUrl
        val sameAddress = ConnectionRules.sameAddress(local, configuredVpn)
        val vpn = ConnectionRules.effectiveVpnUrl(local, configuredVpn)
        val vpnActive = isVpnActive()
        // Rota padrão primeiro quando os endereços são diferentes ou a VPN está desligada.
        // Com endereço único (Split DNS) e VPN ligada, só o teste preso ao Wi-Fi prova que estamos em casa.
        val wifi = wifiNetworks.toList()
        val wifiSig = currentWifiSignature(wifi)
        val onHomeWifi = wifiSig.isNotEmpty() && wifiSig == settings.homeWifiSignature
        val probeDefault = ConnectionRules.shouldProbeLocalOnDefaultRoute(sameAddress, vpnActive)
        val localProbe = CompletableFuture.supplyAsync {
            var last = if (probeDefault) Reachability.probe(local) else Reachability.ProbeResult(false)
            if (!last.ok) {
                for (network in wifi) {
                    val attemptResult = Reachability.probe(local, network)
                    if (attemptResult.ok) return@supplyAsync attemptResult
                    last = attemptResult
                }
            }
            last
        }
        val vpnResult = if (sameAddress && !vpnActive) null else Reachability.probe(vpn)
        val localResult = localProbe.join()
        val situation = ConnectionRules.Situation(
            localReachable = localResult.ok,
            vpnReachable = vpnResult?.ok == true,
            vpnActive = vpnActive,
            wifiAvailable = wifi.isNotEmpty(),
            vpnStartedByApp = settings.vpnStartedByApp,
            autoConnect = settings.autoConnect && vpn.isNotEmpty(),
            onHomeWifi = onHomeWifi,
        )
        val decision = ConnectionRules.decide(situation)
        if (decision.target == ConnectionRules.Target.LOCAL && !vpnActive && wifiSig.isNotEmpty()) {
            settings.homeWifiSignature = wifiSig
        }
        Log.i(TAG, "$situation -> $decision")
        apply(decision)

        val url = when (decision.target) {
            ConnectionRules.Target.LOCAL -> local
            ConnectionRules.Target.VPN -> vpn
            null -> null
        }
        val error = if (url == null) vpnResult?.error ?: localResult.error else null
        main.post { listener?.onServer(url, error) }
        if (ConnectionRules.keepChecking(decision, situation.wifiAvailable)) schedule(TimeUnit.SECONDS.toMillis(ConnectionRules.retryDelaySeconds(attempt++)))
    }

    private fun apply(decision: ConnectionRules.Decision) {
        if (decision.connectVpn && Tailscale.connect(context)) settings.vpnStartedByApp = true
        if (decision.disconnectVpn) {
            Tailscale.disconnect(context)
            // Confirma depois: se a VPN não caiu, o próximo teste manda desligar de novo.
            schedule(TimeUnit.SECONDS.toMillis(DISCONNECT_CHECK_S))
        }
        if (decision.target == ConnectionRules.Target.LOCAL) {
            // Só esquece que ligamos a VPN quando ela de fato caiu; senão nunca mais tentaríamos desligar.
            if (!isVpnActive()) settings.vpnStartedByApp = false
            bluetoothRequested = false
        }
        // Uma vez por saída de casa: se a pessoa desligar o Bluetooth, o app não insiste.
        if (decision.enableBluetooth && !bluetoothRequested) bluetoothRequested = BluetoothSwitch.enable(context)
    }

    private fun currentWifiSignature(wifi: List<Network>): String {
        for (network in wifi) {
            val props = connectivity.getLinkProperties(network) ?: continue
            val gateways = props.routes
                .filter { it.isDefaultRoute && it.gateway is Inet4Address }
                .mapNotNull { it.gateway?.hostAddress }
            val dns = props.dnsServers
                .filterIsInstance<Inet4Address>()
                .mapNotNull { it.hostAddress }
            val sig = ConnectionRules.wifiSignature(gateways, dns)
            if (sig.isNotEmpty()) return sig
        }
        return ""
    }

    private fun isVpnActive(): Boolean = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

    private companion object {
        const val TAG = "MusixConnection"
        const val DEBOUNCE_MS = 1000L
        const val DISCONNECT_CHECK_S = 4L
    }
}
