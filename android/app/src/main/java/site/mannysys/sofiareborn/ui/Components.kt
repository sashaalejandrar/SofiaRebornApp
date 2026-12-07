package site.mannysys.sofiareborn.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

// ---------- Dialogs modales ----------
@Composable
fun SofiaDialog(
    onDismiss: () -> Unit,
    title: String,
    confirmText: String = "Aceptar",
    onConfirm: (() -> Unit)? = null,
    dismissText: String? = "Cancelar",
    content: @Composable ColumnScope.() -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Brand.Surface,
        title = { Text(title, color = Brand.Text, fontWeight = FontWeight.Bold) },
        text = { Column(content = content) },
        confirmButton = {
            TextButton(onClick = { SoundFx.play("click"); onConfirm?.invoke(); onDismiss() }) {
                Text(confirmText, color = Brand.Cyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = dismissText?.let {
            { TextButton(onClick = { SoundFx.play("click"); onDismiss() }) { Text(it, color = Brand.Muted) } }
        },
    )
}

@Composable
fun ConfirmDialog(title: String, msg: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    SofiaDialog(onDismiss = onDismiss, title = title, confirmText = "Confirmar", onConfirm = onConfirm) {
        Text(msg, color = Brand.Muted, fontSize = 14.sp)
    }
}

@Composable
fun LoadingOverlay(show: Boolean, text: String = "Cargando…") {
    AnimatedVisibility(visible = show, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().background(Brand.Bg.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CircularProgressIndicator(color = Brand.Violet, modifier = Modifier.size(42.dp), strokeWidth = 4.dp)
                Text(text, color = Brand.Muted)
            }
        }
    }
}

@Composable
fun EmptyState(icon: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(icon, fontSize = 44.sp)
        Text(text, color = Brand.Muted, fontSize = 14.sp)
    }
}

@Composable
fun SectionCard(title: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Brand.Surface),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Border),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title.uppercase(), color = Brand.VioletSoft, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                trailing?.invoke()
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: String? = null) {
    Button(
        onClick = { SoundFx.play("click"); onClick() },
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Brand.Violet),
    ) {
        if (icon != null) { Text(icon, fontSize = 16.sp); Spacer(Modifier.width(8.dp)) }
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Chip(text: String, color: Color = Brand.Cyan, filled: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (filled) color.copy(alpha = 0.18f) else Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.5f)),
    ) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

// ---------- Confetti (efectos) ----------
@Composable
fun Confetti(trigger: Int, modifier: Modifier = Modifier) {
    val parts = remember { mutableStateListOf<ConfettiPiece>() }
    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        SoundFx.play("levelup")
        repeat(70) {
            parts.add(ConfettiPiece(
                x = 0.5f + (Random.nextFloat() - 0.5f) * 0.6f,
                y = 0.3f,
                vx = (Random.nextFloat() - 0.5f) * 0.02f,
                vy = -(0.01f + Random.nextFloat() * 0.02f),
                rot = Random.nextFloat() * 360f,
                vr = (Random.nextFloat() - 0.5f) * 20f,
                color = listOf(Brand.Violet, Brand.Cyan, Brand.Magenta, Brand.Gold, Brand.Green).random(),
                size = 6f + Random.nextFloat() * 8f,
            ))
        }
    }
    Canvas(modifier) {
        val dt = 1f
        parts.forEach { p ->
            p.vy += 0.0006f * dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.rot += p.vr * dt
            p.alpha -= 0.006f
        }
        parts.removeAll { it.alpha <= 0 || it.y > 1.2f }
        parts.forEach { p ->
            val c = p.color.copy(alpha = p.alpha.coerceIn(0f, 1f))
            drawContext.canvas.save()
            drawContext.canvas.translate(p.x * size.width, p.y * size.height)
            drawContext.canvas.rotate(p.rot)
            drawRect(c, androidx.compose.ui.geometry.Offset(-p.size / 2, -p.size / 4), androidx.compose.ui.geometry.Size(p.size, p.size / 2))
            drawContext.canvas.restore()
        }
    }
}

private data class ConfettiPiece(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    var rot: Float, var vr: Float, var alpha: Float = 1f,
    val color: Color, val size: Float,
)

// ---------- Mascota animada (equivalente Compose del Sofi 3D) ----------
@Composable
fun SofiAvatar(state: String = "idle", size: Int = 56) {
    val infinite = rememberInfiniteTransition(label = "sofi")
    val breathe by infinite.animateFloat(1f, 1.04f, infiniteRepeatable(tween(1700, easing = EaseInOutSine), RepeatMode.Reverse), label = "b")
    val blink by infinite.animateFloat(1f, if (state == "rest" || state == "success" || state == "celebrate") 0.15f else 1f,
        infiniteRepeatable(keyframes { durationMillis = 4200; 0f at 0; 0f at 4000; 1f at 4160; 1f at 4200 }), label = "blink")
    val bounce by if (state == "celebrate") infinite.animateFloat(0f, -14f, infiniteRepeatable(tween(700, easing = EaseOutCubic), RepeatMode.Reverse), label = "j") else animateFloatAsState(0f, label = "j")
    val glow = when (state) {
        "speaking" -> Brand.Cyan; "thinking" -> Brand.Gold; "celebrate", "success" -> Brand.Green; "alert", "error" -> Brand.Red; else -> Brand.Violet
    }
    Box(Modifier.size(size.dp).offset(y = bounce.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size((size * 0.92).dp).clip(CircleShape).background(BrushGlow(glow)).padding(3.dp)) {
            // zorrila estilizada con gradiente
            Canvas(Modifier.fillMaxSize()) {
                val s = this.size.width / 100f
                // orejas
                drawPath(androidx.compose.ui.graphics.Path().apply {
                    moveTo(30*s,55*s); lineTo(22*s,10*s); lineTo(58*s,38*s); close()
                    moveTo(70*s,55*s); lineTo(78*s,10*s); lineTo(42*s,38*s); close()
                }, Brand.Magenta.copy(alpha = 0.9f))
                // cabeza
                drawOval(Brand.Violet, androidx.compose.ui.geometry.Offset(25*s, 42*s), androidx.compose.ui.geometry.Size(50*s, 52*s))
                // hocico
                drawOval(Color(0xFFF7F2FF).copy(alpha = 0.92f), androidx.compose.ui.geometry.Offset(38*s, 66*s), androidx.compose.ui.geometry.Size(24*s, 14*s))
                // ojos
                val eyeH = 9.5f * s * breathe * blink
                drawOval(Color(0xFF22133F), androidx.compose.ui.geometry.Offset(36*s, 56*s), androidx.compose.ui.geometry.Size(8*s, eyeH.coerceAtLeast(1f)))
                drawOval(Color(0xFF22133F), androidx.compose.ui.geometry.Offset(56*s, 56*s), androidx.compose.ui.geometry.Size(8*s, eyeH.coerceAtLeast(1f)))
                // nariz
                drawCircle(Color(0xFF22133F), 3.4f*s, androidx.compose.ui.geometry.Offset(50*s, 68*s))
                // mejillas
                drawCircle(Color(0xFFFF668A).copy(alpha = 0.4f), 5*s, androidx.compose.ui.geometry.Offset(28*s, 72*s))
                drawCircle(Color(0xFFFF668A).copy(alpha = 0.4f), 5*s, androidx.compose.ui.geometry.Offset(72*s, 72*s))
            }
        }
    }
}

@Composable
private fun BrushGlow(color: Color) = androidx.compose.ui.graphics.Brush.radialGradient(
    listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.12f), Color.Transparent),
)
