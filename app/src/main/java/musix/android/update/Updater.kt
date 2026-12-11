package musix.android.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/**
 * Atualização pelo próprio app: lê o último Release do GitHub, baixa o APK, confere o SHA-256
 * e abre o instalador do Android (que sempre pede a confirmação do usuário).
 * O estado é lido pela aba "Android app" via [stateJson].
 */
class Updater(private val context: Context, private val currentVersion: String) {
    @Volatile private var state = JSONObject().put("state", "idle")
    @Volatile private var busy = false
    private var apk: File? = null

    fun stateJson(): String = state.toString()

    private fun set(name: String, vararg extra: Pair<String, Any>) {
        val s = JSONObject().put("state", name).put("current", currentVersion)
        extra.forEach { s.put(it.first, it.second) }
        state = s
    }

    fun check() {
        if (busy) return
        busy = true
        set("checking")
        thread {
            try {
                val release = JSONObject(get(LATEST_URL))
                val version = release.getString("tag_name").removePrefix("v")
                if (!Versions.isNewer(version, currentVersion)) {
                    set("latest")
                } else {
                    val assets = release.getJSONArray("assets")
                    val urls = (0 until assets.length()).map { assets.getJSONObject(it) }
                        .associate { it.getString("name") to it.getString("browser_download_url") }
                    val apkName = urls.keys.firstOrNull { it.endsWith(".apk") }
                    if (apkName == null) {
                        set("error", "message" to "release sem APK")
                    } else {
                        set(
                            "available",
                            "version" to version,
                            "apkUrl" to urls.getValue(apkName),
                            "shaUrl" to (urls["$apkName.sha256"] ?: ""),
                        )
                    }
                }
            } catch (e: Exception) {
                set("error", "message" to (e.message ?: e.javaClass.simpleName))
            } finally {
                busy = false
            }
        }
    }

    /** Baixa a versão anunciada pelo último [check] e abre a instalação. */
    fun install() {
        val s = state
        if (busy || s.optString("state") !in INSTALLABLE) return
        if (!context.packageManager.canRequestPackageInstalls()) {
            set("needs_permission", "version" to s.optString("version"), "apkUrl" to s.optString("apkUrl"), "shaUrl" to s.optString("shaUrl"))
            context.startActivity(
                Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        val version = s.optString("version")
        val apkUrl = s.optString("apkUrl")
        val shaUrl = s.optString("shaUrl")
        busy = true
        set("downloading", "version" to version, "progress" to 0)
        thread {
            try {
                val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
                val file = File(dir, "musix-$version.apk")
                val sha = download(apkUrl, file) { set("downloading", "version" to version, "progress" to it) }
                if (shaUrl.isNotEmpty()) {
                    val expected = get(shaUrl).trim().substringBefore(' ').lowercase()
                    check(expected == sha) { "SHA-256 não confere" }
                }
                apk = file
                set("ready", "version" to version, "apkUrl" to apkUrl, "shaUrl" to shaUrl)
                open(file)
            } catch (e: Exception) {
                set("error", "message" to (e.message ?: e.javaClass.simpleName))
            } finally {
                busy = false
            }
        }
    }

    private fun open(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        c.setRequestProperty("Accept", "application/vnd.github+json")
        return try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            c.inputStream.bufferedReader().readText()
        } finally {
            c.disconnect()
        }
    }

    /** Baixa para [file] e devolve o SHA-256 em minúsculas; [onProgress] recebe 0..100. */
    private fun download(url: String, file: File, onProgress: (Int) -> Unit): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            val total = c.contentLengthLong
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var lastPercent = -1
            c.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        done += n
                        val percent = if (total > 0) (done * 100 / total).toInt() else 0
                        if (percent != lastPercent) { lastPercent = percent; onProgress(percent) }
                    }
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        } finally {
            c.disconnect()
        }
    }

    private companion object {
        val INSTALLABLE = setOf("available", "ready", "needs_permission", "error")
        const val LATEST_URL = "https://api.github.com/repos/app-musix/musix-android/releases/latest"
        const val TIMEOUT_MS = 15_000
        const val BUFFER_SIZE = 64 * 1024
    }
}
