package site.mannysys.sofiareborn.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

@Composable
fun HomeScreen(overview: JSONObject?, onRefresh: () -> Unit, nav: (String) -> Unit) {
    var confetti by remember { mutableIntStateOf(0) }
    var tip by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try { tip = Api.get("daily_tip").optString("tip").ifBlank { null } } catch (_: Exception) {}
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(top = 16.dp, bottom = 110.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SofiAvatar("idle", 52)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Hola, ${userName()}", color = Brand.Muted, fontSize = 13.sp)
                        Text("Resumen del mes", color = Brand.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { SoundFx.play("whoosh"); onRefresh() }) { Text("⟳", color = Brand.Cyan, fontSize = 22.sp) }
                }
            }

            item {
                // tarjeta balance estilo glass
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(22.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border.copy(alpha = 0.7f))) {
                    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Brand.Violet.copy(alpha = 0.25f), Brand.Cyan.copy(alpha = 0.12f), Color.Transparent)))) {
                        Column(Modifier.padding(20.dp)) {
                            Text("Balance del mes", color = Brand.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            val totals = overview?.optJSONObject("totals")
                            val inc = totals?.optDouble("income", 0.0) ?: 0.0
                            val exp = totals?.optDouble("expense", 0.0) ?: 0.0
                            val bal = inc - exp
                            Text(Api.money(bal), color = if (bal >= 0) Brand.Green else Brand.Red, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                            overview?.optString("month")?.let { Text(it, color = Brand.Muted, fontSize = 12.sp) }
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                Column {
                                    Text("Ingresos", color = Brand.Muted, fontSize = 11.sp)
                                    Text("+${Api.money(inc)}", color = Brand.Green, fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text("Gastos", color = Brand.Muted, fontSize = 11.sp)
                                    Text("−${Api.money(exp)}", color = Brand.Red, fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text("Movs.", color = Brand.Muted, fontSize = 11.sp)
                                    Text("${totals?.optInt("expense_count", 0) ?: 0}", color = Brand.Text, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // accesos rápidos
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("＋", "Gasto", Brand.Red) { nav("addTx") }
                    QuickAction("💰", "Ingreso", Brand.Green) { nav("addTx") }
                    QuickAction("🎯", "Metas", Brand.Magenta) { nav("goals") }
                    QuickAction("📊", "Presup.", Brand.Cyan) { nav("budgets") }
                }
            }

            // consejo Sofi
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Violet.copy(alpha = 0.14f)), shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Violet.copy(alpha = 0.4f))) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        SofiAvatar("speaking", 46)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Consejo de Sofi", color = Brand.VioletSoft, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            Text(tip ?: "Registra tus gastos hoy — 5 minutos ordenan tu mes.", color = Brand.Text, fontSize = 13.sp)
                        }
                    }
                }
            }

            // presupuestos resumen
            overview?.let { ov ->
                val budgets = budgetsOf(ov)
                if (budgets.isNotEmpty()) {
                    item {
                        SectionCard("Presupuestos") {
                            budgets.take(4).forEach { b -> BudgetBar(b) }
                        }
                    }
                }
                // metas
                val goals = ov.optJSONArray("goals")
                if (goals != null && goals.length() > 0) {
                    item {
                        SectionCard("Metas de ahorro", trailing = { TextButton(onClick = { nav("goals") }) { Text("Ver", color = Brand.Cyan, fontSize = 12.sp) } }) {
                            for (i in 0 until minOf(goals.length(), 3)) {
                                val g = goals.getJSONObject(i)
                                val cur = g.optDouble("current", g.optDouble("saved", 0.0))
                                val tgt = g.optDouble("target", g.optDouble("amount", 1.0)).coerceAtLeast(1.0)
                                val pct = (cur / tgt * 100).toInt().coerceIn(0, 100)
                                Column(Modifier.padding(vertical = 5.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(g.optString("name", "Meta"), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("$pct%", color = Brand.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(7.dp).clip(RoundedCornerShape(99.dp)), color = Brand.Cyan, trackColor = Brand.Border)
                                }
                            }
                        }
                    }
                }
            }

            // movimientos recientes
            item {
                SectionCard("Movimientos recientes", trailing = { TextButton(onClick = { nav("movements") }) { Text("Ver todos", color = Brand.Cyan, fontSize = 12.sp) } }) {
                    val txs = overview?.optJSONArray("transactions")
                    if (txs == null || txs.length() == 0) EmptyState("🧾", "Sin movimientos este mes")
                    else for (i in 0 until minOf(txs.length(), 6)) TxRow(txs.getJSONObject(i))
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = Brand.SurfaceHi), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        SofiAvatar(if (tip != null) "celebrate" else "idle", 44)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Sofi te acompaña", color = Brand.Text, fontWeight = FontWeight.Bold)
                            Text("Pregúntale sobre tus finanzas", color = Brand.Muted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { SoundFx.play("click"); nav("sofi") }) { Text("Abrir", color = Brand.Cyan) }
                    }
                }
            }
        }
        Confetti(confetti, Modifier.fillMaxSize())
    }
}

@Composable
private fun QuickAction(icon: String, label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Card(onClick = { SoundFx.play("click"); onClick() }, colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 10.dp).width(72.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(icon, fontSize = 22.sp)
            Text(label, color = Brand.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun TxRow(t: org.json.JSONObject) {
    val inc = t.optString("kind") == "income"
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(if (inc) Brand.Green.copy(alpha = 0.15f) else Brand.Violet.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Text(if (inc) "＋" else "－", color = if (inc) Brand.Green else Brand.Cyan, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(t.optString("description", "Movimiento"), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("${t.optString("category_name", "")} · ${Api.fmtDate(t.optString("occurred_at"))}", color = Brand.Muted, fontSize = 11.sp)
        }
        Text("${if (inc) "+" else "−"}${Api.money(t.opt("amount"))}", color = if (inc) Brand.Green else Brand.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun BudgetBar(b: org.json.JSONObject) {
    val spent = b.optDouble("spent", b.optDouble("current", 0.0))
    val lim = b.optDouble("limit", b.optDouble("amount", b.optDouble("budget", 1.0))).coerceAtLeast(1.0)
    val pct = (spent / lim * 100).toInt().coerceIn(0, 100)
    Column(Modifier.padding(vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(b.optString("name", "Presupuesto"), color = Brand.Text, fontSize = 13.sp)
            Text("${Api.money(spent)} / ${Api.money(lim)}", color = if (pct > 90) Brand.Red else Brand.Muted, fontSize = 11.sp)
        }
        LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(6.dp).clip(RoundedCornerShape(99.dp)), color = if (pct > 90) Brand.Red else Brand.Cyan, trackColor = Brand.Border)
    }
}

fun budgetsOf(ov: JSONObject): List<org.json.JSONObject> {
    val b = ov.opt("budgets")
    val out = mutableListOf<org.json.JSONObject>()
    when (b) {
        is org.json.JSONArray -> for (i in 0 until b.length()) out.add(b.getJSONObject(i))
        is JSONObject -> b.keys().forEach { k -> b.optJSONObject(k)?.let { out.add(it.put("name", it.optString("name", k))) } }
    }
    return out
}

fun userName(): String {
    return try {
        val u = org.json.JSONObject(Api.userJson ?: "{}")
        u.optString("name").ifBlank { u.optString("email").substringBefore('@') }.ifBlank { "de nuevo" }
    } catch (e: Exception) { "de nuevo" }
}
