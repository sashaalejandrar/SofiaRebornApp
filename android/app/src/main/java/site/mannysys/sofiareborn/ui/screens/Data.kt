package site.mannysys.sofiareborn.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.Brand
import site.mannysys.sofiareborn.ui.GradientButton
import site.mannysys.sofiareborn.ui.SoundFx
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// ---------- helpers de datos ----------
fun JSONObject.arr(key: String): JSONArray = optJSONArray(key) ?: JSONArray()
fun JSONArray.objs(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

/** is_active/is_paid/checked vienen como 0/1, true/false o ausente. */
fun JSONObject.truthy(key: String, default: Boolean = false): Boolean = when {
    has(key) -> when (val v = opt(key)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v == "1" || v.equals("true", true)
        else -> default
    }
    else -> default
}

fun JSONArray?.orEmpty(): JSONArray = this ?: JSONArray()

// ---------- fechas ----------
fun todayStr(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
fun nowLocal(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).format(Date())

/** Días enteros desde hoy hasta dateStr (negativo = vencido). */
fun daysUntil(dateStr: String?): Int? {
    if (dateStr.isNullOrBlank()) return null
    return try {
        val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr.take(10)) ?: return null
        val now = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val then = Calendar.getInstance().apply { time = d }
        ((then.timeInMillis - now.timeInMillis) / 86400000L).toInt()
    } catch (e: Exception) { null }
}

fun daysSince(iso: String?): Int? {
    if (iso.isNullOrBlank()) return null
    return try {
        val t = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(iso.replace('T', ' '))
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.take(10)) ?: return null
        ((System.currentTimeMillis() - t.time) / 86400000L).toInt()
    } catch (e: Exception) { null }
}

fun fmtDT(iso: String?): String {
    if (iso.isNullOrBlank()) return "—"
    return try {
        val d = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(iso.replace('T', ' '))
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.take(10))
            ?: return iso.take(16)
        SimpleDateFormat("dd MMM · HH:mm", Locale("es", "HN")).format(d)
    } catch (e: Exception) { iso.take(16) }
}

// ---------- frecuencias ----------
val FREQ_LABELS = mapOf(
    "once" to "Una vez", "daily" to "Diario", "weekly" to "Semanal", "biweekly" to "Quincenal",
    "monthly" to "Mensual", "quarterly" to "Trimestral", "yearly" to "Anual",
)
fun freqLabel(f: String?): String = FREQ_LABELS[f] ?: f ?: "—"

val FREQ_MULT = mapOf(
    "daily" to 30.4, "weekly" to 4.345, "biweekly" to 2.17, "monthly" to 1.0,
    "quarterly" to 0.333, "yearly" to 1.0 / 12, "once" to 0.0,
)
fun monthlyOf(amount: Double, freq: String?): Double = amount * (FREQ_MULT[freq] ?: 0.0)

// ---------- UI compartida ----------
@Composable
fun ScreenHeader(title: String, subtitle: String? = null) {
    Column {
        Text(title, color = Brand.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        subtitle?.let { Text(it, color = Brand.Muted, fontSize = 12.sp) }
    }
}

@Composable
fun KpiRow(vararg cells: Triple<String, String, androidx.compose.ui.graphics.Color>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.forEach { (label, value, color) ->
            Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border), modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(10.dp)) {
                    Text(label, color = Brand.Muted, fontSize = 10.sp, maxLines = 1)
                    Text(value, color = color, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

/** Chip seleccionable genérico (para frecuencia/tipo/etc.) */
@Composable
fun OptionChips(options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options.size) { i ->
            val (key, label) = options[i]
            FilterChip(
                selected = selected == key,
                onClick = { SoundFx.play("click"); onPick(key) },
                label = { Text(label, fontSize = 12.sp) },
                colors = chipColors(),
            )
        }
    }
}

// color string (#rrggbb) -> Color
fun parseColor(s: String?, fallback: Color): Color {
    if (s.isNullOrBlank() || !s.startsWith("#")) return fallback
    return try { Color(android.graphics.Color.parseColor(s)) } catch (e: Exception) { fallback }
}

/** Bottom sheet genérico para registrar un pago/abono. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaySheet(title: String, action: String, id: Int, defaultAmount: Double = 0.0, extra: JSONObject.() -> Unit = {}, onClose: () -> Unit, onDone: () -> Unit) {
    var amt by remember { mutableStateOf(if (defaultAmount > 0) defaultAmount.toString() else "") }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Brand.Surface) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Brand.Text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            OutlinedTextField(amt, { amt = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monto (L)") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors())
            err?.let { Text(it, color = Brand.Red, fontSize = 13.sp) }
            GradientButton("Registrar pago", {
                val a = amt.toDoubleOrNull()
                if (a == null || a <= 0) { err = "Monto válido requerido"; return@GradientButton }
                scope.launch {
                    try {
                        val body = JSONObject().put("id", id).put("amount", a); extra(body)
                        Api.post(action, body); onDone()
                    } catch (e: Exception) { err = e.message; SoundFx.play("error") }
                }
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(30.dp))
        }
    }
}
