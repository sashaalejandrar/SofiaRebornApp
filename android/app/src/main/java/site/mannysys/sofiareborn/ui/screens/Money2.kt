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
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

private val ACC_TYPES = mapOf(
    "cash" to "Efectivo", "checking" to "Cuenta bancaria", "savings" to "Ahorros",
    "credit" to "Crédito", "paypal" to "PayPal", "crypto" to "Cripto", "other" to "Otra",
)
private val SUB_FREQ = mapOf("weekly" to "Semanal", "biweekly" to "Quincenal", "monthly" to "Mensual", "quarterly" to "Trimestral", "yearly" to "Anual")
private val SUB_PERIOD_DAYS = mapOf("weekly" to 7, "biweekly" to 15, "monthly" to 30, "quarterly" to 91, "yearly" to 365)
private val SUB_YEAR_MULT = mapOf("weekly" to 52.0, "biweekly" to 26.0, "monthly" to 12.0, "quarterly" to 4.0, "yearly" to 1.0)
private val INV_STATUS = mapOf(
    "draft" to ("Borrador" to Brand.Muted), "sent" to ("Enviada" to Brand.Gold),
    "paid" to ("Pagada" to Brand.Green), "cancelled" to ("Cancelada" to Brand.Red),
)
private val INV_NEXT = mapOf("draft" to "sent", "sent" to "paid", "paid" to "cancelled", "cancelled" to "draft")

// ===================== CUENTAS =====================
@Composable
fun AccountsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var showTransfer by remember { mutableStateOf(false) }
    val accounts = overview?.arr("accounts")?.objs() ?: emptyList()
    val total = accounts.sumOf { it.optDouble("balance", 0.0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        ScreenHeader("Cuentas y billeteras", "Efectivo, banco, PayPal, cripto")
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Patrimonio", Api.money(total), Brand.Cyan), Triple("Cuentas", "${accounts.size}", Brand.Text))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(selected = showTransfer, onClick = { showTransfer = !showTransfer; SoundFx.play("click") }, label = { Text("⇄ Transferir") }, colors = chipColors())
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            if (showTransfer) item {
                TransferForm(accounts, onClose = { showTransfer = false }, onDone = { showTransfer = false; SoundFx.play("coin"); onRefresh() })
            }
            items(accounts, key = { it.optInt("id") }) { a ->
                var del by remember { mutableStateOf(false) }
                var edit by remember { mutableStateOf(false) }
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(99.dp)).background(parseColor(a.optString("color"), Brand.Violet)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                            Text(ACC_TYPES[a.optString("type")] ?: a.optString("type", "Otra"), color = Brand.Muted, fontSize = 11.sp)
                        }
                        Text(Api.money(a.opt("balance")), color = Brand.Text, fontWeight = FontWeight.ExtraBold)
                        TextButton(onClick = { edit = true }) { Text("Editar", color = Brand.Cyan, fontSize = 12.sp) }
                        TextButton(onClick = { del = true }) { Text("✕", color = Brand.Red) }
                    }
                }
                if (edit) AccountForm(a, onClose = { edit = false }, onSaved = { edit = false; SoundFx.play("success"); onRefresh() })
                if (del) ConfirmDialog("Eliminar cuenta", "¿Eliminar \"${a.optString("name")}\"?", onConfirm = {
                    kotlinx.coroutines.MainScope().launch {
                        try { Api.post("account_delete", JSONObject().put("id", a.optInt("id"))); onRefresh() } catch (_: Exception) {}
                    }
                }, onDismiss = { del = false })
            }
            if (accounts.isEmpty()) item { EmptyState("🏦", "Sin cuentas — crea la primera") }
        }
    }
    if (showForm) AccountForm(null, onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("success"); onRefresh() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountForm(a: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(a?.optString("name") ?: "") }
    var type by remember { mutableStateOf(a?.optString("type") ?: "checking") }
    var balance by remember { mutableStateOf(a?.optDouble("balance", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (a != null) "Editar cuenta" else "Nueva cuenta", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OptionChips(ACC_TYPES.entries.map { it.key to it.value }, type) { type = it }
            OutlinedTextField(balance, { balance = it.filter { c -> c.isDigit() || c == '.' || c == '-' } }, label = { Text("Saldo actual") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar cuenta", {
                if (name.isBlank()) { err = "Nombre requerido"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("account_save", JSONObject()
                            .put("id", a?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("type", type)
                            .put("balance", balance.toDoubleOrNull() ?: 0.0))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferForm(accounts: List<JSONObject>, onClose: () -> Unit, onDone: () -> Unit) {
    var fromId by remember { mutableStateOf(0) }
    var toId by remember { mutableStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Transferir entre cuentas", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text("De", color = Brand.Muted, fontSize = 12.sp)
            OptionChips(accounts.map { it.optInt("id").toString() to "${it.optString("name")} (${Api.money(it.opt("balance"))})" }, fromId.toString().takeIf { fromId > 0 } ?: "") { fromId = it.toInt() }
            Text("A", color = Brand.Muted, fontSize = 12.sp)
            OptionChips(accounts.map { it.optInt("id").toString() to it.optString("name") }, toId.toString().takeIf { toId > 0 } ?: "") { toId = it.toInt() }
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Transferir", {
                val a = amount.toDoubleOrNull()
                if (fromId <= 0 || toId <= 0 || fromId == toId || a == null || a <= 0) { err = "Completa origen, destino y monto"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("account_transfer", JSONObject().put("from_id", fromId).put("to_id", toId).put("amount", a))
                        onDone()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "⇄")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== TARJETAS =====================
@Composable
fun CreditCardsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var paying by remember { mutableStateOf<JSONObject?>(null) }
    val cards = overview?.arr("creditCards")?.objs() ?: emptyList()
    val active = cards.filter { it.truthy("is_active", true) }
    val used = active.sumOf { it.optDouble("balance", 0.0) }
    val limit = active.sumOf { it.optDouble("limit_amount", 0.0) }
    val todayDay = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
    val nextCut = active.map { (it.optInt("cutoff_day", 1) - todayDay + 31) % 31 }.filter { it >= 0 }.minOrNull()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Tarjetas de crédito", "Cupos, corte y pago")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(
            Triple("Usado", Api.money(used), Brand.Red),
            Triple("Cupo", Api.money(limit), Brand.Text),
            Triple("Utilización", if (limit > 0) "${(used / limit * 100).roundToInt()}%" else "—", if (limit > 0 && used / limit > 0.8) Brand.Red else Brand.Cyan),
            Triple("Corte", nextCut?.let { "En ${it}d" } ?: "—", Brand.Gold),
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(cards, key = { it.optInt("id") }) { c ->
                var del by remember { mutableStateOf(false) }
                var edit by remember { mutableStateOf(false) }
                val bal = c.optDouble("balance", 0.0)
                val lim = c.optDouble("limit_amount", 0.0).coerceAtLeast(0.0)
                val pct = if (lim > 0) (bal / lim * 100).roundToInt().coerceIn(0, 100) else 0
                val color = parseColor(c.optString("color"), Brand.Cyan)
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.5f))) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                                Text(c.optString("bank", "—"), color = Brand.Muted, fontSize = 11.sp)
                            }
                            if (!c.truthy("is_active", true)) Chip("Inactiva", Brand.Muted)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            listOf("Corte" to c.optInt("cutoff_day", 0), "Pago" to c.optInt("payment_day", 0)).forEach { (l, v) ->
                                Column { Text(l, color = Brand.Muted, fontSize = 10.sp); Text(if (v > 0) "$v" else "—", color = Brand.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                            }
                            Column { Text("Saldo", color = Brand.Muted, fontSize = 10.sp); Text(Api.money(bal), color = Brand.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                            Column { Text("Cupo", color = Brand.Muted, fontSize = 10.sp); Text(Api.money(lim), color = Brand.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                        }
                        if (lim > 0) {
                            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(RoundedCornerShape(99.dp)), color = if (pct > 80) Brand.Red else color, trackColor = Brand.Border)
                            Text("$pct% utilizado", color = Brand.Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                            OutlinedButton(onClick = { paying = c }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Pagar", fontSize = 12.sp) }
                            OutlinedButton(onClick = { edit = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Muted)) { Text("Editar", fontSize = 12.sp) }
                            OutlinedButton(onClick = { del = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Red)) { Text("✕", fontSize = 12.sp) }
                        }
                    }
                }
                if (edit) CreditCardForm(c, onClose = { edit = false }, onSaved = { edit = false; SoundFx.play("success"); onRefresh() })
                if (del) ConfirmDialog("Eliminar tarjeta", "¿Eliminar \"${c.optString("name")}\"?", onConfirm = {
                    kotlinx.coroutines.MainScope().launch { try { Api.post("credit_card_delete", JSONObject().put("id", c.optInt("id"))); onRefresh() } catch (_: Exception) {} }
                }, onDismiss = { del = false })
            }
            if (cards.isEmpty()) item { EmptyState("💳", "Sin tarjetas — agrega la primera") }
        }
    }
    if (showForm) CreditCardForm(null, onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("success"); onRefresh() })
    paying?.let { c -> PaySheet("Pago a ${c.optString("name")}", "credit_card_payment", c.optInt("id"), onClose = { paying = null }, onDone = { paying = null; SoundFx.play("coin"); onRefresh() }) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditCardForm(c: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(c?.optString("name") ?: "") }
    var bank by remember { mutableStateOf(c?.optString("bank") ?: "") }
    var cutoff by remember { mutableStateOf(c?.optInt("cutoff_day", 1)?.toString() ?: "1") }
    var payDay by remember { mutableStateOf(c?.optInt("payment_day", 15)?.toString() ?: "15") }
    var limit by remember { mutableStateOf(c?.optDouble("limit_amount", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var balance by remember { mutableStateOf(c?.optDouble("balance", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var active by remember { mutableStateOf(c?.truthy("is_active", true) ?: true) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (c != null) "Editar tarjeta" else "Nueva tarjeta", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre (ej. Visa 1234)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(bank, { bank = it }, label = { Text("Banco") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(cutoff, { cutoff = it.filter(Char::isDigit) }, label = { Text("Día corte") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors())
                OutlinedTextField(payDay, { payDay = it.filter(Char::isDigit) }, label = { Text("Día pago") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors())
            }
            OutlinedTextField(limit, { limit = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Cupo total") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(balance, { balance = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Saldo actual") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Activa", color = Brand.Text)
                Switch(checked = active, onCheckedChange = { active = it }, colors = SwitchDefaults.colors(checkedTrackColor = Brand.Violet))
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar tarjeta", {
                if (name.isBlank()) { err = "Nombre requerido"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("credit_card_save", JSONObject()
                            .put("id", c?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("bank", bank.trim())
                            .put("cutoff_day", cutoff.toIntOrNull() ?: 1).put("payment_day", payDay.toIntOrNull() ?: 15)
                            .put("limit_amount", limit.toDoubleOrNull() ?: 0.0).put("balance", balance.toDoubleOrNull() ?: 0.0)
                            .put("is_active", if (active) 1 else 0))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== DEUDAS =====================
@Composable
fun DebtsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<JSONObject?>(null) }
    val debts = overview?.arr("debts")?.objs() ?: emptyList()
    val total = debts.sumOf { it.optDouble("balance_amount", it.optDouble("initial_amount", 0.0)) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Deudas", "Saldos y abonos")
            FilterChip(selected = showForm, onClick = { showForm = !showForm; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Total debes", Api.money(total), Brand.Red), Triple("Deudas", "${debts.size}", Brand.Text))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(debts, key = { it.optInt("id") }) { d ->
                var del by remember { mutableStateOf(false) }
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.optString("name", "Deuda"), color = Brand.Text, fontWeight = FontWeight.Bold)
                                val rate = d.optDouble("interest_rate", Double.NaN)
                                val due = daysUntil(d.optString("due_date").takeIf { it.isNotBlank() })
                                Text(buildString {
                                    append("Inicial: ${Api.money(d.opt("initial_amount"))}")
                                    if (!rate.isNaN()) append(" · ${rate}%/mes")
                                    if (due != null) append(" · vence ${if (due < 0) "hace ${-due}d" else "en ${due}d"}")
                                }, color = Brand.Muted, fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Api.money(if (d.has("balance_amount")) d.opt("balance_amount") else d.opt("initial_amount")), color = Brand.Red, fontWeight = FontWeight.ExtraBold)
                                Text("saldo", color = Brand.Muted, fontSize = 10.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                            OutlinedButton(onClick = { paying = d }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Abonar", fontSize = 12.sp) }
                            OutlinedButton(onClick = { del = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Red)) { Text("✕", fontSize = 12.sp) }
                        }
                    }
                }
                if (del) ConfirmDialog("Eliminar deuda", "¿Eliminar \"${d.optString("name")}\"?", onConfirm = {
                    kotlinx.coroutines.MainScope().launch { try { Api.post("delete_debt", JSONObject().put("id", d.optInt("id"))); onRefresh() } catch (_: Exception) {} }
                }, onDismiss = { del = false })
            }
            if (debts.isEmpty()) item { EmptyState("📉", "Sin deudas registradas") }
        }
    }
    if (showForm) DebtForm(onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("success"); onRefresh() })
    paying?.let { d -> PaySheet("Abono a ${d.optString("name")}", "debt_payment", d.optInt("id"), defaultAmount = d.optDouble("balance_amount", d.optDouble("initial_amount", 0.0)), onClose = { paying = null }, onDone = { paying = null; SoundFx.play("coin"); onRefresh() }) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtForm(onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Agregar deuda", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre o acreedor") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Saldo inicial") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(due, { due = it }, label = { Text("Próximo pago (AAAA-MM-DD, opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(rate, { rate = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Tasa mensual % (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar deuda", {
                val a = amount.toDoubleOrNull()
                if (name.isBlank() || a == null || a <= 0) { err = "Nombre y monto válidos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("debt", JSONObject()
                            .put("name", name.trim()).put("initial_amount", a)
                            .put("due_date", due.ifBlank { null }.let { if (it == null) JSONObject.NULL else it })
                            .put("interest_rate", rate.toDoubleOrNull() ?: JSONObject.NULL))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== PRÉSTAMOS (quiénes me deben) =====================
@Composable
fun LoansScreen() {
    var showForm by remember { mutableStateOf(false) }
    var loans by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var totals by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var payLoan by remember { mutableStateOf<JSONObject?>(null) }
    var delLoan by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            try {
                val r = Api.get("receivable_loans")
                loans = r.arr("loans").objs()
                totals = r.optJSONObject("totals")
            } catch (e: Exception) { err = e.message }
        }
    }
    LaunchedEffect(Unit) { load() }
    val total = loans.sumOf { it.optDouble("balance_amount", it.optDouble("principal_amount", 0.0)) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Quiénes me deben", "Préstamos que diste")
            FilterChip(selected = showForm, onClick = { showForm = !showForm; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Préstamos", "${loans.size}", Brand.Text), Triple("Por cobrar", Api.money(total), Brand.Green))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(loans, key = { it.optInt("id") }) { l ->
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(l.optString("person_name", l.optString("name", "—")).ifBlank { "—" }, color = Brand.Text, fontWeight = FontWeight.Bold)
                                Text("Prestado: ${Api.money(l.opt("principal_amount"))} · Pagado: ${Api.money(l.opt("paid_amount"))}", color = Brand.Muted, fontSize = 11.sp)
                                l.optString("last_payment_date").takeIf { it.isNotBlank() }?.let {
                                    Text("Último: ${Api.fmtDate(it)} · ${Api.money(l.opt("last_payment_amount"))}", color = Brand.Muted, fontSize = 11.sp)
                                }
                            }
                            Text(Api.money(l.opt("balance_amount")), color = Brand.Green, fontWeight = FontWeight.ExtraBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                            OutlinedButton(onClick = { payLoan = l }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Abono", fontSize = 12.sp) }
                            OutlinedButton(onClick = {
                                scope.launch { try { Api.post("receivable_loan_whatsapp", JSONObject().put("id", l.optInt("id"))); } catch (e: Exception) { err = e.message } }
                            }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Green)) { Text("WA", fontSize = 12.sp) }
                            OutlinedButton(onClick = {
                                scope.launch { try { Api.post("receivable_loan_email", JSONObject().put("id", l.optInt("id")).put("purpose", "reminder")) } catch (e: Exception) { err = e.message } }
                            }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Muted)) { Text("✉", fontSize = 12.sp) }
                            OutlinedButton(onClick = { delLoan = l }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Red)) { Text("✕", fontSize = 12.sp) }
                        }
                    }
                }
            }
            if (loans.isEmpty()) item { EmptyState("🤝", "Sin préstamos registrados") }
        }
    }
    err?.let { SofiaDialog(onDismiss = { err = null }, title = "Aviso") { Text(it, color = Brand.Muted) } }
    if (showForm) LoanForm(onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("success"); load() })
    payLoan?.let { l ->
        PaySheet("Abono — ${l.optString("person_name", "préstamo")}", "receivable_loan_payment", l.optInt("id"), defaultAmount = l.optDouble("balance_amount", 0.0),
            extra = { put("paid_at", todayStr()) },
            onClose = { payLoan = null }, onDone = { payLoan = null; SoundFx.play("coin"); load() })
    }
    delLoan?.let { l ->
        ConfirmDialog("Eliminar préstamo", "¿Eliminar el préstamo de ${l.optString("person_name", "esta persona")}?", onConfirm = {
            scope.launch { try { Api.post("receivable_loan_delete", JSONObject().put("id", l.optInt("id"))); load() } catch (e: Exception) { err = e.message } }
        }, onDismiss = { delLoan = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanForm(onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nuevo préstamo", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre / persona") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto prestado") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(due, { due = it }, label = { Text("Fecha límite (AAAA-MM-DD, opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(phone, { phone = it }, label = { Text("WhatsApp (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Phone), colors = fieldColors())
            OutlinedTextField(email, { email = it }, label = { Text("Correo (para comprobante)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                val a = amount.toDoubleOrNull()
                if (name.isBlank() || a == null || a <= 0) { err = "Nombre y monto válidos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("receivable_loan_create", JSONObject()
                            .put("person_name", name.trim()).put("amount", a)
                            .put("due_date", due).put("phone", phone).put("email", email))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== PAGOS PROGRAMADOS =====================
@Composable
fun ScheduledPaymentsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    val payments = overview?.arr("scheduledPayments")?.objs() ?: emptyList()
    val subs = overview?.arr("subscriptions")?.objs() ?: emptyList()
    val recs = overview?.arr("recurringExpenses")?.objs()?.filter { it.optInt("active", 1) != 0 } ?: emptyList()
    val fixedMonthly = subs.let { overview?.optJSONObject("subscriptionSummary")?.optDouble("monthly_cost") ?: 0.0 } +
        recs.sumOf { monthlyOf(it.optDouble("amount"), it.optString("frequency")) } +
        payments.filter { !it.truthy("is_paid") && it.optString("frequency") != "once" }.sumOf { monthlyOf(it.optDouble("amount"), it.optString("frequency")) }
    val next30 = payments.filter { !it.truthy("is_paid") && (daysUntil(it.optString("due_date")) ?: 999) in 0..30 }.sumOf { it.optDouble("amount", 0.0) } +
        recs.filter { (daysUntil(it.optString("next_date")) ?: 999) in 0..30 }.sumOf { it.optDouble("amount", 0.0) } +
        subs.filter { it.truthy("is_active", true) && (daysUntil(it.optString("next_due_date")) ?: 999) in 0..30 }.sumOf { it.optDouble("amount", 0.0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Pagos programados", "Próximos vencimientos")
            FilterChip(selected = showForm, onClick = { showForm = !showForm; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Fijo mensual", Api.money(fixedMonthly), Brand.Cyan), Triple("Próx. 30d", Api.money(next30), Brand.Red), Triple("Programados", "${payments.size}", Brand.Text))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(payments, key = { it.optInt("id") }) { p ->
                val paid = p.truthy("is_paid")
                val days = daysUntil(p.optString("due_date"))
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                            Text("${Api.fmtDate(p.optString("due_date"))} · ${freqLabel(p.optString("frequency"))}" + (days?.let { " · ${if (it < 0) "venció hace ${-it}d" else "en ${it}d"}" } ?: ""), color = Brand.Muted, fontSize = 11.sp)
                        }
                        Text(Api.money(p.opt("amount")), color = Brand.Text, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(8.dp))
                        if (paid) Chip("Pagado", Brand.Green) else {
                            TextButton(onClick = {
                                kotlinx.coroutines.MainScope().launch {
                                    try { Api.post("mark_scheduled_payment_paid", JSONObject().put("id", p.optInt("id")).put("due_date", p.optString("due_date"))); onRefresh() } catch (_: Exception) {}
                                }
                            }) { Text("Pagar", color = Brand.Cyan, fontSize = 12.sp) }
                            TextButton(onClick = {
                                kotlinx.coroutines.MainScope().launch { try { Api.post("delete_scheduled_payment", JSONObject().put("id", p.optInt("id"))); onRefresh() } catch (_: Exception) {} }
                            }) { Text("✕", color = Brand.Red) }
                        }
                    }
                }
            }
            if (payments.isEmpty()) item { EmptyState("📅", "Sin pagos programados") }
        }
    }
    if (showForm) ScheduledPaymentForm(onClose = { showForm = false }, onSaved = { showForm = false; SoundFx.play("success"); onRefresh() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledPaymentForm(onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var freq by remember { mutableStateOf("monthly") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Programar pago", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Servicio o pago") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(due, { due = it }, label = { Text("Próxima fecha (AAAA-MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OptionChips(listOf("once" to "Una vez", "weekly" to "Semanal", "monthly" to "Mensual", "yearly" to "Anual"), freq) { freq = it }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar pago", {
                val a = amount.toDoubleOrNull()
                if (name.isBlank() || a == null || a <= 0 || due.isBlank()) { err = "Completa nombre, monto y fecha"; return@GradientButton }
                scope.launch {
                    try { Api.post("scheduled_payment", JSONObject().put("name", name.trim()).put("amount", a).put("due_date", due).put("frequency", freq)); onSaved() }
                    catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== SUSCRIPCIONES =====================
@Composable
fun SubscriptionsScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var delSub by remember { mutableStateOf<JSONObject?>(null) }
    val subs = overview?.arr("subscriptions")?.objs() ?: emptyList()
    val summary = overview?.optJSONObject("subscriptionSummary")
    val stale = subs.filter { s ->
        if (!s.truthy("is_active", true)) return@filter false
        val period = SUB_PERIOD_DAYS[s.optString("frequency")] ?: 30
        val limit = (period * 1.6).toLong() * 86400000
        val lastPaid = s.optString("last_paid_at")
        if (lastPaid.isBlank()) {
            val due = s.optString("next_due_date").take(10)
            if (due.isBlank()) return@filter false
            try { System.currentTimeMillis() - SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(due)!!.time > limit } catch (e: Exception) { false }
        } else {
            val last = try { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).parse(lastPaid.replace('T', ' '))?.time ?: 0L } catch (e: Exception) { 0L }
            System.currentTimeMillis() - last > limit
        }
    }
    val staleSavings = stale.sumOf { it.optDouble("amount", 0.0) * (SUB_YEAR_MULT[it.optString("frequency")] ?: 12.0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Suscripciones", "Lo que se renueva solo")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(
            Triple("Activas", "${summary?.optInt("active_count") ?: subs.count { it.truthy("is_active", true) }}", Brand.Text),
            Triple("Costo/mes", Api.money(summary?.opt("monthly_cost") ?: 0), Brand.Cyan),
            Triple("Costo/año", Api.money(summary?.opt("annual_cost") ?: 0), Brand.VioletSoft),
            Triple("Olvidadas?", "${stale.size}", if (stale.isNotEmpty()) Brand.Red else Brand.Green),
        )
        if (stale.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionCard("Posiblemente olvidadas") {
                stale.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.optString("name"), color = Brand.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("${Api.money(s.opt("amount"))} · ${SUB_FREQ[s.optString("frequency")] ?: s.optString("frequency")}", color = Brand.Muted, fontSize = 11.sp)
                        }
                        TextButton(onClick = {
                            kotlinx.coroutines.MainScope().launch { try { Api.post("subscription_toggle", JSONObject().put("id", s.optInt("id")).put("is_active", if (s.truthy("is_active")) 0 else 1)); onRefresh() } catch (_: Exception) {} }
                        }) { Text("Pausar", color = Brand.Gold, fontSize = 12.sp) }
                    }
                }
                Text("Liberarías ~${Api.money(staleSavings)} al año", color = Brand.Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(subs, key = { it.optInt("id") }) { s ->
                val active = s.truthy("is_active", true)
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(s.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                                Text("${Api.fmtDate(s.optString("next_due_date"))} · ${SUB_FREQ[s.optString("frequency")] ?: s.optString("frequency")}", color = Brand.Muted, fontSize = 11.sp)
                            }
                            Text(Api.money(s.opt("amount")), color = if (active) Brand.Text else Brand.Muted, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(6.dp))
                            Chip(if (active) "Activa" else "Pausada", if (active) Brand.Green else Brand.Muted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                            OutlinedButton(onClick = {
                                kotlinx.coroutines.MainScope().launch { try { Api.post("subscription_renew", JSONObject().put("id", s.optInt("id")).put("next_due_date", s.optString("next_due_date").take(10))); onRefresh() } catch (_: Exception) {} }
                            }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Renovar", fontSize = 11.sp) }
                            OutlinedButton(onClick = {
                                kotlinx.coroutines.MainScope().launch { try { Api.post("subscription_toggle", JSONObject().put("id", s.optInt("id")).put("is_active", if (active) 0 else 1)); onRefresh() } catch (_: Exception) {} }
                            }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Muted)) { Text(if (active) "Pausar" else "Activar", fontSize = 11.sp) }
                            OutlinedButton(onClick = { editing = s }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Muted)) { Text("Editar", fontSize = 11.sp) }
                            OutlinedButton(onClick = { delSub = s }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Red)) { Text("✕", fontSize = 11.sp) }
                        }
                    }
                }
            }
            if (subs.isEmpty()) item { EmptyState("🔁", "Sin suscripciones") }
        }
    }
    delSub?.let { s ->
        ConfirmDialog("Eliminar suscripción", "¿Eliminar \"${s.optString("name")}\"?", onConfirm = {
            kotlinx.coroutines.MainScope().launch { try { Api.post("subscription_delete", JSONObject().put("id", s.optInt("id"))); onRefresh() } catch (_: Exception) {} }
        }, onDismiss = { delSub = null })
    }
    if (showForm || editing != null) SubscriptionForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "") }
    var amount by remember { mutableStateOf(edit?.optDouble("amount", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var freq by remember { mutableStateOf(edit?.optString("frequency")?.ifBlank { "monthly" } ?: "monthly") }
    var due by remember { mutableStateOf(edit?.optString("next_due_date")?.take(10) ?: "") }
    var cancelUrl by remember { mutableStateOf(edit?.optString("cancel_url") ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar suscripción" else "Nueva suscripción", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Costo") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OptionChips(SUB_FREQ.entries.map { it.key to it.value }, freq) { freq = it }
            OutlinedTextField(due, { due = it }, label = { Text("Próxima fecha") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(cancelUrl, { cancelUrl = it }, label = { Text("Enlace para cancelar (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                val a = amount.toDoubleOrNull()
                if (name.isBlank() || a == null || a <= 0 || due.isBlank()) { err = "Nombre, costo y fecha requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("subscription_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("amount", a).put("frequency", freq)
                            .put("next_due_date", due).put("cancel_url", cancelUrl.ifBlank { null } ?: JSONObject.NULL))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== GASTOS RECURRENTES =====================
@Composable
fun RecurringExpensesScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var delRec by remember { mutableStateOf<JSONObject?>(null) }
    val items = overview?.arr("recurringExpenses")?.objs() ?: emptyList()
    val monthly = items.filter { it.optInt("active", 1) != 0 }.sumOf { monthlyOf(it.optDouble("amount"), it.optString("frequency")) }
    val cats = overview?.arr("categories")?.objs()?.filter { it.optString("kind") == "expense" } ?: emptyList()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Gastos recurrentes", "Pagos fijos que se repiten")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nuevo") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Registrados", "${items.size}", Brand.Text), Triple("Costo mensual", Api.money(monthly), Brand.Red))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(items, key = { it.optInt("id") }) { r ->
                val active = r.optInt("active", 1) != 0
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.optString("name"), color = Brand.Text, fontWeight = FontWeight.Bold)
                            Text("${r.optString("category_name", "—")} · ${Api.fmtDate(r.optString("next_date"))} · ${freqLabel(r.optString("frequency"))}", color = Brand.Muted, fontSize = 11.sp)
                        }
                        Text(Api.money(r.opt("amount")), color = if (active) Brand.Text else Brand.Muted, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(6.dp))
                        Chip(if (active) "Activo" else "Pausado", if (active) Brand.Green else Brand.Muted)
                        TextButton(onClick = {
                            kotlinx.coroutines.MainScope().launch {
                                try { Api.post("recurring_expense_save", JSONObject()
                                    .put("id", r.optInt("id")).put("name", r.optString("name")).put("amount", r.optDouble("amount"))
                                    .put("category_id", r.optInt("category_id", 0).let { if (it > 0) it else JSONObject.NULL })
                                    .put("frequency", r.optString("frequency")).put("next_date", r.optString("next_date"))
                                    .put("active", if (active) 0 else 1)); onRefresh() } catch (_: Exception) {}
                            }
                        }) { Text(if (active) "Pausar" else "Activar", color = Brand.Gold, fontSize = 11.sp) }
                        TextButton(onClick = { editing = r }) { Text("✎", color = Brand.Cyan, fontSize = 14.sp) }
                        TextButton(onClick = { delRec = r }) { Text("✕", color = Brand.Red) }
                    }
                }
            }
            if (items.isEmpty()) item { EmptyState("♻️", "Sin gastos recurrentes") }
        }
    }
    delRec?.let { r ->
        ConfirmDialog("Eliminar", "¿Eliminar \"${r.optString("name")}\"?", onConfirm = {
            kotlinx.coroutines.MainScope().launch { try { Api.post("recurring_expense_delete", JSONObject().put("id", r.optInt("id"))); onRefresh() } catch (_: Exception) {} }
        }, onDismiss = { delRec = null })
    }
    if (showForm || editing != null) RecurringExpenseForm(editing, cats, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringExpenseForm(edit: JSONObject?, cats: List<JSONObject>, onClose: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(edit?.optString("name") ?: "") }
    var amount by remember { mutableStateOf(edit?.optDouble("amount", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var catId by remember { mutableStateOf(edit?.optInt("category_id", 0) ?: 0) }
    var freq by remember { mutableStateOf(edit?.optString("frequency") ?: "monthly") }
    var next by remember { mutableStateOf(edit?.optString("next_date")?.take(10) ?: todayStr()) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar recurrente" else "Nuevo gasto recurrente", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            if (cats.isNotEmpty()) {
                var expanded by remember { mutableStateOf(false) }
                val catName = cats.firstOrNull { it.optInt("id") == catId }?.optString("name") ?: "Sin categoría"
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(catName, {}, readOnly = true, label = { Text("Categoría") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.fillMaxWidth().menuAnchor(), colors = fieldColors())
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text("Sin categoría") }, onClick = { catId = 0; expanded = false })
                        cats.forEach { c -> DropdownMenuItem(text = { Text(c.optString("name")) }, onClick = { catId = c.optInt("id"); expanded = false }) }
                    }
                }
            }
            OptionChips(FREQ_LABELS.entries.map { it.key to it.value }.filter { it.first != "once" }, freq) { freq = it }
            OutlinedTextField(next, { next = it }, label = { Text("Próxima fecha") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar", {
                val a = amount.toDoubleOrNull()
                if (name.isBlank() || a == null || a <= 0 || next.isBlank()) { err = "Nombre, monto y fecha requeridos"; return@GradientButton }
                scope.launch {
                    try {
                        Api.post("recurring_expense_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("name", name.trim()).put("amount", a).put("frequency", freq).put("next_date", next)
                            .put("category_id", catId.takeIf { it > 0 } ?: JSONObject.NULL)
                            .put("active", edit?.optInt("active", 1) ?: 1))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ===================== COMPRAS FRECUENTES =====================
@Composable
fun FrequentScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    val recurring = overview?.optJSONArray("recurring")?.objs() ?: emptyList()
    var converting by remember { mutableStateOf<JSONObject?>(null) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        ScreenHeader("Compras frecuentes", "Patrones detectados en tus movimientos")
        Spacer(Modifier.height(10.dp))
        SectionCard("Cómo funciona") {
            Text("Sofi detecta nombres que se repiten en tus gastos. Convierte los que sean fijos en gastos recurrentes para verlos en tus proyecciones.", color = Brand.Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(recurring, key = { it.optInt("description", 0).toString() + it.optInt("count", 0) }) { r ->
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.optString("description", r.optString("name", "—")), color = Brand.Text, fontWeight = FontWeight.SemiBold)
                            Text("Visto ${r.optInt("count", r.optInt("times", 0))} veces", color = Brand.Muted, fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { converting = r }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("Hacer recurrente", fontSize = 11.sp) }
                    }
                }
            }
            if (recurring.isEmpty()) item { EmptyState("🔁", "Sin patrones — registra movimientos con nombres repetidos") }
        }
    }
    converting?.let { r ->
        var amount by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        SofiaDialog(onDismiss = { converting = null }, title = "Convertir en recurrente", confirmText = "Guardar", onConfirm = {
            val a = amount.toDoubleOrNull()
            if (a == null || a <= 0) { err = "Monto mensual requerido"; return@SofiaDialog }
            scope.launch {
                try {
                    Api.post("recurring_expense_save", JSONObject()
                        .put("name", r.optString("description", r.optString("name"))).put("amount", a)
                        .put("frequency", "monthly").put("next_date", todayStr()).put("active", 1))
                    SoundFx.play("success"); converting = null; onRefresh()
                } catch (e: Exception) { err = e.message }
            }
        }, dismissText = "Cancelar") {
            Text("${r.optString("description", r.optString("name"))}", color = Brand.Text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto mensual estimado") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors(), modifier = Modifier.fillMaxWidth())
            err?.let { Text(it, color = Brand.Red, fontSize = 12.sp) }
        }
    }
}

// ===================== FACTURAS =====================
@Composable
fun InvoicesScreen(overview: JSONObject?, onRefresh: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var delInv by remember { mutableStateOf<JSONObject?>(null) }
    val invoices = overview?.arr("invoices")?.objs() ?: emptyList()
    val toCollect = invoices.filter { it.optString("status") == "sent" }.sumOf { it.optDouble("total", 0.0) }
    val collected = invoices.filter { it.optString("status") == "paid" }.sumOf { it.optDouble("total", 0.0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Facturas", "Emite y controla cobros")
            FilterChip(selected = showForm, onClick = { showForm = true; editing = null; SoundFx.play("click") }, label = { Text("＋ Nueva") }, colors = chipColors())
        }
        Spacer(Modifier.height(10.dp))
        KpiRow(Triple("Facturas", "${invoices.size}", Brand.Text), Triple("Por cobrar", Api.money(toCollect), Brand.Gold), Triple("Cobradas", Api.money(collected), Brand.Green))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
            items(invoices, key = { it.optInt("id") }) { inv ->
                val st = inv.optString("status")
                val (label, color) = INV_STATUS[st] ?: (st to Brand.Muted)
                Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(inv.optString("number", "—").ifBlank { "Sin número" }, color = Brand.Text, fontWeight = FontWeight.Bold)
                                Text("${inv.optString("client_name", "—")} · vence ${Api.fmtDate(inv.optString("due_date"))}", color = Brand.Muted, fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Api.money(inv.opt("total")) + " " + inv.optString("currency", "HNL"), color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                Chip(label, color)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            OutlinedButton(onClick = {
                                val t = Api.token ?: return@OutlinedButton
                                val url = Api.BASE.replace("api.php", "invoice_pdf") + "?id=${inv.optInt("id")}&token=$t"
                                try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } catch (_: Exception) {}
                            }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Muted)) { Text("PDF", fontSize = 11.sp) }
                            OutlinedButton(onClick = {
                                val next = INV_NEXT[st] ?: "draft"
                                kotlinx.coroutines.MainScope().launch { try { Api.post("invoice_status", JSONObject().put("id", inv.optInt("id")).put("status", next)); onRefresh() } catch (_: Exception) {} }
                            }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Cyan)) { Text("⇄ ${INV_STATUS[INV_NEXT[st] ?: "draft"]?.first ?: (INV_NEXT[st] ?: "draft")}", fontSize = 11.sp) }
                            OutlinedButton(onClick = { editing = inv }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Muted)) { Text("Editar", fontSize = 11.sp) }
                            OutlinedButton(onClick = { delInv = inv }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Red)) { Text("✕", fontSize = 11.sp) }
                        }
                    }
                }
            }
            if (invoices.isEmpty()) item { EmptyState("🧾", "Sin facturas") }
        }
    }
    delInv?.let { inv ->
        ConfirmDialog("Eliminar factura", "¿Eliminar esta factura?", onConfirm = {
            kotlinx.coroutines.MainScope().launch { try { Api.post("invoice_delete", JSONObject().put("id", inv.optInt("id"))); onRefresh() } catch (_: Exception) {} }
        }, onDismiss = { delInv = null })
    }
    if (showForm || editing != null) InvoiceForm(editing, onClose = { showForm = false; editing = null }, onSaved = { showForm = false; editing = null; SoundFx.play("success"); onRefresh() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceForm(edit: JSONObject?, onClose: () -> Unit, onSaved: () -> Unit) {
    var number by remember { mutableStateOf(edit?.optString("number") ?: "") }
    var client by remember { mutableStateOf(edit?.optString("client_name") ?: "") }
    var issue by remember { mutableStateOf(edit?.optString("issue_date")?.take(10) ?: todayStr()) }
    var due by remember { mutableStateOf(edit?.optString("due_date")?.take(10) ?: "") }
    var currency by remember { mutableStateOf((edit?.optString("currency") ?: "HNL").ifBlank { "HNL" }) }
    var status by remember { mutableStateOf(edit?.optString("status") ?: "draft") }
    var tax by remember { mutableStateOf(edit?.optDouble("tax", 0.0)?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "0") }
    var notes by remember { mutableStateOf(edit?.optString("notes") ?: "") }
    var items by remember { mutableStateOf(mutableListOf<InvoiceItemRow>()) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (items.isEmpty()) {
            val arr = edit?.arr("items")?.objs() ?: emptyList()
            if (arr.isEmpty()) items.add(InvoiceItemRow())
            else arr.forEach { items.add(InvoiceItemRow(it.optString("description"), it.opt("qty")?.toString() ?: "1", it.opt("unit_price")?.toString() ?: "0")) }
        }
    }

    val subtotal = items.sumOf { it.qty.toDoubleOrNull()?.times(it.price.toDoubleOrNull() ?: 0.0) ?: 0.0 }
    val total = subtotal + (tax.toDoubleOrNull() ?: 0.0)

    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (edit != null) "Editar factura" else "Nueva factura", color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(number, { number = it }, label = { Text("Número") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
                OutlinedTextField(client, { client = it }, label = { Text("Cliente") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(issue, { issue = it }, label = { Text("Emisión") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
                OutlinedTextField(due, { due = it }, label = { Text("Vencimiento") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OptionChips(listOf("HNL" to "HNL", "USD" to "USD"), currency) { currency = it }
                OptionChips(listOf("draft" to "Borrador", "sent" to "Enviada", "paid" to "Pagada", "cancelled" to "Cancelada"), status) { status = it }
            }
            OutlinedTextField(tax, { tax = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Impuesto") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            OutlinedTextField(notes, { notes = it }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth(), colors = fieldColors())

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Ítems", color = Brand.Text, fontWeight = FontWeight.Bold)
                TextButton(onClick = { items.add(InvoiceItemRow()); SoundFx.play("click") }) { Text("＋ Ítem", color = Brand.Cyan) }
            }
            items.forEachIndexed { idx, it ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(it.desc, { v -> items[idx] = it.copy(desc = v) }, placeholder = { Text("Descripción") }, modifier = Modifier.weight(2f), singleLine = true, colors = fieldColors())
                    OutlinedTextField(it.qty, { v -> items[idx] = it.copy(qty = v) }, placeholder = { Text("Cant.") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
                    OutlinedTextField(it.price, { v -> items[idx] = it.copy(price = v.filter { c -> c.isDigit() || c == '.' }) }, placeholder = { Text("Precio") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
                    TextButton(onClick = { items.removeAt(idx); if (items.isEmpty()) items.add(InvoiceItemRow()) }) { Text("×", color = Brand.Red) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("Total: ${Api.money(total)}", color = Brand.Cyan, fontWeight = FontWeight.ExtraBold)
            }
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Guardar factura", {
                val clean = items.mapNotNull { row ->
                    val q = row.qty.toDoubleOrNull() ?: return@mapNotNull null
                    val p = row.price.toDoubleOrNull() ?: return@mapNotNull null
                    if (row.desc.isBlank() || q <= 0 || p <= 0) null else JSONObject().put("description", row.desc.trim()).put("qty", q).put("unit_price", p)
                }
                if (client.isBlank() || clean.isEmpty()) { err = "Cliente y al menos un ítem válido"; return@GradientButton }
                scope.launch {
                    try {
                        val arr = org.json.JSONArray(); clean.forEach { arr.put(it) }
                        Api.post("invoice_save", JSONObject()
                            .put("id", edit?.optInt("id") ?: JSONObject.NULL)
                            .put("number", number.trim()).put("client_name", client.trim())
                            .put("issue_date", issue).put("due_date", due.ifBlank { null } ?: JSONObject.NULL)
                            .put("currency", currency).put("status", status).put("notes", notes)
                            .put("tax", tax.toDoubleOrNull() ?: 0.0).put("items", arr))
                        onSaved()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth(), "✓")
            Spacer(Modifier.height(30.dp))
        }
    }
}

data class InvoiceItemRow(val desc: String = "", val qty: String = "1", val price: String = "")
