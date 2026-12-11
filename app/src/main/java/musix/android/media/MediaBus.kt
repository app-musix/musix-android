package musix.android.media

/** Comandos que vêm do sistema (tela de bloqueio, fone, carro) e vão para a página do cliente. */
object MediaBus {
    @Volatile var sink: ((action: String, seekSeconds: Double?) -> Unit)? = null

    fun send(action: String, seekSeconds: Double? = null) {
        sink?.invoke(action, seekSeconds)
    }
}
