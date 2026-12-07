package site.mannysys.sofiareborn.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Purple Nebula × Aurora Cyan — mismos tokens del brandkit.
object Brand {
    val Bg = Color(0xFF090617)
    val BgDeep = Color(0xFF070412)
    val Surface = Color(0xFF100B22)
    val SurfaceHi = Color(0xFF1A1233)
    val Violet = Color(0xFF8B3DFF)
    val VioletSoft = Color(0xFFA855F7)
    val Magenta = Color(0xFFE34BFF)
    val Cyan = Color(0xFF21D7F2)
    val CyanDeep = Color(0xFF0E9FBE)
    val Text = Color(0xFFF7F2FF)
    val Muted = Color(0xFFB8AECF)
    val Gold = Color(0xFFFFC857)
    val Green = Color(0xFF36D6A0)
    val Red = Color(0xFFFF668A)
    val Border = Color(0xFF2A1F4D)
}

private val scheme = darkColorScheme(
    primary = Brand.Violet,
    onPrimary = Brand.Text,
    secondary = Brand.Cyan,
    onSecondary = Brand.BgDeep,
    tertiary = Brand.Magenta,
    background = Brand.Bg,
    onBackground = Brand.Text,
    surface = Brand.Surface,
    onSurface = Brand.Text,
    surfaceVariant = Brand.SurfaceHi,
    onSurfaceVariant = Brand.Muted,
    error = Brand.Red,
    outline = Brand.Border,
)

private val typo = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, color = Brand.Text),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp, color = Brand.Text),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Brand.Text),
    bodyLarge = TextStyle(fontSize = 14.sp, color = Brand.Text),
    bodyMedium = TextStyle(fontSize = 13.sp, color = Brand.Muted),
    labelSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.8.sp, color = Brand.Muted),
)

@Composable
fun SofiaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typo, content = content)
}
