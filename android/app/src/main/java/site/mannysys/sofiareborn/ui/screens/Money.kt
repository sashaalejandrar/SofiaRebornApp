package site.mannysys.sofiareborn.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

// ---------- Movimientos ----------
@Composable
fun MovementsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var search by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var editTx by remember { mutableStateOf<JSONObject?>(null) }
    var deleteTx by remember { mutableStateOf<JSONObject?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val txs = remember(overview, search) {
        val arr = overview?.optJSONArray("transactions") ?: org.json.JSONArray()
        val q = search.lowercase()
        (0 until arr.length()).map { arr.getJSONObject(it) }.filter {
            q.isEmpty() || "${it.optString("description")} ${it.optString("category_name")}".lowercase().contains(q)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(search, { search = it }, placeholder = { Text("Buscar movimiento…") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(selected = true, onClick = { showForm = true; editTx = null }, label = { Text("＋ Nuevo") }, colors = chipColors())
            overview?.optJSONArray("categories")?.let { cats ->
                Text("${cats.length()} categorías", color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterVertically))
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 100.dp)) {
            items(txs, key = { it.optInt("id", txs.indexOf(it)) }) { t ->
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { editTx = t; showForm = true }) {
                            Text(t.optString("description", "Movimiento"), color = Brand.Text, fontWeight = FontWeight.SemiBold)
                            Text("${t.optString("category_name", "—")} · ${Api.fmtDate(t.optString("occurred_at"))}", color = Brand.Muted, fontSize = 11.sp)
                        }
                        val inc = t.optString("kind") == "income"
                        Text("${if (inc) "+" else "−"}${Api.money(t.opt("amount"))}", color = if (inc) Brand.Green else Brand.Text, fontWeight = FontWeight.ExtraBold)
                        IconButton(onClick = { deleteTx = t }) { Text("🗑", fontSize = 15.sp) }
                    }
                }
            }
            if (txs.isEmpty()) item { EmptyState("🔍", "Sin resultados") }
        }
    }

    if (showForm) TransactionForm(overview, editTx, onClose = { showForm = false }, onSaved = {
        showForm = false; SoundFx.play("success"); onRefresh()
    })
    deleteTx?.let { t ->
        ConfirmDialog("Eliminar movimiento", "¿Eliminar \"${t.optString("description")}\"?", onConfirm = {
            scope.launch {
                try { Api.post("delete_transaction", JSONObject().put("id", t.optInt("id"))); SoundFx.play("coin"); onRefresh() }
                catch (e: Exception) { msg = e.message }
            }
        }, onDismiss = { deleteTx = null })
    }
    msg?.let { SofiaDialog(onDismiss = { msg = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionForm(overview: JSONObject?, edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var kind by remember { mutableStateOf(edit?.optString("kind") ?: "expense") }
    var desc by remember { mutableStateOf(edit?.optString("description") ?: "") }
    var amount by remember { mutableStateOf(edit?.optDouble("amount", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var date by remember { mutableStateOf(edit?.optString("occurred_at")?.take(10) ?: java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())) }
    var catId by remember { mutableStateOf(edit?.optInt("category_id", 0) ?: 0) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val cats = overview?.optJSONArray("categories")

    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar movimiento" else "Nuevo movimiento", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected = kind == "expense", onClick = { kind = "expense"; SoundFx.play("click") }, label = { Text("Gasto") }, colors = chipColors())
                FilterChip(selected = kind == "income", onClick = { kind = "income"; SoundFx.play("click") }, label = { Text("Ingreso") }, colors = chipColors())
            }
            OutlinedTextField(desc, { desc = it }, label = { Text("Descripción") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto (L)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(date, { date = it }, label = { Text("Fecha (AAAA-MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            if (cats != null && cats.length() > 0) {
                var expanded by remember { mutableStateOf(false) }
                val catName = (0 until cats.length()).firstOrNull { cats.getJSONObject(it).optInt("id") == catId }?.let { cats.getJSONObject(it).optString("name") } ?: "Sin categoría"
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(catName, {}, readOnly = true, label = { Text("Categoría") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.fillMaxWidth().menuAnchor(), colors = fieldColors())
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text("Sin categoría") }, onClick = { catId = 0; expanded = false })
                        (0 until cats.length()).forEach { i ->
                            val c = cats.getJSONObject(i)
                            DropdownMenuItem(text = { Text(c.optString("name")) }, onClick = { catId = c.optInt("id"); expanded = false })
                        }
                    }
                }
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            Spacer(Modifier.height(8.dp))
            GradientButton(if (edit != null) "Guardar cambios" else "Agregar", {
                val amt = amount.toDoubleOrNull()
                if (desc.isBlank() || amt == null || amt <= 0) { err = "Descripción y monto válidos son requeridos"; SoundFx.play("error"); return@GradientButton }
                busy = true
                scope.launch {
                    try {
                        val body = JSONObject()
                            .put("kind", kind).put("description", desc.trim())
                            .put("amount", amt).put("occurred_at", date)
                        if (catId > 0) body.put("category_id", catId)
                        if (edit != null) body.put("id", edit.optInt("id"))
                        Api.post("transaction", body)
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error"); busy = false }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ---------- Presupuestos ----------
@Composable
fun BudgetsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var budgets = budgetsOf(overview ?: JSONObject())
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Presupuestos", color = Brand.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            FilterChip(selected = showForm, onClick = { showForm = !showForm; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 100.dp)) {
            items(budgets) { b -> BudgetCard(b, onRefresh) }
            if (budgets.isEmpty()) item { EmptyState("📊", "Sin presupuestos — crea el primero") }
        }
    }
    if (showForm) BudgetForm(catsOf(overview), onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("success"); onRefresh() })
}

@Composable
fun BudgetCard(b: JSONObject, onRefresh: () -> Unit) {
    var del by remember { mutableStateOf(false) }
    val spent = b.optDouble("spent", b.optDouble("current", 0.0))
    val lim = b.optDouble("limit", b.optDouble("amount", b.optDouble("budget", 1.0))).coerceAtLeast(1.0)
    val pct = (spent / lim * 100).toInt().coerceIn(0, 100)
    Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.optString("name", "Presupuesto"), color = Brand.Text, fontWeight = FontWeight.Bold)
                    Text(b.optString("category_name", "General"), color = Brand.Muted, fontSize = 11.sp)
                }
                Text("$pct%", color = if (pct > 90) Brand.Red else Brand.Cyan, fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = { del = true }) { Text("🗑", fontSize = 14.sp) }
            }
            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp).clip(RoundedCornerShape(99.dp)), color = when { pct > 90 -> Brand.Red; pct > 70 -> Brand.Gold; else -> Brand.Cyan }, trackColor = Brand.Border)
            Text("${Api.money(spent)} de ${Api.money(lim)}", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
    if (del) ConfirmDialog("Eliminar presupuesto", "¿Seguro?", onConfirm = {
        kotlinx.coroutines.MainScope().launch {
            try { Api.post("delete_budget", JSONObject().put("id", b.optInt("id"))); SoundFx.play("coin"); onRefresh() } catch (_: Exception) {}
        }
    }, onDismiss = { del = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetForm(cats: org.json.JSONArray?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var catId by remember { mutableStateOf(0) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nuevo presupuesto", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Límite (L)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Crear presupuesto", {
                val a = amount.toDoubleOrNull()
                if (name.isBlank() || a == null || a <= 0) { err = "Nombre y monto válidos"; SoundFx.play("error"); return@GradientButton }
                scope.launch {
                    try {
                        val body = JSONObject().put("name", name.trim()).put("amount", a)
                        if (catId > 0) body.put("category_id", catId)
                        Api.post("budget", body); onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

fun catsOf(ov: JSONObject?): org.json.JSONArray? = ov?.optJSONArray("categories")

@Composable
fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Brand.Violet, selectedLabelColor = Brand.Text,
    containerColor = Brand.Surface, labelColor = Brand.Muted,
)

// ---------- Metas ----------
@Composable
fun GoalsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var goals = overview?.optJSONArray("goals") ?: org.json.JSONArray()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Metas de ahorro", color = Brand.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            FilterChip(selected = showForm, onClick = { showForm = !showForm; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 100.dp)) {
            items(goals.length()) { i -> GoalCard(goals.getJSONObject(i), onRefresh) }
            if (goals.length() == 0) item { EmptyState("🎯", "Sin metas — define la primera") }
        }
    }
    if (showForm) GoalForm(onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("levelup"); onRefresh() })
}

@Composable
fun GoalCard(g: JSONObject, onRefresh: () -> Unit) {
    var contribute by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf(false) }
    var confetti by remember { mutableIntStateOf(0) }
    val cur = g.optDouble("current", g.optDouble("saved", 0.0))
    val tgt = g.optDouble("target", g.optDouble("amount", 1.0)).coerceAtLeast(1.0)
    val pct = (cur / tgt * 100).toInt().coerceIn(0, 100)
    Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(g.optString("name", "Meta"), color = Brand.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { del = true }) { Text("🗑", fontSize = 14.sp) }
            }
            Text("${Api.money(cur)} de ${Api.money(tgt)} · $pct%", color = Brand.Muted, fontSize = 12.sp)
            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp).clip(RoundedCornerShape(99.dp)), color = Brand.Magenta, trackColor = Brand.Border)
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { contribute = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("＋ Abonar", fontSize = 12.sp) }
                if (pct >= 100) Text("🏆 ¡Completada!", color = Brand.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterVertically))
            }
        }
    }
    if (contribute) ContributeDialog(g, onClose = { contribute = false }, onDone = { contribute = false; confetti++; SoundFx.play("coin"); onRefresh() })
    if (del) ConfirmDialog("Eliminar meta", "¿Eliminar \"${g.optString("name")}\"?", onConfirm = {
        kotlinx.coroutines.MainScope().launch { try { Api.post("delete_goal", JSONObject().put("id", g.optInt("id"))); SoundFx.play("click"); onRefresh() } catch (_: Exception) {} }
    }, onDismiss = { del = false })
}

@Composable
fun ContributeDialog(g: JSONObject, onClose: () -> Unit, onDone: () -> Unit) {
    var amt by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    SofiaDialog(onDismiss = onClose, title = "Abonar a ${g.optString("name")}", confirmText = "Abonar", onConfirm = {
        val a = amt.toDoubleOrNull()
        if (a == null || a <= 0) { err = "Monto válido requerido"; return@SofiaDialog }
        scope.launch {
            try { Api.post("contribute_goal", JSONObject().put("id", g.optInt("id")).put("amount", a)); onDone() }
            catch (e: Exception) { err = e.message }
        }
    }) {
        OutlinedTextField(amt, { amt = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto (L)") }, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
        err?.let { Text(it, color = Brand.Red, fontSize = 12.sp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalForm(onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nueva meta", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre (ej. Viaje, Emergencia)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(target, { target = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto objetivo (L)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(deadline, { deadline = it }, label = { Text("Fecha límite (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Crear meta", {
                val t = target.toDoubleOrNull()
                if (name.isBlank() || t == null || t <= 0) { err = "Nombre y monto válidos"; SoundFx.play("error"); return@GradientButton }
                scope.launch {
                    try {
                        val body = JSONObject().put("name", name.trim()).put("target", t)
                        if (deadline.isNotBlank()) body.put("deadline", deadline)
                        Api.post("goal", body); onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "🎯")
            Spacer(Modifier.height(30.dp))
        }
    }
}
