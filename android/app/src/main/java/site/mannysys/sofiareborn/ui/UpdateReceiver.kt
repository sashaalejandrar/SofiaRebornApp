package site.mannysys.sofiareborn.ui

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Al terminar la descarga del APK de actualización, ofrece instalarlo. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        Updater.onDownloadComplete(context)
    }
}
