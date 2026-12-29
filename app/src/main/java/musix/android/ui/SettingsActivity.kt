package musix.android.ui

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import musix.android.R
import musix.android.Settings
import musix.android.net.ConnectionRules
import musix.android.net.Reachability
import kotlin.concurrent.thread

class SettingsActivity : Activity() {
    private val settings by lazy { Settings(this) }
    private lateinit var localUrl: EditText
    private lateinit var vpnUrl: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        localUrl = findViewById(R.id.local_url)
        vpnUrl = findViewById(R.id.vpn_url)
        localUrl.setText(settings.localUrl)
        vpnUrl.setText(settings.vpnUrl)

        val autoConnect = findViewById<Switch>(R.id.auto_connect)
        autoConnect.isChecked = settings.autoConnect
        autoConnect.setOnCheckedChangeListener { _, checked -> settings.autoConnect = checked }

        findViewById<Button>(R.id.save).setOnClickListener { if (save()) finish() }
        findViewById<Button>(R.id.test).setOnClickListener { if (save()) test() }
    }

    private fun save(): Boolean {
        val local = ConnectionRules.normalizeUrl(localUrl.text.toString())
        val vpnText = vpnUrl.text.toString()
        val vpn = ConnectionRules.normalizeUrl(vpnText)
        if (local == null) {
            localUrl.error = getString(if (localUrl.text.isBlank()) R.string.local_required else R.string.invalid_url)
            return false
        }
        if (vpn == null && vpnText.isNotBlank()) {
            vpnUrl.error = getString(R.string.invalid_url)
            return false
        }
        settings.localUrl = local
        settings.vpnUrl = vpn.orEmpty()
        return true
    }

    private fun test() {
        val result = findViewById<TextView>(R.id.test_result)
        result.setText(R.string.testing)
        thread {
            val local = describe(settings.localUrl)
            val vpn = if (ConnectionRules.sameAddress(settings.localUrl, settings.vpnUrl)) {
                getString(R.string.same_as_local)
            } else {
                describe(settings.vpnUrl)
            }
            runOnUiThread {
                result.text = "${getString(R.string.test_local, local)}\n${getString(R.string.test_vpn, vpn)}"
            }
        }
    }

    private fun describe(url: String): String = getString(
        when {
            url.isEmpty() -> R.string.not_set
            Reachability.isReachable(url) -> R.string.reachable
            else -> R.string.unreachable
        },
    )
}
