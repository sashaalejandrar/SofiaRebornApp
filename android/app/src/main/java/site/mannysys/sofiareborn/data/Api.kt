package site.mannysys.sofiareborn.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Cliente de la API Sofia (mismo contrato que api.php/web). */
object Api {
    const val BASE = "https://sofiareborn.mannysys.site/api.php"
    const val SITE = "https://sofiareborn.mannysys.site"
    const val APRENDE_API = "https://aprender.sofiareborn.mannysys.site/api.php"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private lateinit var prefs: android.content.SharedPreferences
    private var appContext: Context? = null
    fun init(ctx: Context) {
        appContext = ctx.applicationContext
        prefs = ctx.getSharedPreferences("sofia", Context.MODE_PRIVATE)
    }

    var token: String?
        get() = prefs.getString("token", null)
        set(v) = prefs.edit().putString("token", v).apply()

    var userJson: String?
        get() = prefs.getString("user", null)
        set(v) = prefs.edit().putString("user", v).apply()

    fun logout() { prefs.edit().remove("token").remove("user").apply() }

    class ApiError(val status: Int, message: String) : Exception(message)

    private fun buildUrl(action: String, params: Map<String, String> = emptyMap()): String {
        val sb = StringBuilder(BASE).append("?action=").append(action)
        params.forEach { (k, v) -> sb.append('&').append(k).append('=').append(java.net.URLEncoder.encode(v, "UTF-8")) }
        token?.let { sb.append("&token=").append(it) }
        return sb.toString()
    }

    suspend fun get(action: String, params: Map<String, String> = emptyMap()): JSONObject =
        call(buildUrl(action, params), null, "GET")

    suspend fun post(action: String, body: JSONObject? = null, params: Map<String, String> = emptyMap()): JSONObject =
        call(buildUrl(action, params), body?.toString(), "POST")

    /** POST multipart/form-data (para subir archivos, ej. xlsx_import_preview). */
    suspend fun postFile(action: String, fileUri: android.net.Uri, fileName: String, fields: Map<String, String> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            val ctx = appContext ?: throw ApiError(0, "App no inicializada")
            val body = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
            fields.forEach { (k, v) -> body.addFormDataPart(k, v) }
            val bytes = ctx.contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
                ?: throw ApiError(0, "No se pudo leer el archivo")
            body.addFormDataPart("file", fileName, bytes.toRequestBody("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet".toMediaType()))
            val rb = Request.Builder().url(buildUrl(action)).header("X-Requested-With", "XMLHttpRequest")
            token?.let { rb.header("Authorization", "Bearer $it") }
            client.newCall(rb.post(body.build()).build()).execute().use { res ->
                val text = res.body?.string() ?: "{}"
                val json = try { JSONObject(text) } catch (e: Exception) { throw ApiError(res.code, "Respuesta inválida") }
                if (!res.isSuccessful) throw ApiError(res.code, json.optString("error", "Error ${res.code}"))
                json
            }
        }

    private suspend fun call(url: String, body: String?, method: String): JSONObject = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url(url)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Content-Type", "application/json")
        token?.let { rb.header("Authorization", "Bearer $it") }
        val req = when (method) {
            "GET" -> rb.get().build()
            else -> rb.method(method, (body ?: "{}").toRequestBody("application/json".toMediaType())).build()
        }
        client.newCall(req).execute().use { res ->
            val text = res.body?.string() ?: "{}"
            val json = try { JSONObject(text) } catch (e: Exception) { throw ApiError(res.code, "Respuesta inválida") }
            if (!res.isSuccessful) throw ApiError(res.code, json.optString("error", "Error ${res.code}"))
            json
        }
    }

    // ---------- helpers de parseo ----------
    fun JSONArrayOf(json: JSONObject?, key: String): org.json.JSONArray = json?.optJSONArray(key) ?: org.json.JSONArray()

    fun money(n: Any?): String {
        val v = when (n) {
            is Number -> n.toDouble()
            is String -> n.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
        return "L " + java.text.NumberFormat.getNumberInstance(java.util.Locale("es", "HN")).apply {
            minimumFractionDigits = 2; maximumFractionDigits = 2
        }.format(v)
    }

    fun fmtDate(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        return try {
            val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(iso.take(10)) ?: return iso.take(10)
            java.text.SimpleDateFormat("dd MMM", java.util.Locale("es", "HN")).format(d)
        } catch (e: Exception) { iso.take(10) }
    }
}
