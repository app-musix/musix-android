package musix.android.web

import android.webkit.CookieManager

/**
 * Cada endereço é uma origem diferente para o WebView. Copiar o login evita pedir senha de novo
 * quando o app troca entre casa e VPN.
 */
object CookieSync {
    private const val THIRTY_DAYS_SECONDS = 30 * 24 * 60 * 60

    fun copy(fromUrl: String, toUrl: String) {
        val manager = CookieManager.getInstance()
        val cookies = manager.getCookie(fromUrl) ?: return
        cookies.split(";").map(String::trim).filter(String::isNotEmpty).forEach { cookie ->
            manager.setCookie(toUrl, "$cookie; Path=/; Max-Age=$THIRTY_DAYS_SECONDS")
        }
        manager.flush()
    }
}
