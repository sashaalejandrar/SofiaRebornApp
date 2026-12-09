package site.mannysys.sofiareborn.ui

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

/** Autoupdater: consulta GitHub Releases del repo de la app y descarga el APK. */
object Updater {
    const val REPO = "sashaalejandrar/SofiaRebornApp"
    const val CURRENT = "1.1.0"

    data class Release(val version: String, val apkUrl: String, val notes: String)

    fun check(context: Context, cb: (Release?) -> Unit) {
        thread {
            try {
                val url = java.net.URL("https://api.github.com/repos/$REPO/releases/latest")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "SofiaRebornApp")
                conn.connectTimeout = 10000; conn.readTimeout = 15000
                val text = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(text)
                val tag = json.optString("tag_name", "").trimStart('v')
                var apk = ""
                val assets = json.optJSONArray("assets")
                for (i in 0 until (assets?.length() ?: 0)) {
                    val a = assets!!.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url"); break }
                }
                if (apk.isNotEmpty() && tag.isNotEmpty()) {
                    val r = Release(tag, apk, json.optString("body", "").take(2000))
                    android.os.Handler(android.os.Looper.getMainLooper()).post { cb(r) }
                    return@thread
                }
            } catch (_: Exception) {}
            android.os.Handler(android.os.Looper.getMainLooper()).post { cb(null) }
        }
    }

    fun isNewer(remote: String): Boolean {
        fun parts(v: String) = v.trimStart('v','V').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(remote); val b = parts(CURRENT)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun download(context: Context, release: Release, cb: (Boolean) -> Unit) {
        try {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
            val file = File(dir, "SofiaReborn-${release.version}.apk")
            val req = DownloadManager.Request(Uri.parse(release.apkUrl))
                .setTitle("Sofia Reborn ${release.version}")
                .setDescription("Descargando actualización…")
                .setDestinationUri(Uri.fromFile(file))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val id = dm.enqueue(req)
            context.getSharedPreferences("sofia_updater", Context.MODE_PRIVATE).edit()
                .putLong("dl_id", id).putString("dl_version", release.version).apply()
            cb(true)
        } catch (e: Exception) { cb(false) }
    }

    fun installApk(context: Context, version: String) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
        val file = File(dir, "SofiaReborn-$version.apk")
        if (!file.exists()) return
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); context.startActivity(i); return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(i)
    }

    /** Llamado por UpdateReceiver cuando DownloadManager termina una descarga. */
    fun onDownloadComplete(context: Context) {
        val prefs = context.getSharedPreferences("sofia_updater", Context.MODE_PRIVATE)
        val id = prefs.getLong("dl_id", -1L)
        val version = prefs.getString("dl_version", null) ?: return
        if (id < 0) return
        try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                if (c.moveToFirst() &&
                    c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL) {
                    installApk(context, version)
                }
            }
        } catch (_: Exception) {}
    }

    fun maybeNotify(context: Context) {
        val prefs = context.getSharedPreferences("sofia_updater", Context.MODE_PRIVATE)
        val last = prefs.getLong("last_check", 0L)
        if (System.currentTimeMillis() - last < 12 * 60 * 60 * 1000L) return
        prefs.edit().putLong("last_check", System.currentTimeMillis()).apply()
        check(context) { r ->
            if (r != null && isNewer(r.version)) {
                android.app.AlertDialog.Builder(context)
                    .setTitle("Actualización disponible — v${r.version}")
                    .setMessage(buildString {
                        append("Sofia Reborn v${r.version} está lista.\n")
                        val notes = r.notes.trim()
                        if (notes.isNotEmpty()) append("\n$notes\n")
                        append("\n¿Descargar e instalar ahora?")
                    })
                    .setPositiveButton("Descargar") { _, _ ->
                        SoundFx.play("coin")
                        download(context, r) { ok -> if (ok) android.widget.Toast.makeText(context, "Descarga iniciada", android.widget.Toast.LENGTH_LONG).show() }
                    }
                    .setNegativeButton("Luego", null)
                    .show()
            }
        }
    }
}
