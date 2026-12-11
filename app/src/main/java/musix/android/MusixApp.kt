package musix.android

import android.app.Application
import musix.android.net.ConnectionManager

class MusixApp : Application() {
    /** Vive no processo para que a tela (e depois o player) usem o mesmo estado de conexão. */
    val connection by lazy { ConnectionManager(this, Settings(this)) }
}
