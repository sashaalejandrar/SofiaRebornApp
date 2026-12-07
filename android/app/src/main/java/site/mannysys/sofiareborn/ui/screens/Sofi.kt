package site.mannysys.sofiareborn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

data class ChatMsg(val role: String, val text: String)

@Composable
fun SofiScreen() {
    var msgs by remember { mutableStateOf(listOf<ChatMsg>()) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf("idle") }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1) }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        // header
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SofiAvatar(state, 54)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Sofi", color = Brand.Text, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(when (state) {
                    "thinking" -> "pensando…"; "speaking" -> "hablando…"; "celebrate" -> "¡celebrando!"; "error" -> "con un problema"; else -> "IA local · en línea"
                }, color = Brand.Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("✨ IA", color = Brand.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        Card(colors = CardDefaults.cardColors(containerColor = Brand.Violet.copy(alpha = 0.1f)), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Violet.copy(alpha = 0.3f))) {
            Column(Modifier.padding(14.dp)) {
                Text("Pregúntame sobre tus finanzas: presupuestos, deudas, ahorro, consejos. Respondo en español con tus datos reales.", color = Brand.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("¿Cómo voy este mes?", "¿En qué gasto más?", "Consejo de ahorro").forEach { s ->
                        SuggestionChip(s) { input = s; SoundFx.play("click") }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(state = listState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
            items(msgs) { m -> ChatBubble(m) }
            if (busy) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    Surface(color = Brand.Surface, shape = RoundedCornerShape(16.dp)) {
                        Text("Sofi está pensando…", color = Brand.Muted, modifier = Modifier.padding(12.dp), fontSize = 13.sp)
                    }
                }
            }
        }

        // input
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(input, { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("Escribe a Sofi…") }, singleLine = true, colors = fieldColors())
            FilledIconButton(onClick = {
                val text = input.trim(); if (text.isEmpty() || busy) return@FilledIconButton
                msgs = msgs + ChatMsg("user", text); input = ""; busy = true; state = "thinking"
                scope.launch {
                    try {
                        val r = Api.post("sofi_chat", JSONObject().put("message", text).put("use_financial_data", "1"))
                        msgs = msgs + ChatMsg("sofi", r.optString("reply", "…"))
                        state = "speaking"; SoundFx.play("success")
                    } catch (e: Exception) {
                        msgs = msgs + ChatMsg("sofi", "⚠️ Sofi no está disponible ahora: ${e.message}")
                        state = "error"; SoundFx.play("error")
                    }
                    busy = false
                    kotlinx.coroutines.delay(2500)
                    if (state == "speaking" || state == "error") state = "idle"
                }
            }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Brand.Violet)) { Text("➤", color = Brand.Text) }
        }
    }
}

@Composable
fun ChatBubble(m: ChatMsg) {
    val mine = m.role == "user"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (mine) Brand.Violet.copy(alpha = 0.8f) else Brand.Surface,
            shape = if (mine) RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp) else RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
        ) {
            Text(m.text, color = Brand.Text, modifier = Modifier.padding(12.dp).widthIn(max = 300.dp), fontSize = 14.sp)
        }
    }
}

@Composable
fun SuggestionChip(text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(999.dp), color = Brand.Cyan.copy(alpha = 0.12f), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Cyan.copy(alpha = 0.35f))) {
        Text(text, color = Brand.Cyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
    }
}
