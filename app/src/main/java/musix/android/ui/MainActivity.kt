package musix.android.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.window.OnBackInvokedDispatcher
import musix.android.BuildConfig
import musix.android.MusixApp
import musix.android.R
import musix.android.Settings
import musix.android.system.BluetoothSwitch
import musix.android.media.MediaBus
import musix.android.media.MediaService
import musix.android.update.Updater
import musix.android.web.AndroidBridge
import musix.android.web.CookieSync
import org.json.JSONObject

/** Casca: mostra o cliente web do servidor e acompanha o endereço escolhido. */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var offline: WebView
    private val settings by lazy { Settings(this) }
    private val connection get() = (application as MusixApp).connection

    /** Endereço (origem) carregado no WebView; null antes da primeira carga. */
    private var loadedBase: String? = null
    private var lastOfflineError: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        web = findViewById(R.id.web)
        offline = findViewById(R.id.offline)
        setUpWebView()
        setUpOffline()
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
            if (web.canGoBack()) web.goBack() else moveTaskToBack(true)
        }
        if (settings.localUrl.isEmpty() || intent.action == ACTION_SETTINGS) openSettings()
        handleShortcut(intent)
        MediaBus.sink = { action, seek ->
            val arg = seek?.toString() ?: "null"
            runOnUiThread {
                web.evaluateJavascript("window.__musixMediaAction&&window.__musixMediaAction('$action',$arg)", null)
            }
        }
        val missing = buildList {
            if (settings.autoConnect && !BluetoothSwitch.hasPermission(this@MainActivity)) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 0)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_SETTINGS) openSettings()
        handleShortcut(intent)
    }

    /** Atalhos do ícone: retomar a fila ou abrir as favoritas (ver window.__musixShell no cliente). */
    private fun handleShortcut(intent: Intent) {
        when (intent.action) {
            ACTION_RESUME -> shellCommand("resume()")
            ACTION_FAVORITES -> shellCommand("open('/favorites/tracks')")
            ACTION_SHUFFLE -> shellCommand("shuffle()")
        }
    }

    /** Roda o comando assim que o cliente estiver carregado (tenta por até ~15 s). */
    private fun shellCommand(call: String, attempt: Int = 0) {
        val js = "(function(){if(!window.__musixShell)return false;window.__musixShell.$call;return true})()"
        web.evaluateJavascript(js) { done ->
            if (done != "true" && attempt < SHELL_RETRIES) {
                web.postDelayed({ shellCommand(call, attempt + 1) }, SHELL_RETRY_MS)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        connection.start(::showServer)
    }

    override fun onStop() {
        connection.stop()
        CookieManager.getInstance().flush()
        super.onStop()
    }

    override fun onDestroy() {
        MediaBus.sink = null
        MediaService.stop(applicationContext)
        web.destroy()
        offline.destroy()
        super.onDestroy()
    }

    private val mediaSessionScript by lazy { assets.open("mediasession.js").bufferedReader().readText() }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setUpWebView() {
        web.setBackgroundColor(getColor(R.color.background))
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            setSupportZoom(false)
            userAgentString += " MusixAndroid/${BuildConfig.VERSION_NAME}"
        }
        web.addJavascriptInterface(
            AndroidBridge(applicationContext, Settings(this), BuildConfig.VERSION_NAME, Updater(applicationContext, BuildConfig.VERSION_NAME)) { runOnUiThread { connection.recheck() } },
            "MusixAndroid",
        )
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                view.evaluateJavascript(mediaSessionScript, null)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                view.evaluateJavascript(mediaSessionScript, null)
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                openOutside(request.url)

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame) return
                loadedBase = null
                setOfflineStatus("WEB_${error.errorCode}: ${error.description}")
                showOffline(true)
                connection.recheck(RELOAD_DELAY_MS)
            }
        }
    }

    /** Tela "sem servidor": página local com o mini-jogo. Os botões chamam musix://retry e musix://settings. */
    @SuppressLint("SetJavaScriptEnabled")
    private fun setUpOffline() {
        offline.setBackgroundColor(getColor(R.color.background))
        offline.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportZoom(false)
        }
        offline.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                lastOfflineError?.let { pushOfflineStatus(it) }
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.url.scheme != "musix") return true
                when (request.url.host) {
                    "retry" -> connection.recheck()
                    "settings" -> openSettings()
                }
                return true
            }
        }
        offline.loadUrl(OFFLINE_PAGE)
    }

    private fun setOfflineStatus(error: String?) {
        val text = error ?: return
        lastOfflineError = text
        pushOfflineStatus(text)
    }

    private fun pushOfflineStatus(text: String) {
        val quoted = JSONObject.quote(text)
        offline.evaluateJavascript("window.musixOffline&&window.musixOffline.setStatus($quoted)", null)
    }

    /** Mostra ou esconde a tela "sem servidor"; escondida, a animação do jogo para (economiza bateria). */
    private fun showOffline(show: Boolean) {
        if (show == (offline.visibility == View.VISIBLE)) return
        offline.visibility = if (show) View.VISIBLE else View.GONE
        if (show) offline.onResume() else offline.onPause()
    }

    private fun showServer(url: String?, error: String?) {
        val current = loadedBase
        if (url == null) {
            setOfflineStatus(error)
            // Com a página já aberta não a cobrimos: a música pode seguir pelo buffer.
            if (current == null) showOffline(true)
            return
        }
        lastOfflineError = null
        showOffline(false)
        if (url == current) return
        val path = if (current != null) web.url?.removePrefix(current).orEmpty() else ""
        if (current != null) CookieSync.copy(current, url)
        loadedBase = url
        web.loadUrl(url + path)
    }

    /** Links para fora do servidor abrem no navegador; musix://settings abre os ajustes. */
    private fun openOutside(target: Uri): Boolean {
        if (target.scheme == "musix") {
            openSettings()
            return true
        }
        if (loadedBase?.let { Uri.parse(it).authority } == target.authority) return false
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, target)) }
        return true
    }

    private fun openSettings() = startActivity(Intent(this, SettingsActivity::class.java))

    private companion object {
        const val RELOAD_DELAY_MS = 2000L
        const val OFFLINE_PAGE = "file:///android_asset/offline.html"
        const val ACTION_SETTINGS = "musix.android.SETTINGS"
        const val ACTION_RESUME = "musix.android.RESUME"
        const val ACTION_FAVORITES = "musix.android.FAVORITES"
        const val ACTION_SHUFFLE = "musix.android.SHUFFLE"
        const val SHELL_RETRIES = 30
        const val SHELL_RETRY_MS = 500L
    }
}
