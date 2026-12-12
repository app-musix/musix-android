package musix.android.media

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import musix.android.R
import musix.android.ui.MainActivity

/**
 * Botão do MUSIX nas Configurações rápidas: tocar e pausar. Com o app fechado, abre o MUSIX e
 * continua de onde parou. Fica aceso enquanto toca.
 */
class PlayTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val s = MediaService.state
        qsTile?.apply {
            state = if (s.playing) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.app_name)
            subtitle = s.title.ifEmpty { null }
            contentDescription = getString(if (s.playing) R.string.pause else R.string.play)
            updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        if (MediaService.state.hasTrack) {
            startService(Intent(this, MediaService::class.java).setAction(MediaService.ACTION_PLAY_PAUSE))
            return
        }
        val resume = Intent(this, MainActivity::class.java)
            .setAction("musix.android.RESUME")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, resume, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(resume)
        }
    }

    companion object {
        fun refresh(context: Context) {
            runCatching { requestListeningState(context, ComponentName(context, PlayTileService::class.java)) }
        }
    }
}
