package musix.android.media

import org.json.JSONObject

/** O que o cliente web diz estar tocando (vem de navigator.mediaSession, via assets/mediasession.js). */
data class MediaState(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artwork: String = "",
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    /** O cliente expõe window.__musixShell: dá para mostrar os botões extras. */
    val shell: Boolean = false,
    val favorite: Boolean = false,
    /** "none", "all" ou "one", como o botão de repetir do MUSIX. */
    val repeat: String = "none",
) {
    val hasTrack get() = title.isNotEmpty()

    companion object {
        fun fromJson(json: String): MediaState? = runCatching {
            val o = JSONObject(json)
            MediaState(
                title = o.optString("title"),
                artist = o.optString("artist"),
                album = o.optString("album"),
                artwork = o.optString("artwork"),
                playing = o.optBoolean("playing"),
                positionMs = (o.optDouble("position", 0.0) * 1000).toLong().coerceAtLeast(0),
                durationMs = (o.optDouble("duration", 0.0) * 1000).toLong().coerceAtLeast(0),
                shell = o.optBoolean("shell"),
                favorite = o.optBoolean("favorite"),
                repeat = o.optString("repeat", "none"),
            )
        }.getOrNull()
    }
}
