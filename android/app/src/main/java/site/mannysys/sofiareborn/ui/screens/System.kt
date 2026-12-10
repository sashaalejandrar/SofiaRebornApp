package site.mannysys.sofiareborn.ui.screens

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
import org.json.JSONObject
import site.mannysys.sofiareborn.BuildConfig
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

// ---------- Catálogo de módulos (todos nativos) ----------
data class Module(val title: String, val icon: String, val desc: String, val route: String)

val MODULES = listOf(
    Module("Resumen", "🏠", "Centro de control: balance, consejos y accesos", "home"),
    Module("Movimientos", "🧾", "Todos tus gastos e ingresos", "movements"),
    Module("Cuentas", "🏦", "Bancos, efectivo y billeteras", "accounts"),
    Module("Tarjetas", "💳", "Tarjetas de crédito y débito", "cards"),
    Module("Presupuestos", "📊", "Límites por categoría", "budgets"),
    Module("Metas", "🎯", "Ahorro con propósito", "goals"),
    Module("Deudas", "📉", "Lo que debes y pagos", "debts"),
    Module("Préstamos", "🤝", "Préstamos que das y recibes", "loans"),
    Module("Pagos programados", "📅", "Vencimientos del mes", "scheduled"),
    Module("Suscripciones", "🔁", "Gastos recurrentes", "subscriptions"),
    Module("Gastos recurrentes", "♻️", "Fijos mensuales", "recurring"),
    Module("Facturas", "🧾", "Facturas y cobros", "invoices"),
    Module("Agenda", "🗓️", "Calendario y recordatorios", "agenda"),
    Module("Notas", "📝", "Apuntes rápidos", "notes"),
    Module("Lista de compras", "🛒", "Supermercado ordenado", "shopping"),
    Module("Inventario", "📦", "Lo que tienes en casa", "inventory"),
    Module("Productos", "🏷️", "Precios de referencia", "products"),
    Module("Wishlist", "💫", "Deseos y antojos", "wishlist"),
    Module("Sobres", "✉️", "Reparte tu mes en sobres", "envelopes"),
    Module("Categorías", "🏷️", "Colores y tipos de gasto", "categories"),
    Module("Distribución", "⚖️", "Regla 50/30/20", "allocation"),
    Module("Seguros", "🛡️", "Pólizas y coberturas", "seguros"),
    Module("Activos", "💎", "Patrimonio y bienes", "activos"),
    Module("Patrimonio", "📈", "Balance neto completo", "patrimonio"),
    Module("Negocio", "🏢", "Finanzas del negocio", "negocio"),
    Module("Equivalencias", "🔄", "Tu dinero en cosas reales", "equivalences"),
    Module("Importar", "📥", "Excel a movimientos", "import"),
    Module("Reportes", "📑", "Análisis del mes", "reports"),
    Module("Mercado", "📰", "Noticias y precios", "market"),
    Module("Compra inteligente", "🔍", "Analiza antes de comprar", "purchase"),
    Module("Hormiga", "🐜", "Ahorro hormiga diario", "hormiga"),
    Module("Reto 52 semanas", "🏆", "Desafío de ahorro", "challenges"),
    Module("Rutinas", "✅", "Hábitos que suman racha", "routines"),
    Module("Emergencia", "🚨", "Planes de emergencia con Sofi", "emergency"),
    Module("Fondo emergencia", "🛟", "Meta de protección", "emergencyFund"),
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
                    nav(m.route)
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
                        Text("›", color = Brand.Cyan, fontSize = 16.sp)
                    }
                }
            }
        }
    }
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
            Text(updateRel!!.notes.ifBlank { "Nueva versión disponible." }, color = Brand.Muted, fontSize = 13.sp)
        }
    }
}
