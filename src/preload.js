const { contextBridge, ipcRenderer } = require('electron')

contextBridge.exposeInMainWorld('SofiaDesktop', {
  version: () => ipcRenderer.invoke('sofia:version'),
  platform: process.platform,
  checkUpdate: () => ipcRenderer.invoke('sofia:check-update'),
  installUpdate: () => ipcRenderer.invoke('sofia:install-update'),
  downloadUpdate: () => ipcRenderer.invoke('sofia:download-update'),
  onUpdateAvailable: (cb) => ipcRenderer.on('sofia:update-available', (_e, v, n) => cb(v, n)),
  onUpdateDownloaded: (cb) => ipcRenderer.on('sofia:update-downloaded', (_e, v) => cb(v)),
  onUpdateProgress: (cb) => ipcRenderer.on('sofia:update-progress', (_e, p) => cb(p)),
  fx: (fn) => ipcRenderer.invoke('sofia:fx', fn),
})
