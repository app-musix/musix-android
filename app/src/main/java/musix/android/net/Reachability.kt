package musix.android.net

import android.net.Network
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL

object Reachability {
    private const val TIMEOUT_MS = 3000
    private const val TAG = "MusixReach"

    /** VPN ativa não prova que o servidor responde por ela: só uma requisição prova. */
    fun isReachable(url: String, network: Network? = null): Boolean = url.isNotEmpty() && runCatching {
        // Com `network`, a requisição sai pela rede indicada (ex.: o Wi-Fi) e ignora a VPN.
        val target = URL(url)
        val connection = (network?.openConnection(target) ?: target.openConnection()) as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.instanceFollowRedirects = false
        try {
            connection.responseCode < HttpURLConnection.HTTP_INTERNAL_ERROR
        } finally {
            connection.disconnect()
        }
    }.onFailure { Log.d(TAG, "teste falhou (${network != null}): ${it.javaClass.simpleName}") }.getOrDefault(false)
}
