// Media Session para o WebView do Android, que não tem navigator.mediaSession.
// Repassa título, capa, estado e posição ao serviço nativo (tela de bloqueio, notificação, fone e carro)
// e entrega de volta os comandos (play, pause, anterior, próxima, seekto) aos handlers do cliente.
(function () {
  if (window.__musixMediaSession) return
  var bridge = window.MusixAndroid
  if (!bridge || !bridge.mediaUpdate) return
  window.__musixMediaSession = true

  function MediaMetadata(init) {
    init = init || {}
    this.title = init.title || ''
    this.artist = init.artist || ''
    this.album = init.album || ''
    this.artwork = init.artwork || []
  }
  window.MediaMetadata = MediaMetadata

  var handlers = {}
  var state = { metadata: null, playbackState: 'none', position: {} }

  function activeAudio() {
    var list = document.querySelectorAll('audio')
    for (var i = 0; i < list.length; i++) if (!list[i].paused) return list[i]
    return null
  }

  function push() {
    var m = state.metadata || {}
    var art = ''
    var artwork = m.artwork || []
    if (artwork.length) art = artwork[artwork.length - 1].src || ''
    var audio = activeAudio()
    var position = audio ? audio.currentTime : state.position.position || 0
    var duration = audio && isFinite(audio.duration) ? audio.duration : state.position.duration || 0
    bridge.mediaUpdate(
      JSON.stringify({
        title: m.title || '',
        artist: m.artist || '',
        album: m.album || '',
        artwork: art ? new URL(art, location.href).href : '',
        playing: state.playbackState === 'playing',
        position: position,
        duration: duration,
      })
    )
  }

  var session = {
    get metadata() { return state.metadata },
    set metadata(value) { state.metadata = value; push() },
    get playbackState() { return state.playbackState },
    set playbackState(value) { state.playbackState = value; push() },
    setActionHandler: function (action, handler) { handlers[action] = handler },
    setPositionState: function (position) { state.position = position || {}; push() },
  }
  Object.defineProperty(navigator, 'mediaSession', { value: session, configurable: true })

  window.__musixMediaAction = function (action, arg) {
    var handler = handlers[action]
    if (handler) handler(action === 'seekto' ? { seekTime: arg } : {})
  }

  // A posição anda sozinha no sistema; reenviamos de vez em quando e a cada seek ou pausa.
  setInterval(function () { if (state.playbackState === 'playing') push() }, 5000)
  ;['seeked', 'pause', 'play'].forEach(function (name) {
    document.addEventListener(name, function () { if (state.metadata) push() }, true)
  })
})()
