package musix.android

import android.content.Context

/** Preferências do app. Os endereços do servidor existem só aqui, no aparelho. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("musix", Context.MODE_PRIVATE)

    var localUrl: String
        get() = prefs.getString("localUrl", "").orEmpty()
        set(value) = prefs.edit().putString("localUrl", value).apply()

    var vpnUrl: String
        get() = prefs.getString("vpnUrl", "").orEmpty()
        set(value) = prefs.edit().putString("vpnUrl", value).apply()

    var autoConnect: Boolean
        get() = prefs.getBoolean("autoConnect", true)
        set(value) = prefs.edit().putBoolean("autoConnect", value).apply()

    /** Só desligamos a VPN que nós mesmos ligamos, inclusive depois de o app ser fechado. */
    var vpnStartedByApp: Boolean
        get() = prefs.getBoolean("vpnStartedByApp", false)
        set(value) = prefs.edit().putBoolean("vpnStartedByApp", value).apply()

    /** Assinatura do Wi-Fi de casa (gateway + DNS), aprendida só no aparelho quando conecta sem VPN. */
    var homeWifiSignature: String
        get() = prefs.getString("homeWifiSignature", "").orEmpty()
        set(value) = prefs.edit().putString("homeWifiSignature", value).apply()
}
