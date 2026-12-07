package site.mannysys.sofiareborn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.*

@Composable
fun LoginScreen(onLogged: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Brand.BgDeep, Brand.Bg, Brand.Violet.copy(alpha = 0.25f))))) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(30.dp))
            SofiAvatar("idle", 110)
            Spacer(Modifier.height(14.dp))
            Text("Sofia Reborn", color = Brand.Text, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("Tus finanzas, reinventadas", color = Brand.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(30.dp))

            Card(colors = CardDefaults.cardColors(containerColor = Brand.Surface), shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border)) {
                Column(Modifier.padding(22.dp).fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !register, onClick = { register = false; SoundFx.play("click") }, label = { Text("Entrar") })
                        FilterChip(selected = register, onClick = { register = true; SoundFx.play("click") }, label = { Text("Crear cuenta") })
                    }
                    Spacer(Modifier.height(16.dp))
                    if (register) {
                        OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                            colors = fieldColors())
                        Spacer(Modifier.height(10.dp))
                    }
                    OutlinedTextField(email, { email = it }, label = { Text("Correo") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email), colors = fieldColors())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(pass, { pass = it }, label = { Text("Contraseña") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password), colors = fieldColors())
                    error?.let { Spacer(Modifier.height(10.dp)); Text(it, color = Brand.Red, fontSize = 13.sp) }
                    Spacer(Modifier.height(18.dp))
                    GradientButton(if (register) "Crear mi cuenta" else "Entrar", {
                        if (email.isBlank() || pass.isBlank()) { error = "Completa correo y contraseña"; SoundFx.play("error"); return@GradientButton }
                        busy = true; error = null
                        scope.launch {
                            try {
                                val action = if (register) "mobile_register" else "mobile_login"
                                val body = JSONObject().put("email", email).put("password", pass)
                                if (register && name.isNotBlank()) body.put("name", name)
                                val r = Api.post(action, body)
                                val tok = r.optString("token")
                                if (tok.isEmpty()) { error = r.optString("error", "No se pudo entrar"); SoundFx.play("error") }
                                else {
                                    Api.token = tok
                                    Api.userJson = r.optJSONObject("user")?.toString()
                                    SoundFx.play("success"); onLogged()
                                }
                            } catch (e: Exception) { error = e.message ?: "Sin conexión"; SoundFx.play("error") }
                            busy = false
                        }
                    }, Modifier.fillMaxWidth(), "→")
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("Hecho para Honduras · Lempiras · Sofi IA incluida", color = Brand.Muted.copy(alpha = 0.6f), fontSize = 11.sp)
        }
        LoadingOverlay(busy, if (register) "Creando cuenta…" else "Entrando…")
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Brand.Violet, unfocusedBorderColor = Brand.Border,
    focusedLabelColor = Brand.Cyan, cursorColor = Brand.Cyan,
    focusedTextColor = Brand.Text, unfocusedTextColor = Brand.Text,
)
