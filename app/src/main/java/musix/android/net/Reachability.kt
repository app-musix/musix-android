package musix.android.net

import android.net.Network
import android.util.Log
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object Reachability {
    private const val TIMEOUT_MS = 3000
    private const val TAG = "MusixReach"

    data class ProbeResult(val ok: Boolean, val error: String? = null)

    /** VPN ativa não prova que o servidor responde por ela: só uma requisição prova. */
    fun isReachable(url: String, network: Network? = null): Boolean = probe(url, network).ok

    fun probe(url: String, network: Network? = null): ProbeResult {
        if (url.isEmpty()) return ProbeResult(false, "URL_EMPTY: Nenhum endereço configurado")
        return runCatching {
            // Com `network`, a requisição sai pela rede indicada (ex.: o Wi-Fi) e ignora a VPN.
            val target = URL(url)
            val connection = (network?.openConnection(target) ?: target.openConnection()) as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = false
            try {
                val code = connection.responseCode
                if (code < HttpURLConnection.HTTP_INTERNAL_ERROR) {
                    ProbeResult(true)
                } else {
                    ProbeResult(false, "HTTP_$code: Servidor respondeu com erro interno")
                }
            } finally {
                connection.disconnect()
            }
        }.getOrElse { error ->
            Log.d(TAG, "teste falhou (${network != null}): ${error.javaClass.simpleName}")
            ProbeResult(false, describeError(error))
        }
    }

    internal fun describeError(error: Throwable): String = when (error) {
        is UnknownHostException -> "DNS_NXDOMAIN: Não resolveu o endereço (DNS)"
        is SocketTimeoutException -> "TIMEOUT: Tempo esgotado (rota ou servidor sem resposta)"
        is ConnectException -> "CONN_REFUSED: Conexão recusada na porta do servidor"
        is NoRouteToHostException -> "NO_ROUTE: Sem rota de rede até o servidor"
        is SSLException -> "TLS_ERROR: Certificado HTTPS recusado pelo aparelho"
        else -> "${error.javaClass.simpleName}: Falha de rede ao conectar"
    }
}
