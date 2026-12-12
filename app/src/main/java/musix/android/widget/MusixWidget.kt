package musix.android.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import musix.android.R
import musix.android.media.MediaService
import musix.android.media.MediaState
import musix.android.ui.MainActivity

/**
 * Mini player da tela inicial. Mostra o que a sessão de mídia mostra (faixa, capa, tocando ou não) e
 * manda os comandos pelo mesmo caminho da notificação. Atualiza quando a faixa ou o estado mudam,
 * não a cada segundo: widget não tem barra de progresso contínua.
 */
class MusixWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { Content(context, state, art) }
    }

    @Composable
    private fun Content(context: Context, s: MediaState, cover: Bitmap?) {
        val large = LocalSize.current.height >= LARGE.height
        val open = actionStartActivity(Intent(context, MainActivity::class.java))
        val resume = actionStartActivity(
            Intent(context, MainActivity::class.java).setAction("musix.android.RESUME"),
        )
        Row(
            modifier = GlanceModifier.fillMaxSize().background(ColorProvider(Color(0xFF111111)))
                .cornerRadius(16.dp).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val coverSize = if (large) 96.dp else 40.dp
            Image(
                provider = cover?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.size(coverSize).cornerRadius(8.dp).clickable(open),
            )
            Spacer(GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight().clickable(open)) {
                Text(
                    text = s.title.ifEmpty { context.getString(R.string.app_name) },
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFECECEC)),
                        fontSize = if (large) 16.sp else 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Text(
                    text = if (s.hasTrack) s.artist else context.getString(R.string.widget_idle),
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(Color(0xFFB8B8B8)), fontSize = 12.sp),
                )
                if (large) {
                    Spacer(GlanceModifier.size(8.dp))
                    Controls(context, s, resume)
                }
            }
            if (!large) Controls(context, s, resume)
        }
    }

    @Composable
    private fun Controls(context: Context, s: MediaState, resume: Action) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (s.hasTrack) Button(R.drawable.ic_skip_previous, R.string.previous, command(context, MediaService.ACTION_PREVIOUS))
            Button(
                if (s.playing) R.drawable.ic_pause else R.drawable.ic_play,
                if (s.playing) R.string.pause else R.string.play,
                // Sem nada tocando (app fechado), o play abre o MUSIX e retoma a fila.
                if (s.hasTrack) command(context, MediaService.ACTION_PLAY_PAUSE) else resume,
            )
            if (s.hasTrack) Button(R.drawable.ic_skip_next, R.string.next, command(context, MediaService.ACTION_NEXT))
        }
    }

    @Composable
    private fun Button(icon: Int, label: Int, action: Action) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = LocalContext.current.getString(label),
            modifier = GlanceModifier.size(40.dp).padding(8.dp).clickable(action),
        )
    }

    private fun command(context: Context, name: String) =
        actionStartService(Intent(context, MediaService::class.java).setAction(name), isForegroundService = true)

    companion object {
        private val SMALL = DpSize(110.dp, 40.dp)
        private val LARGE = DpSize(180.dp, 110.dp)
        private const val ART_PX = 300

        @Volatile private var state = MediaState()
        @Volatile private var art: Bitmap? = null
        private var key = ""
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /** Chamado pelo MediaService; só redesenha quando algo visível muda. */
        fun refresh(context: Context, s: MediaState, cover: Bitmap?) {
            val next = "${s.title}|${s.artist}|${s.playing}|${cover?.generationId}"
            if (next == key) return
            key = next
            state = s
            art = cover?.let { Bitmap.createScaledBitmap(it, ART_PX, ART_PX * it.height / it.width.coerceAtLeast(1), true) }
            val app = context.applicationContext
            scope.launch { runCatching { MusixWidget().updateAll(app) } }
        }
    }
}

class MusixWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MusixWidget()
}
