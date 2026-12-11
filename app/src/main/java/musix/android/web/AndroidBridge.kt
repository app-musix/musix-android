package musix.android.web

import android.content.Context
import android.webkit.JavascriptInterface
import musix.android.media.MediaService
import musix.android.media.MediaState
import musix.android.Settings
import musix.android.net.ConnectionRules
import musix.android.net.Reachability
import musix.android.update.Updater
import org.json.JSONObject
import kotlin.concurrent.thread

/**
 * Ponte `window.MusixAndroid` para a aba "Android app" das configurações do cliente web.
 * O WebView só carrega o servidor configurado (links externos abrem no navegador), então só
 * o cliente do próprio MUSIX chega aqui. Os endereços continuam existindo só no aparelho.
 * Os métodos rodam em thread própria do WebView e devolvem JSON em texto.
 */
class AndroidBridge(
    private val context: Context,
    private val settings: Settings,
    private val version: String,
    private val updater: Updater,
    private val onChanged: () -> Unit,
) {
    @Volatile private var testResult: String = ""

    @JavascriptInterface
    fun getSettings(): String = JSONObject()
        .put("version", version)
        .put("localUrl", settings.localUrl)
        .put("vpnUrl", settings.vpnUrl)
        .put("autoConnect", settings.autoConnect)
        .toString()

    /** Recebe {"localUrl","vpnUrl","autoConnect"}; devolve {"ok":true} ou {"ok":false,"error":"..."}. */
    @JavascriptInterface
    fun saveSettings(json: String): String {
        val input = runCatching { JSONObject(json) }.getOrNull() ?: return error("invalid_request")
        val localText = input.optString("localUrl")
        val vpnText = input.optString("vpnUrl")
        val local = ConnectionRules.normalizeUrl(localText)
            ?: return error(if (localText.isBlank()) "local_required" else "invalid_local")
        val vpn = ConnectionRules.normalizeUrl(vpnText)
        if (vpn == null && vpnText.isNotBlank()) return error("invalid_vpn")
        settings.localUrl = local
        settings.vpnUrl = vpn.orEmpty()
        if (input.has("autoConnect")) settings.autoConnect = input.getBoolean("autoConnect")
        onChanged()
        return JSONObject().put("ok", true).toString()
    }

    /** Testa os dois endereços salvos sem bloquear a página; leia com [getTestResult]. */
    @JavascriptInterface
    fun startTest() {
        testResult = ""
        thread {
            val local = settings.localUrl
            val vpn = settings.vpnUrl
            testResult = JSONObject()
                .put("local", status(local))
                .put("vpn", status(vpn))
                .toString()
        }
    }

    /** Vazio enquanto testa; depois {"local":"ok|down|unset","vpn":"ok|down|unset"}. */
    @JavascriptInterface
    fun getTestResult(): String = testResult

    /** Consulta o último Release; acompanhe com [getUpdateState]. */
    @JavascriptInterface
    fun checkUpdate() = updater.check()

    /** Baixa, confere o SHA-256 e abre o instalador do Android. */
    @JavascriptInterface
    fun installUpdate() = updater.install()

    /** {"state":"idle|checking|latest|available|needs_permission|downloading|ready|error", "version", "progress", "message"} */
    @JavascriptInterface
    fun getUpdateState(): String = updater.stateJson()

    /** Estado do player vindo de navigator.mediaSession (ver assets/mediasession.js). */
    @JavascriptInterface
    fun mediaUpdate(json: String) {
        MediaState.fromJson(json)?.let { MediaService.update(context, it) }
    }

    private fun status(url: String) = when {
        url.isEmpty() -> "unset"
        Reachability.isReachable(url) -> "ok"
        else -> "down"
    }

    private fun error(code: String) = JSONObject().put("ok", false).put("error", code).toString()
}
