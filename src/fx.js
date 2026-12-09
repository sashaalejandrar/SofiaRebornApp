// SofiaFx — capa de efectos/sonidos inyectada por el shell Electron.
// WebAudio puro: clicks suaves, fanfarrias, errores. Confetti en canvas.
// Se auto-inicializa una sola vez. Todo es sutil y respeta un mute global.
(function () {
  if (window.__SofiaFxLoaded) return
  window.__SofiaFxLoaded = true

  var AC = null
  var muted = false
  try { muted = localStorage.getItem('sofia_fx_mute') === '1' } catch (e) {}

  function ctx() {
    if (!AC) { try { AC = new (window.AudioContext || window.webkitAudioContext)() } catch (e) {} }
    if (AC && AC.state === 'suspended') AC.resume().catch(function () {})
    return AC
  }

  function tone(freq, dur, type, vol, delay, slideTo) {
    if (muted) return
    var ac = ctx(); if (!ac) return
    var t0 = ac.currentTime + (delay || 0)
    var o = ac.createOscillator(), g = ac.createGain()
    o.type = type || 'sine'
    o.frequency.setValueAtTime(freq, t0)
    if (slideTo) o.frequency.exponentialRampToValueAtTime(slideTo, t0 + dur)
    g.gain.setValueAtTime(0.0001, t0)
    g.gain.exponentialRampToValueAtTime(vol || 0.06, t0 + 0.015)
    g.gain.exponentialRampToValueAtTime(0.0001, t0 + dur)
    o.connect(g); g.connect(ac.destination)
    o.start(t0); o.stop(t0 + dur + 0.05)
  }

  function noise(dur, vol, delay) {
    if (muted) return
    var ac = ctx(); if (!ac) return
    var t0 = ac.currentTime + (delay || 0)
    var len = Math.floor(ac.sampleRate * dur)
    var buf = ac.createBuffer(1, len, ac.sampleRate)
    var d = buf.getChannelData(0)
    for (var i = 0; i < len; i++) d[i] = (Math.random() * 2 - 1) * (1 - i / len)
    var s = ac.createBufferSource(); s.buffer = buf
    var g = ac.createGain(); g.gain.value = vol || 0.04
    s.connect(g); g.connect(ac.destination); s.start(t0)
  }

  var lastClick = 0
  function click() {
    var now = Date.now()
    if (now - lastClick < 60) return
    lastClick = now
    tone(660, 0.06, 'triangle', 0.035)
  }
  function success() {
    tone(523, 0.14, 'sine', 0.07, 0)
    tone(659, 0.14, 'sine', 0.07, 0.11)
    tone(784, 0.22, 'sine', 0.08, 0.22)
  }
  function error() { tone(220, 0.18, 'sawtooth', 0.045); tone(180, 0.22, 'sawtooth', 0.04, 0.1) }
  function levelup() {
    var seq = [523, 659, 784, 1047, 784, 1047]
    seq.forEach(function (f, i) { tone(f, 0.16, 'triangle', 0.06, i * 0.09) })
    confetti(60)
  }
  function coin() { tone(988, 0.08, 'square', 0.03); tone(1319, 0.18, 'square', 0.03, 0.07) }
  function whoosh() { noise(0.25, 0.03) }

  // ---------- confetti ----------
  var cv = null, cctx = null, parts = [], rafId = 0
  function confetti(n) {
    if (muted && n > 200) return
    if (!cv) {
      cv = document.createElement('canvas')
      cv.style.cssText = 'position:fixed;inset:0;width:100vw;height:100vh;pointer-events:none;z-index:2147483647'
      document.body.appendChild(cv)
      cctx = cv.getContext('2d')
      window.addEventListener('resize', function () { cv.width = innerWidth; cv.height = innerHeight })
    }
    cv.width = innerWidth; cv.height = innerHeight
    var colors = ['#8B3DFF', '#21D7F2', '#E34BFF', '#36D6A0', '#FFC857', '#F7F2FF']
    for (var i = 0; i < n; i++) {
      parts.push({
        x: innerWidth / 2 + (Math.random() - 0.5) * innerWidth * 0.5,
        y: innerHeight * 0.35,
        vx: (Math.random() - 0.5) * 9,
        vy: -Math.random() * 9 - 3,
        w: 5 + Math.random() * 6, h: 8 + Math.random() * 8,
        r: Math.random() * Math.PI,
        vr: (Math.random() - 0.5) * 0.3,
        c: colors[(Math.random() * colors.length) | 0],
        life: 1
      })
    }
    if (!rafId) tick()
  }
  function tick() {
    rafId = 0
    if (!parts.length) { cctx.clearRect(0, 0, cv.width, cv.height); return }
    cctx.clearRect(0, 0, cv.width, cv.height)
    parts = parts.filter(function (p) { return p.life > 0 && p.y < innerHeight + 30 })
    parts.forEach(function (p) {
      p.vy += 0.28; p.x += p.vx; p.y += p.vy; p.r += p.vr; p.life -= 0.008
      cctx.save(); cctx.globalAlpha = Math.max(p.life, 0)
      cctx.translate(p.x, p.y); cctx.rotate(p.r)
      cctx.fillStyle = p.c; cctx.fillRect(-p.w / 2, -p.h / 2, p.w, p.h)
      cctx.restore()
    })
    rafId = requestAnimationFrame(tick)
  }

  // ---------- observadores de UI ----------
  function init() {
    // clicks suaves en botones (delegado, throttled)
    document.addEventListener('pointerdown', function (e) {
      var t = e.target && e.target.closest && e.target.closest('button, a.btn, [role="button"], .nav-link, .option-btn')
      if (t && !t.disabled) click()
    }, true)

    // sonidos según toasts / mensajes
    var mo = new MutationObserver(function (muts) {
      for (var i = 0; i < muts.length; i++) {
        var nodes = muts[i].addedNodes
        for (var j = 0; j < nodes.length; j++) {
          var n = nodes[j]
          if (n.nodeType !== 1) continue
          var cls = (n.className && n.className.baseVal !== undefined ? n.className.baseVal : n.className) || ''
          cls = String(cls)
          if (/error-box|toast-error|\.error\b/.test(cls)) error()
          else if (/success|toast-ok|xp|level/.test(cls) && /toast|badge|msg|banner|card/.test(cls)) success()
        }
      }
    })
    mo.observe(document.body, { childList: true, subtree: true })

    // atajos: M mute
    document.addEventListener('keydown', function (e) {
      if (e.key === 'm' && e.ctrlKey && e.altKey) { toggleMute() }
    })
  }

  function toggleMute() {
    muted = !muted
    try { localStorage.setItem('sofia_fx_mute', muted ? '1' : '0') } catch (e) {}
    if (!muted) success()
    return muted
  }

  window.SofiaFx = {
    init: init,
    click: click, success: success, error: error,
    coin: coin, levelup: levelup, whoosh: whoosh, confetti: confetti,
    toggleMute: toggleMute, isMuted: function () { return muted }
  }
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init)
  } else init()
})()

// ---------- updater UI (solo en shell Electron) ----------
(function () {
  var d = window.SofiaDesktop
  if (!d) return
  var pending = null

  function el(tag, css, txt) {
    var e = document.createElement(tag)
    if (css) e.style.cssText = css
    if (txt != null) e.textContent = txt
    return e
  }

  function showModal(version, ready, notes) {
    if (document.getElementById('sofia-update-modal')) return
    var ov = el('div', 'position:fixed;inset:0;background:rgba(6,4,18,.72);backdrop-filter:blur(6px);z-index:2147483000;display:flex;align-items:center;justify-content:center;font-family:system-ui,sans-serif')
    ov.id = 'sofia-update-modal'
    var card = el('div', 'width:min(420px,92vw);max-height:88vh;overflow:auto;background:linear-gradient(160deg,#1b1440,#120b2e);border:1px solid rgba(139,92,246,.5);border-radius:20px;padding:26px;color:#efeaff;box-shadow:0 20px 60px rgba(0,0,0,.5)')
    card.appendChild(el('div', 'font-size:34px;text-align:center;margin-bottom:6px', '🚀'))
    card.appendChild(el('h2', 'margin:0 0 6px;font-size:19px;text-align:center', ready ? '¡Actualización lista!' : 'Nueva versión disponible'))
    card.appendChild(el('p', 'margin:0 0 18px;text-align:center;color:#b9a8e8;font-size:13px', 'Sofia Reborn v' + version + (ready ? ' — reinicia para instalar' : ' — descarga e instala para continuar')))
    var noteText = ''
    if (notes) {
      if (Array.isArray(notes)) noteText = notes.map(function (n) { return (n && n.note) ? String(n.note) : String(n) }).join('\n')
      else noteText = String(notes)
    }
    noteText = noteText.trim()
    if (noteText) {
      var formatted = noteText.split('\n').map(function (l) {
        l = l.trim()
        if (!l) return ''
        return l.replace(/^[-*•]\s+/, '• ')
      }).filter(Boolean).join('\n')
      card.appendChild(el('div', 'margin:0 0 14px;padding:10px 12px;border-radius:10px;background:rgba(139,92,246,.12);border:1px solid rgba(139,92,246,.25);color:#d8c9f5;font-size:12px;line-height:1.55;max-height:180px;overflow:auto;white-space:pre-wrap;word-break:break-word', formatted))
    }
    var row = el('div', 'display:flex;gap:10px;justify-content:center')
    var later = el('button', 'padding:10px 18px;border-radius:12px;border:1px solid rgba(255,255,255,.15);background:transparent;color:#cfc4f2;cursor:pointer;font-weight:600', 'Después')
    var act = el('button', 'padding:10px 22px;border-radius:12px;border:none;background:linear-gradient(135deg,#8b5cf6,#22d3ee);color:#fff;cursor:pointer;font-weight:700', ready ? 'Reiniciar e instalar' : 'Descargar')
    later.onclick = function () { ov.remove(); if (window.SofiaFx) SofiaFx.click() }
    act.onclick = function () {
      if (window.SofiaFx) SofiaFx.whoosh()
      if (ready) { d.installUpdate(); return }
      act.textContent = 'Descargando…'; act.disabled = true; later.disabled = true
      barWrap.style.display = 'block'
      if (d.downloadUpdate) d.downloadUpdate()
      else d.checkUpdate()
    }
    row.appendChild(later); row.appendChild(act)
    card.appendChild(row)
    var barWrap = el('div', 'margin-top:14px;height:6px;border-radius:99px;background:rgba(255,255,255,.08);overflow:hidden;display:none')
    var bar = el('div', 'height:100%;width:0%;border-radius:99px;background:linear-gradient(90deg,#8b5cf6,#22d3ee);transition:width .25s ease')
    barWrap.appendChild(bar)
    card.appendChild(barWrap)
    if (d.onUpdateProgress) d.onUpdateProgress(function (p) {
      barWrap.style.display = 'block'
      bar.style.width = Math.max(0, Math.min(100, p)) + '%'
      if (!ready && p >= 100) act.textContent = 'Instalando…'
    })
    ov.appendChild(card)
    ov.addEventListener('click', function (e) { if (e.target === ov) ov.remove() })
    document.body.appendChild(ov)
    if (window.SofiaFx) SofiaFx.levelup()
  }

  d.onUpdateAvailable(function (v, notes) { pending = v; showModal(v, false, notes) })
  d.onUpdateDownloaded(function (v) { showModal(v, true) })
})()
