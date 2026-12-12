package musix.android.media

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.service.dreams.DreamService
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import musix.android.R

/**
 * Protetor de tela (tablet no suporte, carregando): capa grande, faixa e artista sobre #111.
 * Ativar em Configurações > Tela > Protetor de tela > MUSIX. Toque na tela para sair.
 */
class NowPlayingDream : DreamService() {
    private lateinit var cover: ImageView
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var root: LinearLayout
    private var shownCover: Bitmap? = null
    private var step = 0

    private val tick = object : Runnable {
        override fun run() {
            render()
            root.postDelayed(this, TICK_MS)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = GradientDrawable().apply { cornerRadius = dp(16f) }
        }
        title = text(28f, Color.parseColor("#ECECEC"))
        artist = text(18f, Color.parseColor("#B8B8B8"))
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val size = (minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels) * 0.55f).toInt()
            addView(cover, LinearLayout.LayoutParams(size, size))
            addView(title, LinearLayout.LayoutParams(size + size / 2, WRAP_CONTENT).apply { topMargin = dp(24f).toInt() })
            addView(artist, LinearLayout.LayoutParams(size + size / 2, WRAP_CONTENT).apply { topMargin = dp(6f).toInt() })
        }
        setContentView(
            FrameLayout(this).apply {
                setBackgroundColor(Color.parseColor("#111111"))
                addView(root, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
            },
        )
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        root.post(tick)
    }

    override fun onDreamingStopped() {
        root.removeCallbacks(tick)
        super.onDreamingStopped()
    }

    private fun render() {
        val s = MediaService.state
        title.text = s.title.ifEmpty { getString(R.string.app_name) }
        artist.text = s.artist
        val bitmap = MediaService.cover
        if (bitmap !== shownCover) {
            shownCover = bitmap
            if (bitmap != null) cover.setImageBitmap(bitmap) else cover.setImageResource(R.drawable.ic_launcher_foreground)
        }
        // Desloca o bloco devagar para não marcar a tela.
        step = (step + 1) % DRIFT.size
        root.translationX = dp(DRIFT[step].first)
        root.translationY = dp(DRIFT[step].second)
    }

    private fun text(size: Float, color: Int) = TextView(this).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        gravity = Gravity.CENTER
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    companion object {
        private const val TICK_MS = 2_000L
        /** Uma volta a cada ~10 min: 300 passos de 2 s, deslocamento de até 24 dp. */
        private val DRIFT = List(300) { i ->
            val a = i * 2 * Math.PI / 300
            (24 * Math.cos(a)).toFloat() to (24 * Math.sin(2 * a)).toFloat()
        }
    }
}
