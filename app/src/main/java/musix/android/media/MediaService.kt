package musix.android.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import android.os.SystemClock
import android.webkit.CookieManager
import musix.android.R
import musix.android.ui.MainActivity
import musix.android.widget.MusixWidget
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Serviço em primeiro plano que dá ao MUSIX uma sessão de mídia do Android: controles na tela de
 * bloqueio e na notificação, botões do fone e do carro, e prioridade para o som não ser cortado
 * com a tela apagada. O áudio continua tocando no WebView; aqui só mostramos e comandamos.
 */
class MediaService : Service() {
    private lateinit var session: MediaSession
    private lateinit var notifications: NotificationManager
    private var artworkUrl = ""
    private var artwork: Bitmap? = null
    private var tilePlaying: Boolean? = null

    /** Capa para faixas sem capa: o logo do MUSIX sobre #111 (o sistema tira as cores do player dela). */
    private val defaultArtwork: Bitmap by lazy {
        Bitmap.createBitmap(DEFAULT_ART_PX, DEFAULT_ART_PX, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#111111"))
            getDrawable(R.drawable.ic_launcher_foreground)?.apply {
                setBounds(0, 0, DEFAULT_ART_PX, DEFAULT_ART_PX)
                draw(canvas)
            }
        }
    }

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Fone desconectado: pausa, como qualquer player.
            if (current.playing) MediaBus.send("pause")
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.playback_channel), NotificationManager.IMPORTANCE_LOW),
        )
        session = MediaSession(this, "MUSIX").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = MediaBus.send("play")
                override fun onPause() = MediaBus.send("pause")
                override fun onSkipToNext() = MediaBus.send("nexttrack")
                override fun onSkipToPrevious() = MediaBus.send("previoustrack")
                override fun onSeekTo(pos: Long) = MediaBus.send("seekto", pos / 1000.0)
                override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                    if (action in CUSTOM_ACTIONS) MediaBus.send("shell:$action")
                }
            })
            isActive = true
        }
        registerReceiver(noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != null && !current.hasTrack) {
            // Comando do widget com o app já fechado: não há o que comandar; o widget volta ao estado parado.
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> MediaBus.send(if (current.playing) "pause" else "play")
            ACTION_NEXT -> MediaBus.send("nexttrack")
            ACTION_PREVIOUS -> MediaBus.send("previoustrack")
        }
        render()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        instance = null
        MusixWidget.refresh(this, MediaState(), null)
        PlayTileService.refresh(this)
        runCatching { unregisterReceiver(noisy) }
        session.isActive = false
        session.release()
        super.onDestroy()
    }

    private fun render() {
        val s = current
        if (s.artwork != artworkUrl) {
            artworkUrl = s.artwork
            artwork = null
            if (artworkUrl.isNotEmpty()) loadArtwork(artworkUrl)
        }
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, s.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, s.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, s.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, s.durationMs)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork ?: defaultArtwork)
                .build(),
        )
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SEEK_TO,
                )
                .setState(
                    if (s.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    s.positionMs,
                    if (s.playing) 1f else 0f,
                    SystemClock.elapsedRealtime(),
                )
                .apply { if (s.shell) customActions(s).forEach { addCustomAction(it) } }
                .build(),
        )
        notifications.notify(NOTIFICATION_ID, buildNotification())
        MusixWidget.refresh(this, s, artwork)
        if (s.playing != tilePlaying) {
            tilePlaying = s.playing
            PlayTileService.refresh(this)
        }
    }

    private fun buildNotification(): Notification {
        val s = current
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_music)
            .setContentTitle(s.title.ifEmpty { getString(R.string.app_name) })
            .setContentText(s.artist)
            .setSubText(s.album.ifEmpty { null })
            .setLargeIcon(artwork ?: defaultArtwork)
            .setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(s.playing)
            .addAction(action(R.drawable.ic_skip_previous, R.string.previous, ACTION_PREVIOUS))
            .addAction(
                if (s.playing) action(R.drawable.ic_pause, R.string.pause, ACTION_PLAY_PAUSE)
                else action(R.drawable.ic_play, R.string.play, ACTION_PLAY_PAUSE),
            )
            .addAction(action(R.drawable.ic_skip_next, R.string.next, ACTION_NEXT))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    /**
     * Botões extras do player do sistema (tela de bloqueio e painel), depois de anterior, tocar e próxima.
     * O Android 13 mostra os dois primeiros; o terceiro aparece onde houver espaço.
     */
    private fun customActions(s: MediaState): List<PlaybackState.CustomAction> = listOf(
        PlaybackState.CustomAction.Builder(
            "favorite",
            getString(if (s.favorite) R.string.unfavorite else R.string.favorite),
            if (s.favorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
        ).build(),
        PlaybackState.CustomAction.Builder(
            "repeat",
            getString(
                when (s.repeat) {
                    "all" -> R.string.repeat_all
                    "one" -> R.string.repeat_one
                    else -> R.string.repeat_off
                },
            ),
            when (s.repeat) {
                "all" -> R.drawable.ic_repeat_on
                "one" -> R.drawable.ic_repeat_one
                else -> R.drawable.ic_repeat
            },
        ).build(),
        PlaybackState.CustomAction.Builder("shuffle", getString(R.string.shuffle), R.drawable.ic_shuffle).build(),
    )

    private fun action(icon: Int, label: Int, name: String): Notification.Action {
        val pending = PendingIntent.getService(
            this, name.hashCode(), Intent(this, MediaService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(Icon.createWithResource(this, icon), getString(label), pending).build()
    }

    private fun loadArtwork(url: String) {
        thread {
            val bitmap = runCatching {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 8000
                c.readTimeout = 8000
                CookieManager.getInstance().getCookie(url)?.let { c.setRequestProperty("Cookie", it) }
                try {
                    if (c.responseCode == 200) BitmapFactory.decodeStream(c.inputStream) else null
                } finally {
                    c.disconnect()
                }
            }.getOrNull()
            if (bitmap != null && url == artworkUrl) {
                artwork = bitmap
                instance?.render()
            }
        }
    }

    companion object {
        private const val CHANNEL = "playback"
        private const val NOTIFICATION_ID = 1
        private const val DEFAULT_ART_PX = 512
        private val CUSTOM_ACTIONS = setOf("favorite", "repeat", "shuffle")
        const val ACTION_PLAY_PAUSE = "musix.android.PLAY_PAUSE"
        const val ACTION_NEXT = "musix.android.NEXT"
        const val ACTION_PREVIOUS = "musix.android.PREVIOUS"

        @Volatile private var current = MediaState()

        /** O que está tocando agora (vazio com o app fechado). */
        val state: MediaState get() = if (instance != null) current else MediaState()

        /** A capa da faixa atual, ou o logo quando ela não tem (null com o app fechado). */
        val cover: Bitmap? get() = instance?.let { it.artwork ?: it.defaultArtwork }
        @Volatile private var instance: MediaService? = null

        /** Chamado pela ponte a cada mudança de faixa, estado ou posição. */
        fun update(context: Context, state: MediaState) {
            current = state
            val running = instance
            if (running != null) {
                android.os.Handler(android.os.Looper.getMainLooper()).post { running.render() }
            } else if (state.hasTrack) {
                // Só dá para iniciar com o app aberto; se o sistema recusar, seguimos sem controles.
                runCatching { context.startForegroundService(Intent(context, MediaService::class.java)) }
            }
        }

        fun stop(context: Context) {
            current = MediaState()
            context.stopService(Intent(context, MediaService::class.java))
        }
    }
}
