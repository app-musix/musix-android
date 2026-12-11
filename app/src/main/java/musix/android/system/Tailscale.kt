package musix.android.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Usa os comandos de automação que o app do Tailscale expõe para outros apps. */
object Tailscale {
    private const val PACKAGE = "com.tailscale.ipn"
    private const val RECEIVER = "$PACKAGE.IPNReceiver"

    fun connect(context: Context): Boolean = send(context, "$PACKAGE.CONNECT_VPN")

    fun disconnect(context: Context): Boolean = send(context, "$PACKAGE.DISCONNECT_VPN")

    private fun send(context: Context, action: String): Boolean {
        val installed = runCatching {
            context.packageManager.getPackageInfo(PACKAGE, PackageManager.PackageInfoFlags.of(0))
        }.isSuccess
        if (installed) context.sendBroadcast(Intent(action).setClassName(PACKAGE, RECEIVER))
        return installed
    }
}
