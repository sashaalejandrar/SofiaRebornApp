// Sofia Reborn — shell Electron.
// Carga la SPA en producción (siempre la versión más reciente) con
// autoupdater, sonidos/efectos y puente nativo mínimo.
const { app, BrowserWindow, shell, ipcMain, Menu } = require('electron')
const path = require('path')
const fs = require('fs')

const IS_DEV = !app.isPackaged
const SITE = process.env.SOFIA_SITE || 'https://sofiareborn.mannysys.site'

let win = null
let fxSource = ''
let pendingUpdate = null
let updateSent = false

function pushUpdate() {
  if (!win || updateSent || !pendingUpdate) return
  if (pendingUpdate.ready) win.webContents.send('sofia:update-downloaded', pendingUpdate.version)
  else win.webContents.send('sofia:update-available', pendingUpdate.version, pendingUpdate.notes)
  updateSent = true
}

function boundsFile() { return path.join(app.getPath('userData'), 'window-state.json') }
function loadBounds() {
  try { return JSON.parse(fs.readFileSync(boundsFile(), 'utf8')) } catch { return null }
}
function saveBounds() {
  try {
    if (win && !win.isDestroyed() && !win.isMinimized() && win.isVisible()) {
      fs.writeFileSync(boundsFile(), JSON.stringify(win.getBounds()))
    }
  } catch {}
}

function loadFx() {
  try { fxSource = fs.readFileSync(path.join(__dirname, 'fx.js'), 'utf8') } catch { fxSource = '' }
}

function createWindow() {
  const saved = loadBounds() || {}
  win = new BrowserWindow({
    width: 1360,
    height: 860,
    ...saved,
    minWidth: 1024,
    minHeight: 640,
    title: 'Sofia Reborn',
    backgroundColor: '#090617',
    icon: path.join(__dirname, '..', 'build', 'icon.png'),
    autoHideMenuBar: true,
    show: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false,
      spellcheck: true,
    },
  })

  win.once('ready-to-show', () => win.show())
  win.on('close', saveBounds)

  win.webContents.on('before-input-event', (e, input) => {
    if (input.type !== 'keyDown') return
    const k = input.key.length === 1 ? input.key.toLowerCase() : input.key
    const wc = win.webContents
    if (k === 'F11') { win.setFullScreen(!win.isFullScreen()); e.preventDefault() }
    else if (k === 'r' && input.control && !input.shift && !input.alt) { wc.reload(); e.preventDefault() }
    else if (input.control && (k === '=' || k === '+')) { wc.setZoomLevel(wc.getZoomLevel() + 0.5); e.preventDefault() }
    else if (input.control && k === '-') { wc.setZoomLevel(wc.getZoomLevel() - 0.5); e.preventDefault() }
    else if (input.control && k === '0') { wc.setZoomLevel(0); e.preventDefault() }
  })

  win.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith(SITE)) return { action: 'allow' }
    shell.openExternal(url)
    return { action: 'deny' }
  })

  win.webContents.on('did-finish-load', () => {
    if (fxSource) win.webContents.executeJavaScript(fxSource).catch(() => {})
    setTimeout(pushUpdate, 600)
  })

  win.webContents.on('render-process-gone', (_e, details) => {
    if (details.reason === 'crashed' || details.reason === 'oom') {
      setTimeout(() => { if (win && !win.isDestroyed()) win.loadURL(SITE).catch(() => {}) }, 800)
    }
  })

  win.webContents.on('did-fail-load', (_e, code, _desc, url) => {
    if (code === -3 || url === 'about:blank') return
    if (!url.startsWith(SITE)) return
    win?.loadFile(path.join(__dirname, 'offline.html')).catch(() => {})
  })

  win.loadURL(SITE)
}

// ---------- updater ----------
function initUpdater() {
  if (IS_DEV) return
  try {
    const { autoUpdater } = require('electron-updater')
    autoUpdater.autoDownload = false
    autoUpdater.on('update-available', (info) => {
      pendingUpdate = { version: info.version, notes: info.releaseNotes, ready: false }
      updateSent = false
      pushUpdate()
    })
    autoUpdater.on('update-downloaded', (info) => {
      pendingUpdate = { version: info.version, notes: info.releaseNotes, ready: true }
      updateSent = false
      pushUpdate()
    })
    autoUpdater.on('download-progress', (p) => {
      win?.webContents.send('sofia:update-progress', Math.round(p.percent))
    })
    autoUpdater.on('error', () => {})
    setTimeout(() => autoUpdater.checkForUpdates().catch(() => {}), 8000)
    setInterval(() => autoUpdater.checkForUpdates().catch(() => {}), 6 * 60 * 60 * 1000)
  } catch { /* electron-updater no disponible en dev */ }
}

ipcMain.handle('sofia:version', () => app.getVersion())
ipcMain.handle('sofia:check-update', async () => {
  try {
    const { autoUpdater } = require('electron-updater')
    const r = await autoUpdater.checkForUpdates()
    return { ok: true, version: r?.updateInfo?.version ?? null }
  } catch (e) { return { ok: false, error: String(e) } }
})
ipcMain.handle('sofia:install-update', () => {
  try { require('electron-updater').autoUpdater.quitAndInstall() } catch {}
})
ipcMain.handle('sofia:download-update', () => {
  try { require('electron-updater').autoUpdater.downloadUpdate() } catch {}
})
ipcMain.handle('sofia:fx', (_e, fn) => {
  if (!win || typeof fn !== 'string') return
  const safe = /^[a-zA-Z]+$/.test(fn) ? fn : 'noop'
  win.webContents.executeJavaScript(`window.SofiaFx && window.SofiaFx.${safe} && window.SofiaFx.${safe}()`).catch(() => {})
})

function buildMenu() {
  Menu.setApplicationMenu(Menu.buildFromTemplate([
    { label: 'Archivo', submenu: [
      { role: 'reload' }, { role: 'forceReload' },
      { type: 'separator' },
      { role: 'resetZoom' }, { role: 'zoomIn' }, { role: 'zoomOut' },
      { type: 'separator' },
      { role: 'togglefullscreen' },
      { type: 'separator' },
      { role: 'quit' },
    ]},
    { role: 'editMenu' },
    { role: 'viewMenu' },
    { label: 'Ayuda', submenu: [
      { label: 'Sitio web', click: () => shell.openExternal(SITE) },
      { type: 'separator' },
      { role: 'about' },
    ]},
  ]))
}

const gotLock = app.requestSingleInstanceLock()
if (!gotLock) {
  app.quit()
} else {
  app.on('second-instance', () => {
    if (win) { if (win.isMinimized()) win.restore(); win.focus() }
  })
  app.whenReady().then(() => {
    loadFx()
    buildMenu()
    createWindow()
    initUpdater()
    app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow() })
  })
  app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit() })
}
