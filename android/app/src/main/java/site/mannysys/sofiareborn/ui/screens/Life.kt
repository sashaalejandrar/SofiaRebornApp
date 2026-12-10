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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

// ===================== AGENDA =====================
@Composable
fun AgendaScreen() {
    var events by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var calStatus by remember { mutableStateOf<JSONObject?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            try { events = Api.get("agenda_events").arr("events").objs() } catch (_: Exception) {}
            try { calStatus = Api.get("calendar_status") } catch (_: Exception) {}
        }
    }
    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Agenda", "Eventos y recordatorios")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        calStatus?.let { cs ->
            if (cs.optBoolean("connected")) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("📅 Google Calendar conectado", color = Brand.Green, fontSize = 12.sp)
                    TextButton(onClick = {
                        scope.launch { try { Api.post("calendar_sync", JSONObject()); load() } catch (e: Exception) { err = e.message } }
                    }) { Text("Sincronizar", color = Brand.Cyan, fontSize = 12.sp) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(events, key = { it.optInt("id") }) { e ->
                var del by remember { mutableStateOf(false) }
                var edit by remember { mutableStateOf(false) }
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.optString("title"), color = Brand.Text, fontWeight = FontWeight.Bold)
                            Text("${fmtDT(e.optString("starts_at"))} · ${REC_LABELS[e.optString("recurrence")] ?: e.optString("recurrence", "No se repite")}", color = Brand.Muted, fontSize = 11.sp)
                            e.optString("description").takeIf { it.isNotBlank() }?.let { Text(it, color = Brand.Muted, fontSize = 12.sp, maxLines = 2) }
                        }
                        TextButton(onClick = { edit = true }) { Text("✎", color = Brand.Cyan) }
                        TextButton(onClick = { del = true }) { Text("✕", color = Brand.Red) }
                    }
                }
                if (edit) AgendaForm(e, onClose = { edit = false }, onSaved = { edit = false; SoundFx.play("success"); load() })
                if (del) ConfirmDialog("Eliminar evento", "¿Eliminar \"${e.optString("title")}\"?", onConfirm = {
                    scope.launch { try { Api.post("agenda_event_delete", JSONObject().put("id", e.optInt("id"))); load() } catch (e2: Exception) { err = e2.message } }
                }, onDismiss = { del = false })
            }
            if (events.isEmpty()) item { EmptyState("🗓️", "Sin eventos — crea el primero") }
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm || editing != null) AgendaForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); load() })
}

private val REC_LABELS = mapOf("none" to "No se repite", "daily" to "Diario", "weekly" to "Semanal", "monthly" to "Mensual", "yearly" to "Anual")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var title by remember { mutableStateOf(edit?.optString("title") ?: "") }
    var desc by remember { mutableStateOf(edit?.optString("description") ?: "") }
    var starts by remember { mutableStateOf(edit?.optString("starts_at")?.take(16)?.replace('T', ' ') ?: nowLocal()) }
    var rec by remember { mutableStateOf(edit?.optString("recurrence")?.ifBlank { "none" } ?: "none") }
    var reminder by remember { mutableStateOf(edit?.optInt("reminder_minutes", -1)?.takeIf { it >= 0 }?.toString() ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar evento" else "Nuevo evento", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(title, { title = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(starts, { starts = it }, label = { Text("Fecha y hora (AAAA-MM-DD HH:mm)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OptionChips(REC_LABELS.entries.map { it.key to it.value }, rec) { rec = it }
            OutlinedTextField(reminder, { reminder = it.filter(Char::isDigit) }, label = { Text("Recordatorio (min antes, opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors())
            OutlinedTextField(desc, { desc = it }, label = { Text("Descripción") }, modifier = Modifier.fillMaxWidth(), minLines = 2, colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar evento", {
                if (title.isBlank() || starts.isBlank()) { err = "Título y fecha requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("agenda_event_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("title", title.trim()).put("description", desc.trim())
                            .put("starts_at", starts.replace(' ', 'T')).put("recurrence", rec)
                            .put("reminder_minutes", reminder.toIntOrNull() ?: JSONObject.NULL)
                            .put("timezone", java.util.TimeZone.getDefault().id))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== NOTAS =====================
private val NOTE_COLORS = mapOf("lavender" to "Lavanda", "mint" to "Menta", "peach" to "Durazno", "sky" to "Cielo")
private fun noteColor(key: String): androidx.compose.ui.graphics.Color = when (key) {
    "mint" -> Brand.Green; "peach" -> Brand.Gold; "sky" -> Brand.Cyan; else -> Brand.Violet
}

@Composable
fun NotesScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    val notes = (overview?.arr("notes")?.objs() ?: emptyList()).sortedByDescending { it.optInt("is_pinned", 0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Notas", "Ideas y pendientes")
            FilterChip(selected = showNew, onClick = { showNew = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(notes, key = { it.optInt("id") }) { n ->
                val col = noteColor(n.optString("color", "lavender"))
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, col.copy(alpha = 0.4f))) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text((if (n.optInt("is_pinned", 0) != 0) "📌 " else "") + n.optString("title"), color = Brand.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                scope.launch { try { Api.post("toggle_note_pin", JSONObject().put("id", n.optInt("id"))); onRefresh() } catch (_: Exception) {} }
                            }) { Text(if (n.optInt("is_pinned", 0) != 0) "Unpin" else "Pin", color = Brand.Cyan, fontSize = 11.sp) }
                            TextButton(onClick = { editing = n }) { Text("✎", color = Brand.Cyan) }
                            TextButton(onClick = { del = n }) { Text("✕", color = Brand.Red) }
                        }
                        Text(n.optString("body"), color = Brand.Muted, fontSize = 13.sp)
                    }
                }
            }
            if (notes.isEmpty()) item { EmptyState("📝", "Sin notas todavía") }
        }
    }
    if (showNew || editing != null) NoteForm(editing, onClose = { showNew = false; editing = null }, onSaved = { showNew = false; editing = null; SoundFx.play("success"); onRefresh() })
    del?.let { n ->
        ConfirmDialog("Eliminar nota", "¿Eliminar \"${n.optString("title")}\"?", onConfirm = {
            scope.launch { try { Api.post("delete_note", JSONObject().put("id", n.optInt("id"))); onRefresh() } catch (_: Exception) {} }
        }, onDismiss = { del = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var title by remember { mutableStateOf(edit?.optString("title") ?: "") }
    var body by remember { mutableStateOf(edit?.optString("body") ?: "") }
    var color by remember { mutableStateOf(edit?.optString("color")?.ifBlank { "lavender" } ?: "lavender") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar nota" else "Nueva nota", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(title, { title = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(body, { body = it }, label = { Text("Tu nota") }, modifier = Modifier.fillMaxWidth(), minLines = 5, colors = fieldColors())
            OptionChips(NOTE_COLORS.entries.map { it.key to it.value }, color) { color = it }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar nota", {
                if (title.isBlank() || body.isBlank()) { err = "Título y contenido requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("save_note", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("title", title.trim()).put("body", body).put("color", color))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== LISTA DE COMPRAS =====================
@Composable
fun ShoppingScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var search by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val items = (overview?.arr("shoppingItems")?.objs() ?: emptyList()).filter {
        search.isBlank() || it.optString("name").contains(search, true)
    }
    val pending = items.filter { !it.truthy("checked") }
    val done = items.filter { it.truthy("checked") }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Lista de compras", "Marca lo que ya tienes")
            Row {
                if (done.isNotEmpty()) TextButton(onClick = {
                    scope.launch { try { Api.post("shopping_clear_done"); onRefresh() } catch (_: Exception) {} }
                }) { Text("Limpiar", color = Brand.Muted, fontSize = 12.sp) }
                FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋") }, colors = chipColors())
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(search, { search = it }, placeholder = { Text("Buscar…") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(pending, key = { it.optInt("id") }) { i -> ShoppingRow(i, onRefresh, onEdit = { editing = i; showForm = true }) }
            if (done.isNotEmpty()) item { Text("COMPRADOS", color = Brand.Muted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 12.dp)) }
            items(done, key = { it.optInt("id") }) { i -> ShoppingRow(i, onRefresh, onEdit = { editing = i; showForm = true }) }
            if (items.isEmpty()) item { EmptyState("🛒", "Lista vacía") }
        }
    }
    if (showForm || editing != null) ShoppingForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh() })
}

@Composable
private fun ShoppingRow(i: JSONObject, onRefresh: () -> Unit, onEdit: () -> Unit) {
    val scope = rememberCoroutineScope()
    val checked = i.truthy("checked")
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = {
            scope.launch { try { Api.post("shopping_item_toggle", JSONObject().put("id", i.optInt("id"))); onRefresh() } catch (_: Exception) {} }
        }, colors = CheckboxDefaults.colors(checkedColor = Brand.Violet))
        Column(Modifier.weight(1f).clickable { onEdit() }) {
            Text(i.optString("name"), color = if (checked) Brand.Muted else Brand.Text, fontSize = 14.sp,
                textDecoration = if (checked) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
            Text("× ${i.optDouble("quantity", 1.0)}${i.optString("unit").takeIf { it.isNotBlank() }?.let { " $it" } ?: ""}", color = Brand.Muted, fontSize = 11.sp)
        }
        TextButton(onClick = {
            scope.launch { try { Api.post("shopping_item_delete", JSONObject().put("id", i.optInt("id"))); onRefresh() } catch (_: Exception) {} }
        }) { Text("✕", color = Brand.Red) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "") }
    var qty by remember { mutableStateOf(edit?.optDouble("quantity", 1.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "1") }
    var unit by remember { mutableStateOf(edit?.optString("unit") ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar artículo" else "Agregar a la lista", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Producto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(qty, { qty = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Cantidad") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
                OutlinedTextField(unit, { unit = it }, label = { Text("Unidad") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                if (name.isBlank()) { err = "Nombre requerido"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("shopping_item", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("quantity", qty.toDoubleOrNull() ?: 1.0)
                            .put("unit", unit))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== INVENTARIO =====================
@Composable
fun InventoryScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var search by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val items = (overview?.arr("inventoryItems")?.objs() ?: emptyList()).filter {
        search.isBlank() || "${it.optString("name")} ${it.optString("sku")}".contains(search, true)
    }
    val low = items.count { it.optDouble("min_stock", 0.0) > 0 && it.optDouble("stock", 0.0) <= it.optDouble("min_stock", 0.0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Inventario", "Existencias y stock mínimo")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        if (low > 0) {
            Spacer(Modifier.height(8.dp))
            Text("⚠ $low producto(s) en o debajo del stock mínimo", color = Brand.Gold, fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(search, { search = it }, placeholder = { Text("Buscar producto o SKU") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(items, key = { it.optInt("id") }) { i ->
                var del by remember { mutableStateOf(false) }
                var edit by remember { mutableStateOf(false) }
                val isLow = i.optDouble("min_stock", 0.0) > 0 && i.optDouble("stock", 0.0) <= i.optDouble("min_stock", 0.0)
                Card(colors = CardDefaults.cardColors(containerColor = if (isLow) Brand.Gold.copy(alpha = 0.08f) else Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, if (isLow) Brand.Gold.copy(alpha = 0.5f) else Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(i.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                            Text("${i.optString("sku", "—")} · ${i.optDouble("stock")} ${i.optString("unit")} · mín ${i.optDouble("min_stock", 0.0)}", color = Brand.Muted, fontSize = 11.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Api.money(i.optDouble("stock", 0.0) * i.optDouble("unit_cost", 0.0)), color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            Text(Api.money(i.opt("unit_cost")) + "/u", color = Brand.Muted, fontSize = 10.sp)
                        }
                        TextButton(onClick = { edit = true }) { Text("✎", color = Brand.Cyan) }
                        TextButton(onClick = { del = true }) { Text("✕", color = Brand.Red) }
                    }
                }
                if (edit) InventoryForm(i, onClose = { edit = false }, onSaved = { edit = false; SoundFx.play("success"); onRefresh() })
                if (del) ConfirmDialog("Eliminar", "¿Eliminar \"${i.optString("name")}\"?", onConfirm = {
                    scope.launch { try { Api.post("inventory_item_delete", JSONObject().put("id", i.optInt("id"))); onRefresh() } catch (_: Exception) {} }
                }, onDismiss = { del = false })
            }
            if (items.isEmpty()) item { EmptyState("📦", "Sin productos en inventario") }
        }
    }
    if (showForm || editing != null) InventoryForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "") }
    var sku by remember { mutableStateOf(edit?.optString("sku") ?: "") }
    var stock by remember { mutableStateOf(edit?.optDouble("stock", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "0") }
    var minStock by remember { mutableStateOf(edit?.optDouble("min_stock", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "0") }
    var unit by remember { mutableStateOf(edit?.optString("unit") ?: "") }
    var cost by remember { mutableStateOf(edit?.optDouble("unit_cost", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "0") }
    var currency by remember { mutableStateOf((edit?.optString("currency") ?: "HNL").ifBlank { "HNL" }) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar producto" else "Nuevo producto", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Producto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(sku, { sku = it }, label = { Text("SKU") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(stock, { stock = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Existencia") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
                OutlinedTextField(minStock, { minStock = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Stock mín.") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(unit, { unit = it }, label = { Text("Unidad") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
                OutlinedTextField(cost, { cost = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Costo unit.") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            }
            OptionChips(listOf("HNL" to "HNL", "USD" to "USD"), currency) { currency = it }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                if (name.isBlank()) { err = "Nombre requerido"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("inventory_item", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("sku", sku.trim())
                            .put("stock", stock.toDoubleOrNull() ?: 0.0).put("min_stock", minStock.toDoubleOrNull() ?: 0.0)
                            .put("unit", unit.trim()).put("unit_cost", cost.toDoubleOrNull() ?: 0.0)
                            .put("currency", currency))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== PRODUCTOS / REFERENCIAS =====================
@Composable
fun ProductsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var suggestions by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var aiMode by remember { mutableStateOf(false) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val refs = overview?.arr("productReferences")?.objs() ?: emptyList()
    val refNames = refs.map { it.optString("name").lowercase() }.toSet()

    fun load() { scope.launch { try { val r = Api.get("product_suggestions"); suggestions = r.arr("suggestions").objs(); aiMode = r.optBoolean("ai") } catch (_: Exception) {} } }
    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Productos", "Precios de referencia")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        err?.let { Text(it, color = Brand.Red, fontSize = 12.sp) }
        if (suggestions.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionCard("Sugerencias detectadas${if (aiMode) " (IA)" else ""}") {
                suggestions.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.optString("name"), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${s.optInt("occurrences")} veces · prom. ${Api.money(s.opt("average_amount"))}", color = Brand.Muted, fontSize = 11.sp)
                        }
                        if (!refNames.contains(s.optString("name").lowercase())) {
                            TextButton(onClick = {
                                scope.launch {
                                    try { Api.post("save_product_reference", JSONObject()
                                        .put("name", s.optString("name")).put("unit_label", s.optString("unit_label", "unidad"))
                                        .put("unit_price", s.optDouble("average_amount", s.optDouble("unit_price", 0.0))).put("kind", "expense").put("source", "transaction"))
                                        load(); onRefresh() } catch (e: Exception) { err = e.message }
                                }
                            }) { Text("Guardar", color = Brand.Cyan, fontSize = 12.sp) }
                        } else Chip("Guardado", Brand.Green)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(refs, key = { it.optInt("id") }) { r ->
                var del by remember { mutableStateOf(false) }
                var edit by remember { mutableStateOf(false) }
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                            Text("${r.optString("unit_label", "unidad")} · ${if (r.optString("kind") == "income") "Ingreso" else "Gasto"}", color = Brand.Muted, fontSize = 11.sp)
                        }
                        Text(Api.money(r.opt("unit_price")), color = Brand.Text, fontWeight = FontWeight.ExtraBold)
                        TextButton(onClick = { edit = true }) { Text("✎", color = Brand.Cyan) }
                        TextButton(onClick = { del = true }) { Text("✕", color = Brand.Red) }
                    }
                }
                if (edit) ProductRefForm(r, onClose = { edit = false }, onSaved = { edit = false; SoundFx.play("success"); onRefresh(); load() })
                if (del) ConfirmDialog("Eliminar", "¿Eliminar referencia \"${r.optString("name")}\"?", onConfirm = {
                    scope.launch { try { Api.post("delete_product_reference", JSONObject().put("id", r.optInt("id"))); onRefresh(); load() } catch (_: Exception) {} }
                }, onDismiss = { del = false })
            }
            if (refs.isEmpty() && suggestions.isEmpty()) item { EmptyState("🏷️", "Sin referencias — agrega productos con su precio") }
        }
    }
    if (showForm || editing != null) ProductRefForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh(); load() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductRefForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "") }
    var unit by remember { mutableStateOf(edit?.optString("unit_label")?.ifBlank { "unidad" } ?: "unidad") }
    var price by remember { mutableStateOf(edit?.optDouble("unit_price", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var kind by remember { mutableStateOf(edit?.optString("kind")?.ifBlank { "expense" } ?: "expense") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar referencia" else "Nueva referencia", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(unit, { unit = it }, label = { Text("Unidad (unidad, lb, litro…)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(price, { price = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Precio por unidad") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OptionChips(listOf("expense" to "Gasto", "income" to "Ingreso"), kind) { kind = it }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                val p = price.toDoubleOrNull()
                if (name.isBlank() || p == null || p <= 0) { err = "Nombre y precio válidos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("save_product_reference", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("unit_label", unit.trim()).put("unit_price", p).put("kind", kind))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== WISHLIST =====================
@Composable
fun WishlistScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() { scope.launch { try { items = Api.get("wish_items").arr("items").objs() } catch (e: Exception) { err = e.message } } }
    LaunchedEffect(Unit) { load() }
    val pending = items.filter { !it.optInt("bought", 0).let { b -> b != 0 } }
    val bought = items.filter { it.optInt("bought", 0) != 0 }
    val totalWanted = pending.sumOf { it.optDouble("target_price", 0.0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Lista de deseos", "Lo que quieres comprar")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Pendientes", "${pending.size}", Brand.Text), Triple("Precio meta", Api.money(totalWanted), Brand.Magenta), Triple("Conseguidos", "${bought.size}", Brand.Green))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(pending, key = { it.optInt("id") }) { i -> WishCard(i, onRefresh = { load() }, onEdit = { editing = i; showForm = true }, onDelete = { scope.launch { try { Api.post("wish_delete", JSONObject().put("id", i.optInt("id"))); load() } catch (e: Exception) { err = e.message } } }) }
            if (bought.isNotEmpty()) item { Text("CONSEGUIDOS", color = Brand.Muted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 10.dp)) }
            items(bought, key = { it.optInt("id") }) { i -> WishCard(i, onRefresh = { load() }, onEdit = { editing = i; showForm = true }, onDelete = { scope.launch { try { Api.post("wish_delete", JSONObject().put("id", i.optInt("id"))); load() } catch (e: Exception) { err = e.message } } }) }
            if (items.isEmpty()) item { EmptyState("💫", "Tu lista está vacía") }
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm || editing != null) WishForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); load() })
}

private val WISH_STARS = listOf("☆", "★", "★★", "★★★")

@Composable
private fun WishCard(i: JSONObject, onRefresh: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val scope = rememberCoroutineScope()
    val bought = i.optInt("bought", 0) != 0
    val days = daysSince(i.optString("created_at")) ?: 0
    Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(i.optString("name"), color = if (bought) Brand.Muted else Brand.Text, fontWeight = FontWeight.Bold,
                        textDecoration = if (bought) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                    Text(WISH_STARS.getOrElse(i.optInt("priority", 0).coerceIn(0, 3)) { "☆" } +
                        (i.optDouble("target_price", 0.0).takeIf { it > 0 }?.let { " · ${Api.money(it)}" } ?: ""), color = Brand.Magenta, fontSize = 11.sp)
                }
                TextButton(onClick = {
                    scope.launch { try { Api.post("wish_toggle", JSONObject().put("id", i.optInt("id"))); onRefresh() } catch (_: Exception) {} }
                }) { Text(if (bought) "Reabrir" else "✓", color = Brand.Green, fontSize = 12.sp) }
                TextButton(onClick = onEdit) { Text("✎", color = Brand.Cyan) }
                TextButton(onClick = onDelete) { Text("✕", color = Brand.Red) }
            }
            if (!bought && days > 0) Text("Llevas $days día(s) pensándolo", color = if (days >= 7) Brand.Gold else Brand.Muted, fontSize = 11.sp)
            i.optString("note").takeIf { it.isNotBlank() }?.let { Text(it, color = Brand.Muted, fontSize = 12.sp) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "") }
    var price by remember { mutableStateOf(edit?.optDouble("target_price", 0.0)?.takeIf { it > 0 }?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var url by remember { mutableStateOf(edit?.optString("url") ?: "") }
    var note by remember { mutableStateOf(edit?.optString("note") ?: "") }
    var priority by remember { mutableStateOf(edit?.optInt("priority", 0) ?: 0) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar deseo" else "Nuevo deseo", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("¿Qué quieres?") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(price, { price = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Precio meta (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(url, { url = it }, label = { Text("Enlace (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OptionChips(listOf("0" to "Normal", "1" to "★ Quiero", "2" to "★★ Mucho", "3" to "★★★ Sueño"), priority.toString()) { priority = it.toInt() }
            OutlinedTextField(note, { note = it }, label = { Text("Nota (opcional)") }, modifier = Modifier.fillMaxWidth(), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar deseo", {
                if (name.isBlank()) { err = "Nombre requerido"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("wish_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("target_price", price.toDoubleOrNull() ?: JSONObject.NULL)
                            .put("url", url).put("note", note.trim())
                            .put("priority", priority))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== SOBRES (ENVELOPES) =====================
private val ENV_COLORS = listOf("#a93bff", "#19d4e8", "#ff7a59", "#ffd166", "#6bcb77", "#4d96ff", "#f15bb5", "#8d99ae")
private val ENV_ICONS = listOf("◈", "🍔", "🚌", "🏠", "🎬", "💊", "👕", "📱", "🎮", "✈️", "🐾", "💇")

@Composable
fun EnvelopesScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var del by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    val envelopes = overview?.arr("envelopes")?.objs() ?: emptyList()
    val totalAlloc = envelopes.sumOf { it.optDouble("monthly_amount", 0.0) }
    val totalSpent = envelopes.sumOf { it.optDouble("spent", 0.0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Sobres", "Reparte tu mes en sobres")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        if (envelopes.isNotEmpty()) {
            KpiRow(Triple("Asignado", Api.money(totalAlloc), Brand.Cyan), Triple("Gastado", Api.money(totalSpent), Brand.Red), Triple("Disponible", Api.money(totalAlloc - totalSpent), if (totalAlloc - totalSpent < 0) Brand.Red else Brand.Green))
            Spacer(Modifier.height(12.dp))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(envelopes, key = { it.optInt("id") }) { e ->
                val alloc = e.optDouble("monthly_amount", 0.0)
                val spent = e.optDouble("spent", 0.0)
                val pct = if (alloc > 0) (spent / alloc * 100).toInt().coerceIn(0, 100) else 0
                val color = parseColor(e.optString("color"), Brand.Violet)
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f))) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { Text(e.optString("icon", "◈"), fontSize = 18.sp) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                                Text("${Api.money(alloc)} asignado", color = Brand.Muted, fontSize = 11.sp)
                            }
                            Text("$pct%", color = Brand.Text, fontWeight = FontWeight.ExtraBold)
                            TextButton(onClick = { editing = e }) { Text("✎", color = Brand.Cyan) }
                            TextButton(onClick = { del = e }) { Text("✕", color = Brand.Red) }
                        }
                        LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(7.dp).clip(RoundedCornerShape(99.dp)), color = if (pct >= 100) Brand.Red else color, trackColor = Brand.Border)
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Gastado: ${Api.money(spent)}", color = Brand.Muted, fontSize = 11.sp)
                            Text("Queda: ${Api.money((alloc - spent).coerceAtLeast(0.0))}", color = if (alloc - spent < 0) Brand.Red else Brand.Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (envelopes.isEmpty()) item {
                EmptyState("✉️", "Sin sobres — divide tu dinero del mes")
                GradientButton("Crear mi primer sobre", { showForm = true; editing = null }, Modifier.fillMaxWidth(), "◈")
            }
        }
    }
    if (showForm || editing != null) EnvelopeForm(editing, envelopes.size, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh() })
    del?.let { e ->
        ConfirmDialog("Eliminar sobre", "¿Eliminar \"${e.optString("name")}\"? Los movimientos quedan sin sobre.", onConfirm = {
            scope.launch { try { Api.post("envelope_delete", JSONObject().put("id", e.optInt("id"))); onRefresh() } catch (_: Exception) {} }
        }, onDismiss = { del = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnvelopeForm(edit: JSONObject?, idx: Int, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "") }
    var amount by remember { mutableStateOf(edit?.optDouble("monthly_amount", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var color by remember { mutableStateOf(edit?.optString("color")?.ifBlank { null }?.let { it } ?: ENV_COLORS[idx % ENV_COLORS.size]) }
    var icon by remember { mutableStateOf(edit?.optString("icon")?.ifBlank { null }?.let { it } ?: ENV_ICONS[idx % ENV_ICONS.size]) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (edit != null) "Editar sobre" else "Nuevo sobre", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre del sobre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Asignación mensual") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            Text("Color", color = Brand.Muted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ENV_COLORS.forEach { c ->
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(parseColor(c, Brand.Violet)).clickable { color = c }, contentAlignment = Alignment.Center) {
                        if (color == c) Text("✓", color = Brand.Text, fontSize = 14.sp)
                    }
                }
            }
            Text("Ícono", color = Brand.Muted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ENV_ICONS.forEach { ic ->
                    Surface(shape = RoundedCornerShape(8.dp), color = if (icon == ic) Brand.Violet.copy(alpha = 0.3f) else Brand.SurfaceHi, modifier = Modifier.clickable { icon = ic }) {
                        Text(ic, fontSize = 18.sp, modifier = Modifier.padding(6.dp))
                    }
                }
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar sobre", {
                if (name.isBlank() || amount.toDoubleOrNull() == null) { err = "Nombre y monto requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("envelope_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("monthly_amount", amount.toDoubleOrNull() ?: 0.0)
                            .put("color", color).put("icon", icon))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== CATEGORÍAS =====================
@Composable
fun CategoriesScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var del by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    val cats = overview?.arr("categories")?.objs() ?: emptyList()
    val expense = cats.filter { it.optString("kind") == "expense" }
    val income = cats.filter { it.optString("kind") == "income" }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Categorías", "Gastos e ingresos con su color")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            item { Text("GASTOS", color = Brand.Red, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
            items(expense, key = { it.optInt("id") }) { c -> CategoryRow(c, onRefresh = onRefresh, onEdit = { editing = c; showForm = true }, onDelete = { del = c }) }
            item { Text("INGRESOS", color = Brand.Green, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp)) }
            items(income, key = { it.optInt("id") }) { c -> CategoryRow(c, onRefresh = onRefresh, onEdit = { editing = c; showForm = true }, onDelete = { del = c }) }
        }
    }
    if (showForm || editing != null) CategoryForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh() })
    del?.let { c ->
        ConfirmDialog("Eliminar categoría", "¿Eliminar \"${c.optString("name")}\"?", onConfirm = {
            scope.launch { try { Api.post("category_delete", JSONObject().put("id", c.optInt("id")).put("reassign_to", 0)); onRefresh() } catch (_: Exception) {} }
        }, onDismiss = { del = null })
    }
}

@Composable
private fun CategoryRow(c: JSONObject, onRefresh: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(99.dp)).background(parseColor(c.optString("color"), Brand.Violet)))
            Spacer(Modifier.width(10.dp))
            Text(c.optString("name"), color = Brand.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text("✎", color = Brand.Cyan) }
            TextButton(onClick = onDelete) { Text("✕", color = Brand.Red) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "") }
    var kind by remember { mutableStateOf(edit?.optString("kind")?.ifBlank { "expense" } ?: "expense") }
    var color by remember { mutableStateOf(edit?.optString("color")?.ifBlank { "#a93bff" } ?: "#a93bff") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (edit != null) "Editar categoría" else "Nueva categoría", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OptionChips(listOf("expense" to "Gasto", "income" to "Ingreso"), kind) { kind = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ENV_COLORS.forEach { c ->
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(parseColor(c, Brand.Violet)).clickable { color = c }, contentAlignment = Alignment.Center) {
                        if (color == c) Text("✓", color = Brand.Text, fontSize = 14.sp)
                    }
                }
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                if (name.isBlank()) { err = "Nombre requerido"; return@GradientButton }
                scope.launch {
                    try { Api.post("category_save", JSONObject().put("id", edit?.optInt("id") ?: JSONObject.NULL).put("name", name.trim()).put("kind", kind).put("color", color)); onSaved() }
                    catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

private data class AllocRow(val label: String, val amount: Double, val pct: Int, val color: androidx.compose.ui.graphics.Color, val desc: String)

// ===================== DISTRIBUCIÓN 50/30/20 =====================
@Composable
fun AllocationScreen(overview: JSONObject?) {
    var income by remember { mutableStateOf("") }
    val incomeValue = income.toDoubleOrNull() ?: overview?.optJSONObject("totals")?.optDouble("income", 0.0) ?: 0.0
    val needs = (incomeValue * 50).toInt()
    val wants = (incomeValue * 30).toInt()
    val savings = incomeValue - needs - wants
    val realExpense = overview?.optJSONObject("totals")?.optDouble("expense", 0.0) ?: 0.0
    val expensePct = if (incomeValue > 0) (realExpense / incomeValue * 100).toInt() else 0

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        ScreenHeader("Distribución 50/30/20", "La mitad para vivir, un tercio para disfrutar, el resto para tu futuro")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(income, { income = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Ingreso mensual (vacío = ingresos del mes)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
        Spacer(Modifier.height(16.dp))
        listOf(
            AllocRow("Necesidades", needs.toDouble(), 50, Brand.Cyan, "Vivienda, comida, transporte, servicios"),
            AllocRow("Deseos", wants.toDouble(), 30, Brand.Violet, "Ocio, salidas, compras no esenciales"),
            AllocRow("Ahorro", savings, 20, Brand.Green, "Metas, fondo de emergencia, inversiones"),
        ).forEach { row ->
            SectionCard(row.label) {
                Text("${row.pct}% · ${Api.money(row.amount)}", color = row.color, fontWeight = FontWeight.ExtraBold)
                LinearProgressIndicator(progress = { row.pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp).clip(RoundedCornerShape(99.dp)), color = row.color, trackColor = Brand.Border)
                Text(row.desc, color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(10.dp))
        }
        if (incomeValue > 0) {
            SectionCard("Tu mes real vs la regla") {
                KpiRow(
                    Triple("Gastaste", Api.money(realExpense), Brand.Red),
                    Triple("Gasto vs 50%", "$expensePct%", if (expensePct > 50) Brand.Red else Brand.Green),
                    Triple("Deberías ahorrar", Api.money(savings), Brand.Green),
                )
                Text(
                    if (expensePct > 50) "⚠ Tus gastos superan el 50% de tus ingresos — revisa necesidades o recorta deseos."
                    else "✓ Vas dentro de la regla. Lo ideal es que el ahorro del 20% vaya directo a tus metas.",
                    color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}
