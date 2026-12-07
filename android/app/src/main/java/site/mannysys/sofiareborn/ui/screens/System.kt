package site.mannysys.sofiareborn.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject
import site.mannysys.sofiareborn.BuildConfig
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

// ---------- Catálogo de módulos (los 39 de la web) ----------
data class Module(val title: String, val icon: String, val desc: String, val route: String?)

val MODULES = listOf(
    Module("Resumen", "🏠", "Centro de control: balance, consejos y accesos", "home"),
    Module("Movimientos", "🧾", "Todos tus gastos e ingresos", "movements"),
    Module("Cuentas", "🏦", "Bancos, efectivo y billeteras", null),
    Module("Tarjetas", "💳", "Tarjetas de crédito y débito", null),
    Module("Presupuestos", "📊", "Límites por categoría", "budgets"),
    Module("Metas", "🎯", "Ahorro con propósito", "goals"),
    Module("Deudas", "📉", "Lo que debes y pagos", null),
    Module("Préstamos", "🤝", "Préstamos que das y recibes", null),
    Module("Pagos programados", "📅", "Vencimientos del mes", null),
    Module("Suscripciones", "🔁", "Gastos recurrentes", null),
    Module("Gastos recurrentes", "♻️", "Fijos mensuales", null),
    Module("Facturas", "🧾", "Facturas y cobros", null),
    Module("Agenda", "🗓️", "Calendario financiero", null),
    Module("Notas", "📝", "Apuntes rápidos", null),
    Module("Lista de compras", "🛒", "Supermercado ordenado", null),
    Module("Inventario", "📦", "Lo que tienes en casa", null),
    Module("Productos", "🏷️", "Precios de referencia", null),
    Module("Wishlist", "💫", "Deseos y antojos", null),
    Module("Seguros", "🛡️", "Pólizas y coberturas", null),
    Module("Activos", "💎", "Patrimonio y bienes", null),
    Module("Patrimonio", "📈", "Balance neto completo", null),
    Module("Negocio", "🏢", "Finanzas del negocio", null),
    Module("Envelopes", "✉️", "Sobres de presupuesto", null),
    Module("Equivalencias", "🔄", "Conversión de monedas", null),
    Module("Importar", "📥", "Excel/CSV a movimientos", null),
    Module("Reportes", "📑", "Análisis del mes", null),
    Module("Mercado", "📰", "Noticias económicas", null),
    Module("Compra inteligente", "🔍", "Analiza antes de comprar", null),
    Module("Hormiga", "🐜", "Ahorro hormiga diario", null),
    Module("Reto del mes", "🏆", "Desafío de ahorro", null),
    Module("Rutinas", "✅", "Hábitos que suman XP", null),
    Module("Emergencia", "🚨", "Fondo de emergencia", null),
    Module("Fondo emergencia", "🛟", "Meta de protección", null),
    Module("Sofi IA", "🦊", "Asistente con tus datos", "sofi"),
    Module("Ajustes", "⚙️", "Perfil, tema y seguridad", "settings"),
)

@Composable
fun ModulesScreen(nav: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Todos los módulos", color = Brand.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text("Lo que tiene la web, en tu bolsillo", color = Brand.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 100.dp)) {
            items(MODULES) { m ->
                Card(onClick = {
                    SoundFx.play("click")
                    when (m.route) {
                        "home" -> nav("home"); "movements" -> nav("movements"); "budgets" -> nav("budgets"); "goals" -> nav("goals"); "sofi" -> nav("sofi"); "settings" -> nav("settings")
                        else -> nav("web?m=" + java.net.URLEncoder.encode(m.title, "UTF-8"))
                    }
                }, colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(Brush.radialGradient(listOf(Brand.Violet.copy(alpha = 0.4f), Brand.Cyan.copy(alpha = 0.15f))), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Text(m.icon, fontSize = 20.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.title, color = Brand.Text, fontWeight = FontWeight.SemiBold)
                            Text(m.desc, color = Brand.Muted, fontSize = 11.sp, maxLines = 1)
                        }
                        Text(if (m.route != null) "★" else "↗", color = if (m.route != null) Brand.Cyan else Brand.Muted, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

// ---------- WebView con sesión inyectada (cobertura total de módulos) ----------
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun WebScreen(module: String?, onBack: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var progress by remember { mutableIntStateOf(0) }
    var web by remember { mutableStateOf<WebView?>(null) }

    Column(Modifier.fillMaxSize().background(Brand.Bg)) {
        // barra superior estilo app
        Row(Modifier.fillMaxWidth().background(Brand.Surface).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { SoundFx.play("click"); onBack() }) { Text("‹ App", color = Brand.Cyan, fontWeight = FontWeight.Bold) }
            Text(module?.let { "Módulo: " + java.net.URLDecoder.decode(it, "UTF-8") } ?: "Sofia Reborn Web", color = Brand.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
            Text("v${BuildConfig.VERSION_NAME}", color = Brand.Muted, fontSize = 11.sp)
        }
        if (loading) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().height(3.dp), color = Brand.Cyan, trackColor = Brand.Border)
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.userAgentString = settings.userAgentString + " SofiaRebornApp/${BuildConfig.VERSION_NAME}"
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress; loading = newProgress < 100
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            loading = true
                            // inyectar sesión Sofia en localStorage antes de que la SPA lea auth
                            injectSession(view)
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            injectSession(view)
                        }
                        override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                            val u = request?.url?.toString() ?: return false
                            return if (u.startsWith(Api.SITE) || u.startsWith("https://sofiareborn.mannysys.site")) false else { android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u)).also { ctx.startActivity(it) }; true }
                        }
                    }
                    web = this
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { w -> if (w.url == null) w.loadUrl(Api.SITE + "/login") },
        )
    }
}

private fun injectSession(w: WebView?) {
    val tok = Api.token ?: return
    val user = Api.userJson?.replace("\\", "\\\\")?.replace("'", "\\'") ?: "{}"
    val js = """
        try {
          localStorage.setItem('sofia_reborn_token', '$tok');
          localStorage.setItem('sofia_reborn_user', '$user');
        } catch(e) {}
    """.trimIndent()
    w?.evaluateJavascript(js, null)
}

// ---------- Ajustes ----------
@Composable
fun SettingsScreen(onLogout: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var sounds by remember { mutableStateOf(SoundFx.enabled) }
    var updateInfo by remember { mutableStateOf<String?>(null) }
    var updateRel by remember { mutableStateOf<Updater.Release?>(null) }
    var showUpdate by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ajustes", color = Brand.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)

        SectionCard("Perfil") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SofiAvatar("idle", 54)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(userName(), color = Brand.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(Api.userJson?.let { runCatching { JSONObject(it).optString("email") }.getOrNull() } ?: "", color = Brand.Muted, fontSize = 12.sp)
                }
            }
        }

        SectionCard("Apariencia y sonido") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Efectos de sonido", color = Brand.Text, fontWeight = FontWeight.SemiBold)
                    Text("Clicks, fanfarrias y monedas", color = Brand.Muted, fontSize = 11.sp)
                }
                Switch(checked = sounds, onCheckedChange = { sounds = it; SoundFx.enabled = it; if (it) SoundFx.play("success") }, colors = SwitchDefaults.colors(checkedTrackColor = Brand.Violet))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Click" to "click", "Éxito" to "success", "Error" to "error", "Moneda" to "coin", "Level up" to "levelup").forEach { (label, snd) ->
                    SuggestionChip(label) { SoundFx.play(snd) }
                }
            }
        }

        SectionCard("Versión y actualizaciones") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Sofia Reborn v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = Brand.Text, fontWeight = FontWeight.SemiBold)
                    Text(updateInfo ?: "App dedicada · Windows + Android", color = Brand.Muted, fontSize = 11.sp)
                }
                OutlinedButton(onClick = {
                    SoundFx.play("whoosh"); updateInfo = "Buscando…"
                    Updater.check(ctx) { r ->
                        if (r == null) updateInfo = "Sin conexión o sin releases"
                        else if (Updater.isNewer(r.version)) { updateRel = r; showUpdate = true; updateInfo = "v${r.version} disponible" }
                        else { updateInfo = "Estás al día (v${r.version} es la última)"; SoundFx.play("success") }
                    }
                }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Buscar update", fontSize = 12.sp) }
            }
        }

        SectionCard("Sesión") {
            GradientButton("Cerrar sesión", {
                SoundFx.play("whoosh"); Api.logout(); onLogout()
            }, Modifier.fillMaxWidth(), "⏻")
        }

        Text("Sofia Reborn · hecho con 💜 para Honduras", color = Brand.Muted.copy(alpha = 0.5f), fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
    }

    if (showUpdate && updateRel != null) {
        SofiaDialog(onDismiss = { showUpdate = false }, title = "Actualización v${updateRel!!.version}", confirmText = "Descargar", onConfirm = {
            SoundFx.play("coin"); Updater.download(ctx, updateRel!!) { ok ->
                if (ok) updateInfo = "Descarga iniciada — instala al terminar"
            }
        }, dismissText = "Luego") {
            Text(updateRel!!.notes.ifBlank { "Nueva versión disponible." }, color = Brand.Muted, fontSize = 13.sp, maxLines = 6)
        }
    }
}
