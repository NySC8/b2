@file:OptIn(ExperimentalMaterial3Api::class)

package ir.baran.redesign

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ───────── Themes + font ─────────
class Pal(val id: String, val name: String, val dark: Boolean, val p: Color, val on: Color, val acc: Color, val bg: Color, val sf: Color, val tx: Color, val sub: Color)

val Pals = listOf(
    Pal("green", "سبز باران", false, Color(0xFF057A66), Color.White, Color(0xFFE0A526), Color(0xFFF3F8F6), Color.White, Color(0xFF13211D), Color(0xFF4A5B55)),
    Pal("navy", "آبی سازمانی", false, Color(0xFF1F3A5F), Color.White, Color(0xFF2E8B8B), Color(0xFFF3F5F9), Color.White, Color(0xFF111827), Color(0xFF4B5563)),
    Pal("sand", "خاکی گرم", false, Color(0xFF7A4B1E), Color.White, Color(0xFF2F7D5B), Color(0xFFFAF6EF), Color.White, Color(0xFF2A2018), Color(0xFF5C4D40)),
    Pal("night", "شب", true, Color(0xFF4FC3A1), Color(0xFF06241B), Color(0xFFFFC857), Color(0xFF121A17), Color(0xFF1B2622), Color(0xFFF1F5F3), Color(0xFFB5C4BD)),
)

val Vazir = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private fun ts(w: FontWeight, s: Int, l: Int) = TextStyle(fontFamily = Vazir, fontWeight = w, fontSize = s.sp, lineHeight = l.sp)

private val Type = Typography(
    headlineMedium = ts(FontWeight.Bold, 28, 40), titleLarge = ts(FontWeight.Bold, 22, 32),
    titleMedium = ts(FontWeight.Medium, 18, 28), titleSmall = ts(FontWeight.Medium, 16, 24),
    bodyLarge = ts(FontWeight.Normal, 17, 28), bodyMedium = ts(FontWeight.Normal, 16, 26),
    bodySmall = ts(FontWeight.Normal, 14, 22), labelLarge = ts(FontWeight.Medium, 16, 24),
    labelMedium = ts(FontWeight.Medium, 14, 20), labelSmall = ts(FontWeight.Medium, 13, 18),
)

@Composable
fun BaranTheme(p: Pal, content: @Composable () -> Unit) {
    val base = if (p.dark) darkColorScheme() else lightColorScheme()
    val cs = base.copy(
        primary = p.p, onPrimary = p.on, secondary = p.acc, background = p.bg, onBackground = p.tx,
        surface = p.sf, onSurface = p.tx, onSurfaceVariant = p.sub, outline = p.sub,
        outlineVariant = p.sub.copy(alpha = 0.25f), secondaryContainer = p.p.copy(alpha = 0.18f), onSecondaryContainer = p.tx,
    )
    MaterialTheme(colorScheme = cs, typography = Type, content = content)
}

// ───────── Custom line-icon set (24×24, round strokes) ─────────
private val Paths = mapOf(
    "home" to "M4 11 L12 4 L20 11 M6 10 V20 H18 V10 M10 20 V14 H14 V20",
    "transfer" to "M4 8 H19 M15 4 L19 8 L15 12 M20 16 H5 M9 12 L5 16 L9 20",
    "bill" to "M6 3 H18 V21 L15 19 L12 21 L9 19 L6 21 Z M9 8 H15 M9 12 H15",
    "net" to "M12 3 A9 9 0 1 1 12 21 A9 9 0 1 1 12 3 Z M3 12 H21 M12 3 C8 8 8 16 12 21 M12 3 C16 8 16 16 12 21",
    "charge" to "M8 2 H16 A2 2 0 0 1 18 4 V20 A2 2 0 0 1 16 22 H8 A2 2 0 0 1 6 20 V4 A2 2 0 0 1 8 2 Z M13 8 L10 13 H14 L11 18",
    "stmt" to "M5 20 V11 M12 20 V5 M19 20 V14 M3 20 H21",
    "cheque" to "M3 6 H21 V18 H3 Z M6 10 H12 M6 14 H10 M15 15 L18 12",
    "card" to "M3 6 H21 V18 H3 Z M3 10 H21 M6 15 H10",
    "wallet" to "M3 7 H18 V10 M3 7 V19 H21 V10 H3 M16 14.5 H17",
    "loan" to "M12 4 C16 4 19 5 19 7 C19 9 16 10 12 10 C8 10 5 9 5 7 C5 5 8 4 12 4 Z M5 7 V17 C5 19 8 20 12 20 C16 20 19 19 19 17 V7 M5 12 C5 14 8 15 12 15 C16 15 19 14 19 12",
    "settings" to "M4 7 H20 M4 17 H20 M9 4 V10 M15 14 V20",
    "bell" to "M6 17 V11 A6 6 0 0 1 18 11 V17 L20 19 H4 Z M10 21 H14",
    "lock" to "M6 11 H18 V20 H6 Z M8 11 V8 A4 4 0 0 1 16 8 V11 M12 15 V17",
    "user" to "M12 4 A4 4 0 1 1 12 12 A4 4 0 1 1 12 4 Z M4 21 C4 16 8 14 12 14 C16 14 20 16 20 21",
    "fingerprint" to "M12 4 C7 4 5 8 5 11 M12 4 C17 4 19 8 19 11 C19 15 18 18 17 20 M8 20 C9 17 9 14 9 11 A3 3 0 0 1 15 11 C15 14 14 17 13 20 M12 11 C12 14 12 17 11 21",
    "shield" to "M12 3 L19 6 V12 C19 16 16 19 12 21 C8 19 5 16 5 12 V6 Z M9 12 L11 14 L15 10",
    "eye" to "M2 12 C5 6 9 5 12 5 C15 5 19 6 22 12 C19 18 15 19 12 19 C9 19 5 18 2 12 Z M12 9 A3 3 0 1 1 12 15 A3 3 0 1 1 12 9 Z",
    "eyeoff" to "M2 12 C5 6 9 5 12 5 C15 5 19 6 22 12 C19 18 15 19 12 19 C9 19 5 18 2 12 Z M12 9 A3 3 0 1 1 12 15 A3 3 0 1 1 12 9 Z M4 4 L20 20",
    "del" to "M21 5 H9 L3 12 L9 19 H21 Z M12 9 L18 15 M18 9 L12 15",
    "back" to "M4 12 H20 M14 6 L20 12 L14 18",
    "logout" to "M10 4 H5 V20 H10 M15 8 L19 12 L15 16 M19 12 H9",
    "megaphone" to "M4 10 V14 H8 L15 18 V6 L8 10 Z M18 9 C19.5 10.5 19.5 13.5 18 15",
)

private val cache = HashMap<String, ImageVector>()

fun vec(n: String): ImageVector = cache.getOrPut(n) {
    ImageVector.Builder(n, 24.dp, 24.dp, 24f, 24f).addPath(
        PathParser().parsePathString(Paths.getValue(n)).toNodes(),
        stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    ).build()
}

@Composable
fun I(n: String, m: Modifier = Modifier, tint: Color = LocalContentColor.current) = Icon(vec(n), null, m, tint)

// ───────── Building blocks ─────────
@Composable
fun toaster(): (String) -> Unit {
    val c = LocalContext.current
    return { Toast.makeText(c, it, Toast.LENGTH_SHORT).show() }
}

@Composable
fun edge() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

@Composable
fun Page(c: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(16.dp), content = c)

@Composable
fun Duo(c: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), content = c)

@Composable
fun Panel(c: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = edge()) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp), content = c)
    }

@Composable
fun Hero(c: @Composable ColumnScope.() -> Unit) {
    val p = MaterialTheme.colorScheme.primary
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(p, p.copy(alpha = 0.75f)))).padding(20.dp),
        Arrangement.spacedBy(10.dp), content = c,
    )
}

@Composable
fun Tile(n: String, t: String, m: Modifier, go: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(go, m.heightIn(min = 120.dp), shape = RoundedCornerShape(20.dp), color = c.surface, border = edge()) {
        Column(Modifier.padding(12.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(c.primary.copy(alpha = 0.12f)), Alignment.Center) {
                I(n, Modifier.size(30.dp), c.primary)
            }
            Spacer(Modifier.height(8.dp))
            Text(t, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun Btn(t: String, m: Modifier = Modifier, ghost: Boolean = false, go: () -> Unit) {
    val mm = m.fillMaxWidth().height(56.dp)
    val sh = RoundedCornerShape(16.dp)
    if (ghost) OutlinedButton(go, mm, shape = sh) { Text(t, style = MaterialTheme.typography.labelLarge) }
    else Button(go, mm, shape = sh) { Text(t, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun Title(t: String) = Text(t, style = MaterialTheme.typography.titleLarge)

@Composable
fun Sub(t: String) = Text(t, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun Sw(l: String, v: Boolean, on: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(l, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(v, on)
    }

@Composable
fun Opt(l: String, sel: Boolean, go: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickableRow(go), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(sel, go)
        Text(l, style = MaterialTheme.typography.bodyLarge)
    }

fun Modifier.clickableRow(go: () -> Unit) = clickable(onClick = go)
