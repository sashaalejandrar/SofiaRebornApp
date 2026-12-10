package site.mannysys.sofiareborn.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

// ===================== SEGUROS / PÓLIZAS =====================
private val SEGURO_TIPOS = mapOf("seguro" to "Seguro", "garantia" to "Garantía", "poliza" to "Póliza")
private val SEGURO_FREQS = mapOf("mensual" to "Mensual", "trimestral" to "Trimestral", "semestral" to "Semestral", "anual" to "Anual")

@Composable
fun SegurosScreen() {
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var summary by remember { mutableStateOf<JSONObject?>(null) }
    var filter by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var del by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            try { items = Api.get("seguro_list", if (filter.isBlank()) emptyMap() else mapOf("tipo" to filter)).arr("items").objs() } catch (e: Exception) { err = e.message }
            try { summary = Api.get("seguro_summary") } catch (_: Exception) {}
        }
    }
    LaunchedEffect(filter) { load() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Seguros y garantías", "Pólizas, vencimientos y primas")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        summary?.let { s ->
            Spacer(Modifier.height(10.dp))
            KpiRow(
                Triple("Registros", "${s.optInt("total")}", Brand.Text),
                Triple("Vencidos", "${s.optInt("vencidos")}", if (s.optInt("vencidos") > 0) Brand.Red else Brand.Green),
                Triple("Próx. 30d", "${s.optInt("proximos_30")}", Brand.Gold),
                Triple("Prima anual", Api.money(s.opt("prima_anual")), Brand.Cyan),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("" to "Todos", "seguro" to "Seguros", "garantia" to "Garantías", "poliza" to "Pólizas").forEach { (k, label) ->
                FilterChip(selected = filter == k, onClick = { filter = k; SoundFx.play("click") }, label = { Text(label, fontSize = 11.sp) }, colors = chipColors())
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(items, key = { it.optInt("id") }) { i ->
                val dias = i.opt("dias_para_pago")?.let { if (it is Number) it.toInt() else null }
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(i.optString("nombre"), color = Brand.Text, fontWeight = FontWeight.Bold)
                                Text("${SEGURO_TIPOS[i.optString("tipo")] ?: i.optString("tipo")} · ${i.optString("proveedor").ifBlank { "—" }}", color = Brand.Muted, fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Api.money(i.opt("prima")), color = Brand.Text, fontWeight = FontWeight.ExtraBold)
                                Text(SEGURO_FREQS[i.optString("frecuencia")] ?: i.optString("frecuencia"), color = Brand.Muted, fontSize = 10.sp)
                            }
                        }
                        i.optString("proximo_pago").takeIf { it.isNotBlank() }?.let { d ->
                            Text(
                                "Próximo pago: ${Api.fmtDate(d)}" + (dias?.let { " ($it días)" } ?: ""),
                                color = when { dias == null -> Brand.Muted; dias <= 0 -> Brand.Red; dias <= 30 -> Brand.Gold; else -> Brand.Green },
                                fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            OutlinedButton(onClick = { editing = i }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Editar", fontSize = 11.sp) }
                            OutlinedButton(onClick = { del = i }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Red)) { Text("✕", fontSize = 11.sp) }
                        }
                    }
                }
            }
            if (items.isEmpty()) item { EmptyState("🛡️", "Sin seguros registrados") }
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm || editing != null) SeguroForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); load() })
    del?.let { i ->
        ConfirmDialog("Eliminar", "¿Eliminar \"${i.optString("nombre")}\"?", onConfirm = {
            scope.launch { try { Api.post("seguro_delete", JSONObject().put("id", i.optInt("id"))); load() } catch (e: Exception) { err = e.message } }
        }, onDismiss = { del = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeguroForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var nombre by remember { mutableStateOf(edit?.optString("nombre") ?: "") }
    var tipo by remember { mutableStateOf(edit?.optString("tipo")?.ifBlank { "seguro" } ?: "seguro") }
    var proveedor by remember { mutableStateOf(edit?.optString("proveedor") ?: "") }
    var numero by remember { mutableStateOf(edit?.optString("numero") ?: "") }
    var prima by remember { mutableStateOf(edit?.optDouble("prima", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var freq by remember { mutableStateOf(edit?.optString("frecuencia")?.ifBlank { "anual" } ?: "anual") }
    var proximo by remember { mutableStateOf(edit?.optString("proximo_pago")?.take(10) ?: "") }
    var notas by remember { mutableStateOf(edit?.optString("notas") ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar registro" else "Nuevo seguro / garantía", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre (ej. Seguro de auto)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OptionChips(SEGURO_TIPOS.entries.map { it.key to it.value }, tipo) { tipo = it }
            OutlinedTextField(proveedor, { proveedor = it }, label = { Text("Proveedor / aseguradora") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(numero, { numero = it }, label = { Text("Número de póliza") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(prima, { prima = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Prima") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
                OutlinedTextField(proximo, { proximo = it.filter(Char::isDigit).take(10) }, label = { Text("Próx. pago AAAA-MM-DD") }, modifier = Modifier.weight(1.4f), singleLine = true, colors = fieldColors())
            }
            OptionChips(SEGURO_FREQS.entries.map { it.key to it.value }, freq) { freq = it }
            OutlinedTextField(notas, { notas = it }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth(), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                if (nombre.isBlank() || prima.toDoubleOrNull() == null) { err = "Nombre y prima requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("seguro_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("nombre", nombre.trim()).put("tipo", tipo).put("proveedor", proveedor.trim())
                            .put("numero", numero.trim()).put("prima", prima.toDoubleOrNull() ?: 0.0)
                            .put("frecuencia", freq).put("proximo_pago", proximo).put("notas", notas.trim()))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== ACTIVOS =====================
private val ACTIVO_TIPOS = mapOf(
    "ahorro" to "Ahorro", "inversion" to "Inversión", "inmueble" to "Inmueble",
    "vehiculo" to "Vehículo", "negocio" to "Negocio", "otro" to "Otro",
)

@Composable
fun ActivosScreen() {
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var del by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() { scope.launch { try { items = Api.get("activo_list").arr("items").objs() } catch (e: Exception) { err = e.message } } }
    LaunchedEffect(Unit) { load() }
    val total = items.sumOf { it.optDouble("valor", 0.0) }
    val byType = items.groupBy { it.optString("tipo") }.mapValues { (_, l) -> l.sumOf { it.optDouble("valor", 0.0) } }.toList().sortedByDescending { it.second }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Activos", "Bienes y patrimonios que posees")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Total activos", Api.money(total), Brand.Green), Triple("Registros", "${items.size}", Brand.Text))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(items, key = { it.optInt("id") }) { i ->
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(i.optString("nombre"), color = Brand.Text, fontWeight = FontWeight.Bold)
                            Text(ACTIVO_TIPOS[i.optString("tipo")] ?: i.optString("tipo"), color = Brand.Muted, fontSize = 11.sp)
                        }
                        Text(Api.money(i.opt("valor")), color = Brand.Green, fontWeight = FontWeight.ExtraBold)
                        TextButton(onClick = { editing = i }) { Text("✎", color = Brand.Cyan) }
                        TextButton(onClick = { del = i }) { Text("✕", color = Brand.Red) }
                    }
                }
            }
            if (byType.isNotEmpty()) item {
                SectionCard("Por tipo") {
                    byType.forEach { (t, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ACTIVO_TIPOS[t] ?: t, color = Brand.Muted, fontSize = 12.sp)
                            Text(Api.money(v), color = Brand.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (items.isEmpty()) item { EmptyState("💎", "Sin activos — registra tus bienes") }
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm || editing != null) ActivoForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); load() })
    del?.let { i ->
        ConfirmDialog("Eliminar", "¿Eliminar \"${i.optString("nombre")}\"?", onConfirm = {
            scope.launch { try { Api.post("activo_delete", JSONObject().put("id", i.optInt("id"))); load() } catch (e: Exception) { err = e.message } }
        }, onDismiss = { del = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivoForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var nombre by remember { mutableStateOf(edit?.optString("nombre") ?: "") }
    var tipo by remember { mutableStateOf(edit?.optString("tipo")?.ifBlank { "otro" } ?: "otro") }
    var valor by remember { mutableStateOf(edit?.optDouble("valor", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var notas by remember { mutableStateOf(edit?.optString("notas") ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar activo" else "Nuevo activo", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre (ej. Casa, carro…)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OptionChips(ACTIVO_TIPOS.entries.map { it.key to it.value }, tipo) { tipo = it }
            OutlinedTextField(valor, { valor = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Valor estimado") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(notas, { notas = it }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth(), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                if (nombre.isBlank() || valor.toDoubleOrNull() == null) { err = "Nombre y valor requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("activo_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("nombre", nombre.trim()).put("tipo", tipo)
                            .put("valor", valor.toDoubleOrNull() ?: 0.0).put("notas", notas.trim()))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== PATRIMONIO NETO =====================
@Composable
fun PatrimonioScreen() {
    var summary by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { scope.launch { try { summary = Api.get("patrimonio_summary") } catch (e: Exception) { err = e.message } } }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        ScreenHeader("Patrimonio neto", "Activos menos deudas")
        Spacer(Modifier.height(12.dp))
        val neto = summary?.optDouble("patrimonio_neto", 0.0) ?: 0.0
        SectionCard("Tu patrimonio") {
            Text(Api.money(neto), color = if (neto >= 0) Brand.Green else Brand.Red, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
            Text(if (neto >= 0) "Estás en positivo — sigue construyendo" else "Tus deudas superan tus activos — prioriza pagar", color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(12.dp))
        KpiRow(
            Triple("Activos", Api.money(summary?.opt("activos_total")), Brand.Green),
            Triple("Pasivos", Api.money(summary?.opt("pasivos_total")), Brand.Red),
        )
        Spacer(Modifier.height(8.dp))
        Text("${summary?.optInt("activos_count") ?: 0} activo(s) · ${summary?.optInt("pasivos_count") ?: 0} deuda(s)", color = Brand.Muted, fontSize = 11.sp)
        summary?.arr("por_tipo")?.objs()?.let { tipos ->
            if (tipos.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SectionCard("Activos por tipo") {
                    tipos.forEach { t ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ACTIVO_TIPOS[t.optString("tipo")] ?: t.optString("tipo"), color = Brand.Muted, fontSize = 13.sp)
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Api.money(t.opt("t")), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${t.optInt("c")} registro(s)", color = Brand.Muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
        err?.let { Text(it, color = Brand.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(110.dp))
    }
}

// ===================== NEGOCIO =====================
@Composable
fun BusinessScreen(onNavigate: (String) -> Unit = {}) {
    var workspaces by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var overview by remember { mutableStateOf<JSONObject?>(null) }
    var txns by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var showBizForm by remember { mutableStateOf(false) }
    var showTxForm by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    var insight by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    var selectedId by remember { mutableIntStateOf(0) }

    fun loadOverview(bizId: Int) {
        scope.launch {
            try {
                overview = Api.get("business_overview", if (bizId > 0) mapOf("business_id" to bizId.toString()) else emptyMap())
                val ws = overview?.arr("workspaces")?.objs() ?: emptyList()
                workspaces = ws
                val bid = overview?.optJSONObject("business")?.optInt("id") ?: 0
                if (bid > 0) {
                    try { txns = Api.get("business_transactions", mapOf("business_id" to bid.toString())).arr("transactions").objs() } catch (_: Exception) { txns = emptyList() }
                } else txns = emptyList()
            } catch (e: Exception) { err = e.message }
        }
    }
    LaunchedEffect(Unit) { loadOverview(0) }

    val totals = overview?.optJSONObject("totals")
    val bal = totals?.optDouble("balance", 0.0) ?: 0.0

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Negocio", "Ventas, gastos y caja del negocio")
            FilterChip(selected = showBizForm, onClick = { showBizForm = true; SoundFx.play("click") }, label = { Text("＋ Negocio") }, colors = chipColors())
        }
        Spacer(Modifier.height(8.dp))
        if (workspaces.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(workspaces, key = { it.optInt("id") }) { w ->
                    FilterChip(selected = overview?.optJSONObject("business")?.optInt("id") == w.optInt("id"),
                        onClick = { SoundFx.play("click"); selectedId = w.optInt("id"); loadOverview(w.optInt("id")) },
                        label = { Text(w.optString("name"), fontSize = 11.sp) }, colors = chipColors())
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (overview?.optJSONObject("business") != null) {
            Spacer(Modifier.height(8.dp))
            SectionCard("Balance del negocio") {
                Text(Api.money(bal) + " " + overview!!.optJSONObject("business")!!.optString("currency", "HNL"), color = if (bal >= 0) Brand.Green else Brand.Red, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text("Ventas mes: ${Api.money(totals?.opt("sales_month"))} · Gastos: ${Api.money(totals?.opt("expense"))}", color = Brand.Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = showTxForm, onClick = { showTxForm = true; SoundFx.play("click") }, label = { Text("＋ Movimiento") }, colors = chipColors())
                FilterChip(selected = showTransfer, onClick = { showTransfer = true; SoundFx.play("click") }, label = { Text("⇄ Transferir") }, colors = chipColors())
                SuggestionChip(if (busy) "Analizando…" else "✦ Insight IA") {
                    if (!busy) {
                        busy = true; insight = null
                        scope.launch {
                            try { insight = Api.post("business_insight", JSONObject().put("business_id", overview!!.optJSONObject("business")!!.optInt("id"))).optString("message", "").ifBlank { "Sin sugerencia." } }
                            catch (e: Exception) { err = e.message }
                            busy = false
                        }
                    }
                }
            }
            insight?.let { Spacer(Modifier.height(8.dp)); SectionCard("Insight de Sofi") { Text(it, color = Brand.Text, fontSize = 13.sp) } }
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
                items(txns, key = { it.optInt("id") }) { t ->
                    val income = t.optString("kind") == "income"
                    Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (income) "↗" else "↘", color = if (income) Brand.Green else Brand.Red, fontSize = 16.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.optString("description"), color = Brand.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${t.optString("category_name", "General")} · ${Api.fmtDate(t.optString("occurred_at"))}", color = Brand.Muted, fontSize = 10.sp)
                            }
                            Text((if (income) "+" else "−") + Api.money(t.opt("amount")), color = if (income) Brand.Green else Brand.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            TextButton(onClick = {
                                scope.launch { try { Api.post("business_transaction_delete", JSONObject().put("id", t.optInt("id"))); loadOverview(overview!!.optJSONObject("business")!!.optInt("id")) } catch (e: Exception) { err = e.message } }
                            }) { Text("✕", color = Brand.Red) }
                        }
                    }
                }
                if (txns.isEmpty()) item { EmptyState("🏢", "Sin movimientos del negocio") }
            }
        } else {
            Spacer(Modifier.height(40.dp))
            EmptyState("🏪", "Crea tu primer espacio de negocio")
            GradientButton("Crear negocio", { showBizForm = true }, Modifier.fillMaxWidth(), "🏢")
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }

    if (showBizForm) BusinessForm(onClose = { showBizForm = false }, onSaved = { showBizForm = false; SoundFx.play("success"); loadOverview(0) })
    if (showTxForm && overview?.optJSONObject("business") != null) BusinessTxForm(overview!!.optJSONObject("business")!!.optInt("id"), onClose = { showTxForm = false }, onSaved = { showTxForm = false; SoundFx.play("success"); loadOverview(overview!!.optJSONObject("business")!!.optInt("id")) })
    if (showTransfer && overview?.optJSONObject("business") != null) TransferDialog(overview!!.optJSONObject("business")!!.optInt("id"), overview!!.optJSONObject("business")!!.optString("name"), onClose = { showTransfer = false }, onDone = { showTransfer = false; SoundFx.play("coin"); loadOverview(overview!!.optJSONObject("business")!!.optInt("id")) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessForm(onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("HNL") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nuevo espacio de negocio", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre del negocio") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OptionChips(listOf("HNL" to "Lempiras", "USD" to "Dólares", "MXN" to "Pesos MX", "EUR" to "Euros"), currency) { currency = it }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Crear", {
                if (name.isBlank()) { err = "Nombre requerido"; return@GradientButton }
                scope.launch { try { Api.post("business_workspace", JSONObject().put("name", name.trim()).put("currency", currency)); onSaved() } catch (e: Exception) { err = e.message; SoundFx.play("error") } }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessTxForm(businessId: Int, onClose: () -> Unit, onSaved: () -> Unit) {
    var kind by remember { mutableStateOf("expense") }
    var desc by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("General") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(todayStr()) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Movimiento del negocio", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OptionChips(listOf("expense" to "Gasto", "income" to "Venta / ingreso"), kind) { kind = it }
            OutlinedTextField(desc, { desc = it }, label = { Text("Concepto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(cat, { cat = it }, label = { Text("Categoría") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
                OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            }
            OutlinedTextField(date, { date = it.filter(Char::isDigit).take(10) }, label = { Text("Fecha AAAA-MM-DD") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                if (desc.isBlank() || amount.toDoubleOrNull() == null || date.length != 10) { err = "Concepto, monto y fecha requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("business_transaction", JSONObject()
                            .put("business_id", businessId).put("kind", kind).put("description", desc.trim())
                            .put("category_name", cat.ifBlank { "General" }).put("amount", amount.toDoubleOrNull() ?: 0.0).put("occurred_at", date))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
fun TransferDialog(businessId: Int, bizName: String, onClose: () -> Unit, onDone: () -> Unit) {
    var dir by remember { mutableStateOf("to_personal") }
    var type by remember { mutableStateOf("salary") }
    var other by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(todayStr()) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val typesToPersonal = listOf("loan" to "Préstamo", "salary" to "Salario", "other" to "Otro")
    val typesToBiz = listOf("capital" to "Capital", "salary" to "Salario", "other" to "Otro")
    SofiaDialog(onDismiss = onClose, title = "Transferir · $bizName", confirmText = "Transferir", onConfirm = {
        val a = amount.toDoubleOrNull()
        if (a == null || a <= 0 || date.length != 10) { err = "Monto y fecha válidos"; return@SofiaDialog }
        if (type == "other" && other.isBlank()) { err = "Escribe el concepto"; return@SofiaDialog }
        scope.launch {
            try {
                Api.post("business_transfer", JSONObject()
                    .put("business_id", businessId).put("direction", dir).put("transfer_type", type)
                    .put("amount", a).put("occurred_at", date).put("other_label", other.trim()))
                onDone()
            } catch (e: Exception) { err = e.message; SoundFx.play("error") }
        }
    }, dismissText = "Cancelar") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionChips(listOf("to_personal" to "Negocio → Personal", "to_business" to "Personal → Negocio"), dir) { dir = it; type = "salary" }
            OptionChips(if (dir == "to_personal") typesToPersonal else typesToBiz, type) { type = it }
            if (type == "other") OutlinedTextField(other, { other = it }, label = { Text("Concepto") }, singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto") }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(date, { date = it.filter(Char::isDigit).take(10) }, label = { Text("Fecha AAAA-MM-DD") }, singleLine = true, colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 12.sp) }
        }
    }
}

// ===================== EQUIVALENCIAS =====================
@Composable
fun EquivalencesScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var showForm by remember { mutableStateOf(false) }
    val refs = overview?.arr("productReferences")?.objs() ?: emptyList()
    val expense = refs.filter { it.optString("kind") == "expense" && it.optDouble("unit_price", 0.0) > 0 }
    val income = refs.filter { it.optString("kind") == "income" && it.optDouble("unit_price", 0.0) > 0 }
    val amt = amount.toDoubleOrNull() ?: 0.0

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Equivalencias", "¿A cuántas cosas equivale tu dinero?")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Ref") }, colors = chipColors())
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Escribe un monto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
        if (amt > 0) {
            Spacer(Modifier.height(12.dp))
            if (expense.isNotEmpty()) {
                SectionCard("Como gasto") {
                    expense.forEach { r ->
                        Text("• ${fmtUnits(amt / r.optDouble("unit_price", 1.0))} × ${r.optString("name")} (${r.optString("unit_label", "unidad")})", color = Brand.Text, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (income.isNotEmpty()) {
                SectionCard("Como ingreso") {
                    income.forEach { r ->
                        Text("• ${fmtUnits(amt / r.optDouble("unit_price", 1.0))} × ${r.optString("name")} (${r.optString("unit_label", "unidad")})", color = Brand.Text, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
            if (expense.isEmpty() && income.isEmpty()) Text("Agrega referencias de productos en el módulo Productos.", color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        } else {
            Text("Usa las referencias de precio que guardaste para ver equivalencias reales.", color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(110.dp))
    }
    if (showForm || editing != null) ProductRefForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh() })
}

private fun fmtUnits(v: Double): String =
    java.text.NumberFormat.getNumberInstance(java.util.Locale("es", "HN")).apply { maximumFractionDigits = 2 }.format(v)
