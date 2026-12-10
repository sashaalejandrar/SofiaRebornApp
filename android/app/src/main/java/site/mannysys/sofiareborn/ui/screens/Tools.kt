package site.mannysys.sofiareborn.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

// ===================== HORMIGA (gastos hormiga) =====================
private val HORMIGA_CATS = listOf("Comida", "Transporte", "Café/Refrés", "Dulces", "Servicios", "Otros")

@Composable
fun HormigaScreen() {
    var summary by remember { mutableStateOf<JSONObject?>(null) }
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var period by remember { mutableStateOf("month") }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var del by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            try { summary = Api.get("hormiga_summary") } catch (_: Exception) {}
            try { items = Api.get("hormiga_list", mapOf("period" to period)).arr("items").objs() } catch (e: Exception) { err = e.message }
        }
    }
    LaunchedEffect(period) { load() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Gastos hormiga", "Lo pequeño que se acumula")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Gasto") }, colors = chipColors())
        }
        summary?.let { s ->
            Spacer(Modifier.height(10.dp))
            KpiRow(
                Triple("Hoy", Api.money(s.optJSONObject("hoy")?.opt("total")), Brand.Text),
                Triple("Semana", Api.money(s.optJSONObject("semana")?.opt("total")), Brand.Cyan),
                Triple("Mes", Api.money(s.optJSONObject("mes")?.opt("total")), Brand.Red),
                Triple("Proyección", Api.money(s.opt("proyeccion_mes")), Brand.Gold),
            )
            s.optDouble("promedio_diario", 0.0).takeIf { it > 0 }?.let {
                Text("Promedio diario: ${Api.money(it)} · ${s.optJSONObject("mes")?.optInt("count") ?: 0} gastos este mes", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
            s.arr("top_categorias").objs().takeIf { it.isNotEmpty() }?.let { cats ->
                Spacer(Modifier.height(8.dp))
                Text("Top: " + cats.joinToString(" · ") { "${it.optString("categoria")} ${Api.money(it.opt("t"))}" }, color = Brand.Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                listOf("today" to "Hoy", "week" to "Semana", "month" to "Mes", "all" to "Todo").forEach { (k, l) ->
                    FilterChip(selected = period == k, onClick = { period = k; SoundFx.play("click") }, label = { Text(l, fontSize = 11.sp) }, colors = chipColors(), modifier = Modifier.padding(end = 4.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(items, key = { it.optInt("id") }) { i ->
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(i.optString("descripcion"), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${i.optString("categoria")} · ${Api.fmtDate(i.optString("fecha"))}", color = Brand.Muted, fontSize = 10.sp)
                        }
                        Text("−${Api.money(i.opt("monto"))}", color = Brand.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        TextButton(onClick = { editing = i }) { Text("✎", color = Brand.Cyan, fontSize = 12.sp) }
                        TextButton(onClick = { del = i }) { Text("✕", color = Brand.Red) }
                    }
                }
            }
            if (items.isEmpty()) item { EmptyState("🐜", "Sin gastos hormiga en este periodo") }
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm || editing != null) HormigaForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); load() })
    del?.let { i ->
        ConfirmDialog("Eliminar", "¿Eliminar \"${i.optString("descripcion")}\"?", onConfirm = {
            scope.launch { try { Api.post("hormiga_delete", JSONObject().put("id", i.optInt("id"))); load() } catch (e: Exception) { err = e.message } }
        }, onDismiss = { del = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HormigaForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var desc by remember { mutableStateOf(edit?.optString("descripcion") ?: "") }
    var monto by remember { mutableStateOf(edit?.optDouble("monto", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var cat by remember { mutableStateOf(edit?.optString("categoria")?.ifBlank { "Otros" } ?: "Otros") }
    var fecha by remember { mutableStateOf(edit?.optString("fecha")?.take(10) ?: todayStr()) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar gasto" else "Nuevo gasto hormiga", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(desc, { desc = it }, label = { Text("¿En qué se fue? (café, pasaje…)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(monto, { monto = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OptionChips(HORMIGA_CATS.map { it to it }, cat) { cat = it }
            OutlinedTextField(fecha, { fecha = it.filter(Char::isDigit).take(10) }, label = { Text("Fecha AAAA-MM-DD") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                if (desc.isBlank() || monto.toDoubleOrNull() == null || fecha.length != 10) { err = "Descripción, monto y fecha requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("hormiga_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("descripcion", desc.trim()).put("monto", monto.toDoubleOrNull() ?: 0.0)
                            .put("categoria", cat).put("fecha", fecha))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== RETO 52 SEMANAS =====================
@Composable
fun ChallengesScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var state by remember { mutableStateOf<JSONObject?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var payWeek by remember { mutableStateOf<Int?>(null) }
    var del by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val goals = overview?.arr("goals")?.objs() ?: emptyList()

    fun load() { scope.launch { try { state = Api.get("challenge_state") } catch (e: Exception) { err = e.message } } }
    LaunchedEffect(Unit) { load() }

    val ch = state?.optJSONObject("challenge")
    val paidWeeks = state?.arr("paid_weeks")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList()
    val nextWeek = state?.optInt("next_week") ?: 1
    val step = ch?.optDouble("step_amount", 0.0) ?: 0.0
    val saved = state?.optDouble("total_saved", 0.0) ?: 0.0
    val target = state?.optDouble("total_target", 0.0) ?: 0.0
    val pct = if (target > 0) (saved / target * 100).toInt().coerceIn(0, 100) else 0

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Reto del mes", "Ahorra ${Api.money(step)} × semana")
            Row {
                if (ch != null) FilterChip(selected = del, onClick = { del = true }, label = { Text("Eliminar") }, colors = chipColors())
                FilterChip(selected = showForm, onClick = { showForm = true; SoundFx.play("click") }, label = { Text(if (ch != null) "Editar" else "Crear") }, colors = chipColors())
            }
        }
        Spacer(Modifier.height(12.dp))
        if (ch != null) {
            SectionCard(ch.optString("name")) {
                Text("${Api.money(saved)} de ${Api.money(target)}", color = Brand.Green, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp).clip(RoundedCornerShape(99.dp)), color = Brand.Violet, trackColor = Brand.Border)
                Text("Semana ${nextWeek.coerceAtMost(52)} de 52 · ya pagaste ${paidWeeks.size} semana(s)", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(10.dp))
                GradientButton("Pagar semana ${nextWeek.coerceAtMost(52)} (${Api.money(step * nextWeek.coerceAtMost(52))})", {
                    payWeek = nextWeek.coerceAtMost(52); SoundFx.play("click")
                }, Modifier.fillMaxWidth(), "🏆")
                Spacer(Modifier.height(8.dp))
                Text("Semanas pagadas:", color = Brand.Muted, fontSize = 11.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    items(52) { w ->
                        val n = w + 1
                        val paid = n in paidWeeks
                        Surface(shape = RoundedCornerShape(6.dp), color = if (paid) Brand.Green.copy(alpha = 0.25f) else Brand.SurfaceHi) {
                            Text("$n", color = if (paid) Brand.Green else Brand.Muted, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                        }
                    }
                }
            }
        } else {
            EmptyState("🏆", "Crea tu reto de 52 semanas — ahorra un múltiplo de tu paso cada semana")
            GradientButton("Crear reto", { showForm = true }, Modifier.fillMaxWidth(), "🏆")
        }
        Spacer(Modifier.height(110.dp))
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm) ChallengeForm(ch, onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("success"); load() })
    payWeek?.let { w ->
        val emergencyGoalId = goals.firstOrNull { it.truthy("is_emergency") }?.optInt("id") ?: 0
        SofiaDialog(onDismiss = { payWeek = null }, title = "Pagar semana $w", confirmText = "Confirmar", onConfirm = {
            if (busy) return@SofiaDialog
            busy = true
            scope.launch {
                try {
                    Api.post("challenge_pay", JSONObject().put("week_number", w).put("goal_id", if (emergencyGoalId > 0) emergencyGoalId else JSONObject.NULL))
                    payWeek = null; SoundFx.play("levelup"); load(); onRefresh()
                } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                busy = false
            }
        }, dismissText = "Cancelar") {
            Text("Se abonará ${Api.money(step * w)} esta semana${if (emergencyGoalId > 0) " y se sumará a tu meta de emergencia" else ""}.", color = Brand.Muted, fontSize = 13.sp)
        }
    }
    if (del) ConfirmDialog("Eliminar reto", "¿Eliminar el reto y su historial de pagos?", onConfirm = {
        scope.launch { try { Api.post("challenge_delete", JSONObject()); load() } catch (e: Exception) { err = e.message } }
    }, onDismiss = { del = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallengeForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name")?.ifBlank { "Reto 52 semanas" } ?: "Reto 52 semanas") }
    var step by remember { mutableStateOf(edit?.optDouble("step_amount", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar reto" else "Nuevo reto 52 semanas", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre del reto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(step, { step = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Paso semanal (semana N = paso × N)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            Text("Ej: paso L 10 → semana 1 = L 10, semana 10 = L 100, semana 52 = L 520.", color = Brand.Muted, fontSize = 11.sp)
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                val s = step.toDoubleOrNull()
                if (name.isBlank() || s == null || s <= 0) { err = "Nombre y paso válidos"; return@GradientButton }
                scope.launch {
                    try { Api.post("challenge_save", JSONObject().put("name", name.trim()).put("step_amount", s).put("status", "active")); onSaved() }
                    catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== RUTINAS =====================
private val DOW_LABELS = listOf("D", "L", "M", "X", "J", "V", "S") // índice 0=domingo
private val DOW_NAMES = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
private val ROUTINE_ICONS = listOf("💧", "🪥", "🏃", "📖", "🧘", "✍️", "🥗", "😴", "🎵", "🧹", "💊", "🙏")

@Composable
fun RoutinesScreen() {
    var state by remember { mutableStateOf<JSONObject?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var del by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() { scope.launch { try { state = Api.get("routine_state") } catch (e: Exception) { err = e.message } } }
    LaunchedEffect(Unit) { load() }

    val routines = state?.arr("routines")?.objs() ?: emptyList()
    val done = state?.optInt("done_today") ?: 0
    val due = state?.optInt("due_today") ?: 0

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Rutinas", "Hábitos que suman XP")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Hoy", "$done/$due hechas", Brand.Text), Triple("Total", "${routines.size}", Brand.Cyan))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(routines, key = { it.optInt("id") }) { r ->
                val doneToday = r.optInt("done_today", 0) != 0
                val mask = r.optInt("days_mask", 127)
                Card(colors = CardDefaults.cardColors(containerColor = if (doneToday) Brand.Green.copy(alpha = 0.07f) else Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, if (doneToday) Brand.Green.copy(alpha = 0.4f) else Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = doneToday, onCheckedChange = {
                            scope.launch { try { Api.post("routine_toggle", JSONObject().put("id", r.optInt("id")).put("done", !doneToday)); load() } catch (_: Exception) {} }
                        }, colors = CheckboxDefaults.colors(checkedColor = Brand.Green))
                        Text(r.optString("icon", "✓"), fontSize = 22.sp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.optString("title"), color = Brand.Text, fontWeight = FontWeight.Bold, textDecoration = if (doneToday) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                            Row {
                                (0..6).forEach { d ->
                                    val on = (mask and (1 shl d)) != 0
                                    Text(DOW_LABELS[d], color = if (on) Brand.Cyan else Brand.Muted.copy(alpha = 0.3f), fontSize = 10.sp, modifier = Modifier.padding(end = 3.dp))
                                }
                                r.optInt("streak", 0).takeIf { it > 0 }?.let { Text("  🔥$it", color = Brand.Gold, fontSize = 11.sp) }
                            }
                        }
                        TextButton(onClick = { editing = r }) { Text("✎", color = Brand.Cyan) }
                        TextButton(onClick = { del = r }) { Text("✕", color = Brand.Red) }
                    }
                }
            }
            if (routines.isEmpty()) item { EmptyState("✅", "Crea tu primera rutina diaria") }
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm || editing != null) RoutineForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); load() })
    del?.let { r ->
        ConfirmDialog("Eliminar rutina", "¿Eliminar \"${r.optString("title")}\"?", onConfirm = {
            scope.launch { try { Api.post("routine_delete", JSONObject().put("id", r.optInt("id"))); load() } catch (e: Exception) { err = e.message } }
        }, onDismiss = { del = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var title by remember { mutableStateOf(edit?.optString("title") ?: "") }
    var icon by remember { mutableStateOf(edit?.optString("icon")?.ifBlank { "✓" } ?: "✓") }
    var mask by remember { mutableIntStateOf(edit?.optInt("days_mask", 127) ?: 127) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (edit != null) "Editar rutina" else "Nueva rutina", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(title, { title = it }, label = { Text("¿Qué vas a hacer?") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            Text("Ícono", color = Brand.Muted, fontSize = 11.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ROUTINE_ICONS) { ic ->
                    Surface(shape = RoundedCornerShape(8.dp), color = if (icon == ic) Brand.Violet.copy(alpha = 0.3f) else Brand.SurfaceHi, modifier = Modifier.clickable { icon = ic }) {
                        Text(ic, fontSize = 18.sp, modifier = Modifier.padding(6.dp))
                    }
                }
            }
            Text("Días", color = Brand.Muted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..6).forEach { d ->
                    val on = (mask and (1 shl d)) != 0
                    Surface(shape = RoundedCornerShape(8.dp), color = if (on) Brand.Violet.copy(alpha = 0.35f) else Brand.SurfaceHi, modifier = Modifier.clickable {
                        mask = if (on) mask and (1 shl d).inv() else mask or (1 shl d)
                    }) {
                        Text(DOW_NAMES[d], color = if (on) Brand.Cyan else Brand.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                    }
                }
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                if (title.isBlank()) { err = "Título requerido"; return@GradientButton }
                val days = (0..6).filter { (mask and (1 shl it)) != 0 }
                scope.launch {
                    try {
                        Api.post("routine_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("title", title.trim()).put("icon", icon).put("days", org.json.JSONArray(days)))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== EMERGENCIA (planes IA) =====================
private val CRISIS_TYPES = mapOf(
    "economic" to "Cambios económicos", "job_loss" to "Pérdida de empleo",
    "natural_disaster" to "Desastre natural", "health" to "Situación de salud", "other" to "Otro",
)

@Composable
fun EmergencyScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var plans by remember { mutableStateOf<List<JSONObject>>(overview?.arr("emergencyPlans")?.objs() ?: emptyList()) }
    var showForm by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<JSONObject?>(null) }
    var viewPlan by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(overview) { plans = overview?.arr("emergencyPlans")?.objs() ?: emptyList() }
    fun reload() { onRefresh() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Planes de emergencia", "Sofi te ayuda a prepararte")
            FilterChip(selected = showForm, onClick = { showForm = true; SoundFx.play("click") }, label = { Text("＋ Plan IA") }, colors = chipColors())
        }
        Spacer(Modifier.height(8.dp))
        Text("Describe tu situación y Sofi redacta un plan paso a paso.", color = Brand.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(plans, key = { it.optInt("id") }) { p ->
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.optString("title"), color = Brand.Text, fontWeight = FontWeight.Bold)
                                Text("${CRISIS_TYPES[p.optString("crisis_type")] ?: p.optString("crisis_type")} · ${Api.fmtDate(p.optString("created_at"))}", color = Brand.Muted, fontSize = 11.sp)
                            }
                            TextButton(onClick = { viewPlan = p }) { Text("Ver", color = Brand.Cyan) }
                            TextButton(onClick = { del = p }) { Text("✕", color = Brand.Red) }
                        }
                    }
                }
            }
            if (plans.isEmpty()) item { EmptyState("🚨", "Sin planes — crea uno antes de necesitarlo") }
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm) EmergencyPlanForm(onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("success"); reload() })
    viewPlan?.let { p ->
        SofiaDialog(onDismiss = { viewPlan = null }, title = p.optString("title"), confirmText = "Cerrar", onConfirm = {}, dismissText = null) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Escenario: ${p.optString("scenario")}", color = Brand.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Text(p.optString("plan"), color = Brand.Text, fontSize = 13.sp)
            }
        }
    }
    del?.let { p ->
        ConfirmDialog("Eliminar plan", "¿Eliminar \"${p.optString("title")}\"?", onConfirm = {
            scope.launch { try { Api.post("delete_emergency_plan", JSONObject().put("id", p.optInt("id"))); reload() } catch (e: Exception) { err = e.message } }
        }, onDismiss = { del = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyPlanForm(onClose: () -> Unit, onSaved: () -> Unit) {
    var type by remember { mutableStateOf("economic") }
    var scenario by remember { mutableStateOf("") }
    var useData by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Plan de emergencia con Sofi", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OptionChips(CRISIS_TYPES.entries.map { it.key to it.value }, type) { type = it }
            OutlinedTextField(scenario, { scenario = it }, label = { Text("Describe tu situación (qué pasó, qué necesitas)") }, modifier = Modifier.fillMaxWidth(), minLines = 3, colors = fieldColors())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = useData, onCheckedChange = { useData = it }, colors = CheckboxDefaults.colors(checkedColor = Brand.Violet))
                Text("Usar mis datos financieros (solo agregados)", color = Brand.Muted, fontSize = 12.sp)
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton(if (busy) "Sofi está pensando…" else "Generar plan", {
                if (scenario.length < 8) { err = "Describe tu situación con más detalle"; return@GradientButton }
                busy = true
                scope.launch {
                    try {
                        Api.post("create_emergency_plan", JSONObject()
                            .put("crisis_type", type).put("scenario", scenario.trim())
                            .put("use_financial_data", if (useData) "1" else ""))
                        SoundFx.play("levelup"); onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                    busy = false
                }
            }, Modifier.fillMaxWidth(), "🚨")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== FONDO DE EMERGENCIA =====================
@Composable
fun EmergencyFundScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    val goals = overview?.arr("goals")?.objs() ?: emptyList()
    val emergency = goals.filter { it.truthy("is_emergency") }
    val target = emergency.sumOf { it.optDouble("target_amount", 0.0) }
    val saved = emergency.sumOf { it.optDouble("saved_amount", 0.0) }
    val pct = if (target > 0) (saved / target * 100).toInt().coerceIn(0, 100) else 0
    var payGoal by remember { mutableStateOf<JSONObject?>(null) }
    var showNew by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Fondo de emergencia", "Tu red de seguridad")
            FilterChip(selected = showNew, onClick = { showNew = true; SoundFx.play("click") }, label = { Text("＋ Meta") }, colors = chipColors())
        }
        Spacer(Modifier.height(12.dp))
        if (target > 0) {
            SectionCard("Progreso del fondo") {
                Text("${Api.money(saved)} / ${Api.money(target)}", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(10.dp).clip(RoundedCornerShape(99.dp)), color = if (pct >= 100) Brand.Green else Brand.Cyan, trackColor = Brand.Border)
                Text("$pct% completado", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
        } else {
            EmptyState("🛟", "Sin meta de emergencia — lo ideal son 3-6 meses de gastos")
            GradientButton("Crear meta de emergencia", { showNew = true }, Modifier.fillMaxWidth(), "🛟")
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(emergency, key = { it.optInt("id") }) { g ->
                val gp = if (g.optDouble("target_amount", 0.0) > 0) (g.optDouble("saved_amount", 0.0) / g.optDouble("target_amount", 1.0) * 100).toInt().coerceIn(0, 100) else 0
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(g.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                                Text("${Api.money(g.opt("saved_amount"))} de ${Api.money(g.opt("target_amount"))} · $gp%", color = Brand.Muted, fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = { payGoal = g }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Abonar", fontSize = 12.sp) }
                        }
                        LinearProgressIndicator(progress = { gp / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(RoundedCornerShape(99.dp)), color = Brand.Cyan, trackColor = Brand.Border)
                    }
                }
            }
        }
        Text("Consejo: apunta a cubrir 3-6 meses de tus gastos promedio antes de invertir el excedente.", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
    }
    payGoal?.let { g ->
        PaySheet("Abono — ${g.optString("name")}", "contribute_goal", g.optInt("id"), defaultAmount = 0.0,
            onClose = { payGoal = null }, onDone = { payGoal = null; SoundFx.play("coin"); onRefresh() })
    }
    if (showNew) EmergencyGoalForm(null, onClose = { showNew = false }, onSaved = { showNew = false; SoundFx.play("success"); onRefresh() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyGoalForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "Fondo de emergencia") }
    var target by remember { mutableStateOf(edit?.optDouble("target_amount", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var date by remember { mutableStateOf(edit?.optString("target_date")?.take(10) ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar meta" else "Meta de emergencia", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(target, { target = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto objetivo (L)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(date, { date = it.filter(Char::isDigit).take(10) }, label = { Text("Fecha límite (opcional, AAAA-MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                val t = target.toDoubleOrNull()
                if (name.isBlank() || t == null || t <= 0) { err = "Nombre y monto válidos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("goal", JSONObject()
                            .put("name", name.trim()).put("target_amount", t)
                            .put("target_date", date).put("is_emergency", 1))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "🛟")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== IMPORTAR XLSX =====================
@Composable
fun ImportScreen(onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var target by remember { mutableStateOf("personal") }
    var businessId by remember { mutableIntStateOf(0) }
    var workspaces by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var preview by remember { mutableStateOf<JSONObject?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            val r = Api.get("business_overview")
            workspaces = r.arr("workspaces").objs()
        } catch (_: Exception) {}
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; err = null; preview = null; result = null
        scope.launch {
            try {
                val name = ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && i >= 0) c.getString(i) else "movimientos.xlsx"
                } ?: "movimientos.xlsx"
                val fields = mutableMapOf("target" to target)
                if (target == "business" && businessId > 0) fields["business_id"] = businessId.toString()
                preview = Api.postFile("xlsx_import_preview", uri, name, fields)
                SoundFx.play("success")
            } catch (e: Exception) { err = e.message; SoundFx.play("error") }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        ScreenHeader("Importar Excel", "Sube tu .xlsx y revisa antes de confirmar")
        Spacer(Modifier.height(12.dp))
        SectionCard("Destino") {
            OptionChips(listOf("personal" to "Personal", "business" to "Negocio"), target) { target = it }
            if (target == "business") {
                Spacer(Modifier.height(8.dp))
                if (workspaces.isEmpty()) Text("No tienes negocios — créalo en el módulo Negocio.", color = Brand.Muted, fontSize = 12.sp)
                else workspaces.forEach { w ->
                    FilterChip(selected = businessId == w.optInt("id"), onClick = { businessId = w.optInt("id"); SoundFx.play("click") }, label = { Text(w.optString("name"), fontSize = 12.sp) }, colors = chipColors(), modifier = Modifier.padding(end = 6.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GradientButton(if (busy) "Analizando archivo…" else "Elegir archivo .xlsx", {
            picker.launch("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        }, Modifier.fillMaxWidth(), "📥")
        err?.let { Text(it, color = Brand.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        result?.let { Text(it, color = Brand.Green, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }

        preview?.let { pv ->
            Spacer(Modifier.height(14.dp))
            val counts = pv.optJSONObject("counts") ?: pv.optJSONObject("summary")
            SectionCard("Vista previa") {
                counts?.let { c ->
                    val valid = c.optInt("valid", c.optInt("valid_rows", 0))
                    val dup = c.optInt("duplicate", c.optInt("duplicates", 0))
                    val invalid = c.optInt("invalid", c.optInt("invalid_rows", 0))
                    Text("$valid válidos · $dup duplicados · $invalid inválidos", color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                pv.optString("batch_id").takeIf { it.isNotBlank() }?.let { Text("Batch: ${it.take(8)}…", color = Brand.Muted, fontSize = 10.sp) }
                pv.arr("rows").objs().take(15).forEach { row ->
                    val payload = row.optJSONObject("payload") ?: row
                    Text("• ${payload.optString("occurred_at", payload.optString("date", ""))} · ${payload.optString("kind", "")} · ${payload.optString("description", payload.optString("concept", ""))} · ${Api.money(payload.opt("amount"))}", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 1.dp))
                }
                pv.optInt("total_rows", pv.arr("rows").length()).takeIf { it > 15 }?.let { Text("… y ${it - 15} más", color = Brand.Muted, fontSize = 11.sp) }
            }
            Spacer(Modifier.height(10.dp))
            GradientButton("Confirmar importación", {
                busy = true; err = null
                scope.launch {
                    try {
                        val r = Api.post("xlsx_import_confirm", JSONObject().put("batch_id", pv.optString("batch_id")))
                        val imported = r.optInt("imported", r.optInt("inserted", 0))
                        result = "Importación completa: $imported movimientos agregados."
                        preview = null; SoundFx.play("levelup"); onRefresh()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                    busy = false
                }
            }, Modifier.fillMaxWidth(), "✓")
        }
        Spacer(Modifier.height(110.dp))
    }
}

// ===================== REPORTES =====================
@Composable
fun ReportsScreen() {
    var report by remember { mutableStateOf<JSONObject?>(null) }
    var heatmap by remember { mutableStateOf<JSONObject?>(null) }
    var sched by remember { mutableStateOf<JSONObject?>(null) }
    var month by remember { mutableStateOf(todayStr().take(7)) }
    var err by remember { mutableStateOf<String?>(null) }
    var emailMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            try { report = Api.get("report", mapOf("month" to month)) } catch (e: Exception) { err = e.message }
            try { heatmap = Api.get("spending_heatmap") } catch (_: Exception) {}
            try { sched = Api.get("report_schedule") } catch (_: Exception) {}
        }
    }
    LaunchedEffect(month) { load() }

    val totals = report?.optJSONObject("totals")

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        ScreenHeader("Reportes", "Tu mes en números")
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(month, { month = it.filter(Char::isDigit).take(7) }, label = { Text("Mes (AAAA-MM)") }, modifier = Modifier.fillMaxWidth(0.5f), singleLine = true, colors = fieldColors())
        Spacer(Modifier.height(10.dp))
        totals?.let { t ->
            KpiRow(
                Triple("Ingresos", Api.money(t.opt("income")), Brand.Green),
                Triple("Gastos", Api.money(t.opt("expense")), Brand.Red),
                Triple("Balance", Api.money(t.opt("balance")), if ((t.optDouble("balance", 0.0)) >= 0) Brand.Cyan else Brand.Red),
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            report?.arr("breakdown")?.objs()?.let { bd ->
                if (bd.isNotEmpty()) item {
                    SectionCard("Gasto por categoría") {
                        bd.forEach { b ->
                            val color = parseColor(b.optString("color"), Brand.Violet)
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(99.dp)).background(color))
                                Spacer(Modifier.width(8.dp))
                                Text(b.optString("name"), color = Brand.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(Api.money(b.opt("amount")), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            heatmap?.let { hm ->
                item {
                    SectionCard("Actividad últimos 4 meses") {
                        HeatmapGrid(hm)
                    }
                }
            }
            item {
                SectionCard("Reporte por correo") {
                    sched?.let { s ->
                        Text("Programado: ${if (s.optInt("enabled", 0) != 0) "día ${s.optInt("day")} de cada mes" else "desactivado"} ${s.optString("email").takeIf { it.isNotBlank() }?.let { "→ $it" } ?: ""}", color = Brand.Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            busy = true
                            scope.launch {
                                try { Api.post("email_report", JSONObject()); emailMsg = "Reporte enviado a tu correo."; SoundFx.play("success") }
                                catch (e: Exception) { emailMsg = e.message; SoundFx.play("error") }
                                busy = false
                            }
                        }, enabled = !busy, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Enviar ahora", fontSize = 12.sp) }
                        OutlinedButton(onClick = {
                            val s = sched ?: return@OutlinedButton
                            scope.launch {
                                try { Api.post("report_schedule", JSONObject().put("enabled", if (s.optInt("enabled", 0) != 0) 0 else 1).put("day", s.optInt("day", 1).coerceIn(1, 28)).put("email", s.optString("email"))); load() }
                                catch (_: Exception) {}
                            }
                        }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Gold)) { Text(if (sched?.optInt("enabled", 0) != 0) "Pausar" else "Activar mensual", fontSize = 12.sp) }
                    }
                    emailMsg?.let { Text(it, color = Brand.Cyan, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp)) }
                }
            }
        }
    }
}

/** Cuadrícula de calor 16 semanas × 7 días (como GitHub). */
@Composable
private fun HeatmapGrid(hm: JSONObject) {
    val days = hm.arr("days").objs()
    val max = hm.optDouble("max", 0.0).coerceAtLeast(1.0)
    // columna = semana (7 días), desde el más viejo
    val cols = days.chunked(7)
    Column {
        cols.chunked(8).forEach { weekBlock ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                weekBlock.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        week.forEach { d ->
                            val total = d.optDouble("total", 0.0)
                            val intensity = if (total <= 0) 0f else (0.25f + 0.75f * (total / max).toFloat().coerceIn(0f, 1f))
                            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(if (total <= 0) Brand.SurfaceHi else Brand.Red.copy(alpha = intensity)))
                        }
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
        }
        Text("Menos ▪▪▪▪▪ Más · toca un día en la web para el detalle", color = Brand.Muted, fontSize = 10.sp)
    }
}

// ===================== MERCADO (noticias + precios) =====================
@Composable
fun MarketScreen() {
    var tab by remember { mutableStateOf("news") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Mercado", "Noticias económicas y precios")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab == "news", onClick = { tab = "news"; SoundFx.play("click") }, label = { Text("📰 Noticias") }, colors = chipColors())
            FilterChip(selected = tab == "prices", onClick = { tab = "prices"; SoundFx.play("click") }, label = { Text("🔎 Precios") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        when (tab) {
            "news" -> NewsList()
            else -> PriceSearch()
        }
    }
}

@Composable
private fun NewsList() {
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { scope.launch { try { val r = Api.get("economic_news"); items = r.arr("items").objs(); notice = r.optString("notice").ifBlank { null } } catch (_: Exception) {} } }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
        notice?.let { item { Text(it, color = Brand.Muted, fontSize = 11.sp) } }
        items(items, key = { it.optString("link").ifBlank { it.optString("title") } }) { n ->
            Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border),
                onClick = {
                    val url = n.optString("link")
                    if (url.isNotBlank()) try {
                        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                    } catch (_: Exception) {}
                }) {
                Column(Modifier.padding(12.dp)) {
                    Text(n.optString("title"), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("${n.optString("source")} · ${Api.fmtDate(n.optString("published_at"))}", color = Brand.Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        if (items.isEmpty()) item { EmptyState("📰", "Sin noticias por ahora") }
    }
}

@Composable
private fun PriceSearch() {
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<JSONObject?>(null) }
    var advice by remember { mutableStateOf<JSONObject?>(null) }
    var limit by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            OutlinedTextField(query, { query = it }, label = { Text("¿Qué producto buscas?") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    if (query.length < 2 || busy) return@OutlinedButton
                    busy = true; err = null; result = null
                    scope.launch {
                        try { result = Api.get("market_search", mapOf("q" to query.trim())) }
                        catch (e: Exception) { err = e.message }
                        busy = false
                    }
                }, enabled = !busy && query.length >= 2, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text(if (busy) "Buscando…" else "Buscar precios", fontSize = 12.sp) }
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
        }
        result?.let { r ->
            item { Text(r.optString("notice"), color = Brand.Muted, fontSize = 10.sp) }
            items(r.arr("products").objs().take(30), key = { it.optString("url").ifBlank { it.optString("name") + it.optString("price") } }) { p ->
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border),
                    onClick = {
                        val url = p.optString("url")
                        if (url.isNotBlank()) try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } catch (_: Exception) {}
                    }) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.optString("name"), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text("${p.optString("store")} · ${p.optString("currency", "HNL")}", color = Brand.Muted, fontSize = 10.sp)
                        }
                        Text(Api.money(p.opt("price")), color = Brand.Green, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(limit, { limit = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Tu presupuesto (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
                Spacer(Modifier.height(6.dp))
                GradientButton(if (busy) "Pensando…" else "✦ Consejo de Sofi", {
                    if (query.length < 2) return@GradientButton
                    busy = true; err = null; advice = null
                    scope.launch {
                        try {
                            advice = Api.post("market_advice", JSONObject().put("query", query.trim()).put("purchase_limit", limit.ifBlank { JSONObject.NULL }))
                            SoundFx.play("whoosh")
                        } catch (e: Exception) { err = e.message }
                        busy = false
                    }
                }, Modifier.fillMaxWidth())
            }
            advice?.let { a ->
                item {
                    SectionCard("Consejo de Sofi") {
                        Text(a.optString("summary"), color = Brand.Text, fontSize = 13.sp)
                        a.optString("purchase_note").takeIf { it.isNotBlank() }?.let { Text(it, color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                        a.arr("review_notes").objs().forEach { n ->
                            Text("• ${n.optString("category")}: ${n.optString("observation")}", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        a.optString("notice").takeIf { it.isNotBlank() }?.let { Text(it, color = Brand.Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp)) }
                    }
                }
            }
        }
    }
}

// ===================== COMPRA INTELIGENTE =====================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseScreen(overview: JSONObject?) {
    var item by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var freq by remember { mutableStateOf("once") }
    var audience by remember { mutableStateOf("solo") }
    var need by remember { mutableStateOf("unsure") }
    var participants by remember { mutableStateOf("1") }
    var useData by remember { mutableStateOf(true) }
    var budgetId by remember { mutableStateOf(0) }
    var result by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val budgets = overview?.arr("budgets")?.objs() ?: emptyList()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        ScreenHeader("Compra inteligente", "Analiza antes de gastar")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(item, { item = it }, label = { Text("¿Qué quieres comprar?") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Precio") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
        Spacer(Modifier.height(8.dp))
        Text("Frecuencia", color = Brand.Muted, fontSize = 11.sp)
        OptionChips(listOf("once" to "Una vez", "daily" to "Diario", "weekly" to "Semanal", "biweekly" to "Quincenal", "monthly" to "Mensual", "yearly" to "Anual"), freq) { freq = it }
        Spacer(Modifier.height(8.dp))
        Text("¿Para quién?", color = Brand.Muted, fontSize = 11.sp)
        OptionChips(listOf("solo" to "Yo", "friends" to "Amigos", "family" to "Familia", "work" to "Trabajo"), audience) { audience = it }
        if (audience != "solo") {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(participants, { participants = it.filter(Char::isDigit) }, label = { Text("¿Cuántas personas? (1-50)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors())
        }
        Spacer(Modifier.height(8.dp))
        Text("¿Para qué es?", color = Brand.Muted, fontSize = 11.sp)
        OptionChips(listOf("unsure" to "Por definir", "need" to "Necesidad", "convenience" to "Conveniencia", "treat" to "Gusto"), need) { need = it }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = useData, onCheckedChange = { useData = it }, colors = CheckboxDefaults.colors(checkedColor = Brand.Violet))
            Text("Comparar con mis finanzas", color = Brand.Muted, fontSize = 12.sp)
        }
        if (budgets.isNotEmpty()) {
            var expanded by remember { mutableStateOf(false) }
            val bName = budgets.firstOrNull { it.optInt("id") == budgetId }?.optString("name") ?: "Sin presupuesto"
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                OutlinedTextField(bName, {}, readOnly = true, label = { Text("Presupuesto (opcional)") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.fillMaxWidth().menuAnchor(), colors = fieldColors())
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("Sin presupuesto") }, onClick = { budgetId = 0; expanded = false })
                    budgets.forEach { b -> DropdownMenuItem(text = { Text("${b.optString("name")} (${Api.money(b.opt("limit_amount"))})") }, onClick = { budgetId = b.optInt("id"); expanded = false }) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GradientButton(if (busy) "Analizando…" else "Analizar compra", {
            val a = amount.toDoubleOrNull()
            if (item.isBlank() || a == null || a <= 0) { err = "Escribe el concepto y un precio válido"; return@GradientButton }
            busy = true; err = null; result = null
            scope.launch {
                try {
                    result = Api.post("purchase_analysis", JSONObject()
                        .put("item", item.trim()).put("amount", a).put("frequency", freq)
                        .put("audience", audience).put("participants", participants.toIntOrNull() ?: 1)
                        .put("need_level", need).put("budget_id", budgetId)
                        .put("use_financial_data", if (useData) "1" else ""))
                    SoundFx.play("whoosh")
                } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                busy = false
            }
        }, Modifier.fillMaxWidth(), "🔍")
        err?.let { Text(it, color = Brand.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        result?.let { r ->
            Spacer(Modifier.height(14.dp))
            val p = r.optJSONObject("purchase")
            val an = r.optJSONObject("analysis")
            val b = r.optJSONObject("budget")
            SectionCard("Tu compra") {
                p?.let { pp ->
                    Text(pp.optString("item"), color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text("Costo por persona: ${Api.money(pp.opt("per_person"))} · Mensual estimado: ${Api.money(pp.opt("monthly_cost"))} · Anual: ${Api.money(pp.opt("annual_cost"))}", color = Brand.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    Text("Grupo mensual: ${Api.money(pp.opt("group_monthly_cost"))} · ${pp.optString("frequency")}", color = Brand.Muted, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            an?.let { aa ->
                SectionCard("Análisis de Sofi${if (aa.optBoolean("ai")) " ✦" else ""}") {
                    Text(aa.optString("perspective"), color = Brand.Violet, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(aa.optString("summary"), color = Brand.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    Text(aa.optString("consideration"), color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            b?.let { bb ->
                Spacer(Modifier.height(10.dp))
                SectionCard("Presupuesto: ${bb.optString("name")}") {
                    Text("Disponible: ${Api.money(bb.opt("remaining"))} · Después: ${Api.money(bb.opt("after_remaining"))}", color = if (bb.optBoolean("purchase_fits")) Brand.Green else Brand.Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(110.dp))
        }
        if (result == null) Spacer(Modifier.height(110.dp))
    }
}
