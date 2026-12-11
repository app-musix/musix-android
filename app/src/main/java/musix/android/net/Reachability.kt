package musix.android.net

import java.net.HttpURLConnection
import java.net.URL

object Reachability {
    private const val TIMEOUT_MS = 3000

    /** VPN ativa não prova que o servidor responde por ela: só uma requisição prova. */
    fun isReachable(url: String): Boolean = url.isNotEmpty() && runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.instanceFollowRedirects = false
        try {
            connection.responseCode < HttpURLConnection.HTTP_INTERNAL_ERROR
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(false)
}
