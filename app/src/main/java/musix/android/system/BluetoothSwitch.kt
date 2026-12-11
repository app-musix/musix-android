package musix.android.system

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager

object BluetoothSwitch {
    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** Funciona sem diálogo porque o app mira o Android 12 (targetSdk 32). */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun enable(context: Context): Boolean {
        if (!hasPermission(context)) return false
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return false
        return adapter.isEnabled || adapter.enable()
    }
}
