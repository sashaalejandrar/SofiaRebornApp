const { contextBridge, ipcRenderer } = require('electron')

contextBridge.exposeInMainWorld('SofiaDesktop', {
  version: () => ipcRenderer.invoke('sofia:version'),
  platform: process.platform,
  checkUpdate: () => ipcRenderer.invoke('sofia:check-update'),
  installUpdate: () => ipcRenderer.invoke('sofia:install-update'),
  onUpdateAvailable: (cb) => ipcRenderer.on('sofia:update-available', (_e, v) => cb(v)),
  onUpdateDownloaded: (cb) => ipcRenderer.on('sofia:update-downloaded', (_e, v) => cb(v)),
  fx: (fn) => ipcRenderer.invoke('sofia:fx', fn),
})
