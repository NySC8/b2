@file:OptIn(ExperimentalMaterial3Api::class)

package ir.baran.redesign

import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ───────── Theme ─────────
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

// ───────── Building blocks ─────────
fun String.fa() = map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

@Composable
private fun toaster(): (String) -> Unit {
    val c = LocalContext.current
    return { Toast.makeText(c, it, Toast.LENGTH_SHORT).show() }
}

@Composable
private fun edge() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun Page(c: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(16.dp), content = c)

@Composable
private fun Duo(c: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), content = c)

@Composable
private fun Panel(c: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = edge()) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp), content = c)
    }

@Composable
private fun Hero(c: @Composable ColumnScope.() -> Unit) {
    val p = MaterialTheme.colorScheme.primary
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(p, p.copy(alpha = 0.75f)))).padding(20.dp),
        Arrangement.spacedBy(10.dp), content = c,
    )
}

@Composable
private fun Tile(i: ImageVector, t: String, m: Modifier, go: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(go, m.heightIn(min = 120.dp), shape = RoundedCornerShape(20.dp), color = c.surface, border = edge()) {
        Column(Modifier.padding(12.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(c.primary.copy(alpha = 0.12f)), Alignment.Center) {
                Icon(i, null, Modifier.size(30.dp), c.primary)
            }
            Spacer(Modifier.height(8.dp))
            Text(t, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Btn(t: String, m: Modifier = Modifier, ghost: Boolean = false, go: () -> Unit) {
    val mm = m.fillMaxWidth().height(56.dp)
    val sh = RoundedCornerShape(16.dp)
    if (ghost) OutlinedButton(go, mm, shape = sh) { Text(t, style = MaterialTheme.typography.labelLarge) }
    else Button(go, mm, shape = sh) { Text(t, style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun Title(t: String) = Text(t, style = MaterialTheme.typography.titleLarge)

@Composable
private fun Sub(t: String) = Text(t, color = MaterialTheme.colorScheme.onSurfaceVariant)

// ───────── Screens ─────────
private val homeTiles = listOf(
    Triple("transfer", "انتقال پول", Icons.AutoMirrored.Filled.Send), Triple("bills", "پرداخت قبوض", Icons.Filled.Email),
    Triple("net", "بسته اینترنت", Icons.Filled.Info), Triple("charge", "خرید شارژ", Icons.Filled.Phone),
    Triple("stmt", "صورت‌حساب", Icons.AutoMirrored.Filled.List), Triple("chq", "خدمات چک", Icons.Filled.Create),
)

@Composable
private fun Home(go: (String) -> Unit) {
    val toast = toaster()
    var show by remember { mutableStateOf(false) }
    val on = MaterialTheme.colorScheme.onPrimary
    Page {
        Text("سلام، کاربر نمونه", style = MaterialTheme.typography.headlineMedium)
        Hero {
            Text("موجودی حساب", color = on, style = MaterialTheme.typography.bodyMedium)
            Text(if (show) "۱۲٬۵۰۰٬۰۰۰ ریال" else "••••••••", color = on, style = MaterialTheme.typography.headlineMedium)
            TextButton({ show = !show }) { Text(if (show) "پنهان کردن موجودی" else "نمایش موجودی", color = on, style = MaterialTheme.typography.labelLarge) }
        }
        homeTiles.chunked(2).forEach { row ->
            Duo {
                row.forEach { (id, label, icon) ->
                    Tile(icon, label, Modifier.weight(1f)) { if (id == "transfer" || id == "bills") go(id) else toast("در نسخه نمایشی فعال نیست") }
                }
            }
        }
    }
}

@Composable
private fun Accounts() {
    val toast = toaster()
    Page {
        Title("حساب‌ها")
        listOf("سپرده کوتاه‌مدت عادی" to "۱۲۳۴۵۶۷۸۹۰", "سپرده قرض‌الحسنه جاری" to "۰۹۸۷۶۵۴۳۲۱").forEach { (kind, no) ->
            Panel {
                Text(kind, style = MaterialTheme.typography.titleMedium)
                Sub("شماره حساب: $no — باز")
                Duo {
                    Btn("صورت‌حساب", Modifier.weight(1f), true) { toast("نمایشی") }
                    Btn("دریافت شبا", Modifier.weight(1f), true) { toast("نمایشی") }
                }
            }
        }
    }
}

@Composable
private fun Cards() {
    val toast = toaster()
    val on = MaterialTheme.colorScheme.onPrimary
    Page {
        Title("کارت‌ها")
        Hero {
            Text("بانک کشاورزی", color = on, style = MaterialTheme.typography.titleMedium)
            Text("۶۰۳۷ - ۹۹•• - •••• - ۱۲۳۴", color = on, style = MaterialTheme.typography.titleLarge)
            Text("کاربر نمونه", color = on, style = MaterialTheme.typography.bodyLarge)
        }
        listOf(
            listOf("رمز پویا" to Icons.Filled.Lock, "کارت به کارت" to Icons.AutoMirrored.Filled.Send),
            listOf("مدیریت کارت" to Icons.Filled.Settings, "فعال‌سازی کارت" to Icons.Filled.Check),
        ).forEach { row -> Duo { row.forEach { (t, i) -> Tile(i, t, Modifier.weight(1f)) { toast("نمایشی") } } } }
    }
}

@Composable
private fun Loans() {
    val toast = toaster()
    Page {
        Title("تسهیلات")
        Panel { Text("تسهیلات فعالی برای نمایش وجود ندارد.", style = MaterialTheme.typography.bodyLarge) }
        Btn("درخواست تسهیلات") { toast("نمایشی") }
        Btn("پرداخت قسط", ghost = true) { toast("نمایشی") }
        Btn("جدول اقساط", ghost = true) { toast("نمایشی") }
    }
}

@Composable
private fun Transfer() {
    val toast = toaster()
    var src by remember { mutableStateOf("") }
    var dst by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf(false) }
    val num = KeyboardOptions(keyboardType = KeyboardType.Number)
    Page {
        Title("انتقال پول")
        Sub("حسابی، کارت به کارت، پل، پایا و ساتنا")
        OutlinedTextField(src, { src = it }, Modifier.fillMaxWidth(), label = { Text("مبدا (کارت یا حساب)") }, keyboardOptions = num, singleLine = true)
        OutlinedTextField(dst, { dst = it }, Modifier.fillMaxWidth(), label = { Text("مقصد (کارت، حساب یا شبا)") }, singleLine = true)
        OutlinedTextField(amt, { amt = it }, Modifier.fillMaxWidth(), label = { Text("مبلغ (ریال)") }, keyboardOptions = num, singleLine = true)
        Btn("ادامه") { if (src.isBlank() || dst.isBlank() || amt.isBlank()) toast("همه فیلدها را پر کنید") else ask = true }
    }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("تأیید انتقال") },
        text = { Text("مبلغ ${amt.fa()} ریال به ${dst.fa()} منتقل شود؟\n(نسخه نمایشی؛ تراکنشی انجام نمی‌شود)") },
        confirmButton = { TextButton({ ask = false; toast("نمایشی: انجام نشد") }) { Text("تأیید") } },
        dismissButton = { TextButton({ ask = false }) { Text("انصراف") } },
    )
}

@Composable
private fun Bills() {
    val toast = toaster()
    Page {
        Title("پرداخت قبوض")
        listOf(
            Triple("تلفن همراه", "با شماره همراه", Icons.Filled.Phone), Triple("تلفن ثابت", "با شماره و کدشهر", Icons.Filled.Call),
            Triple("برق", "با شناسه قبض", Icons.Filled.Star), Triple("گاز", "با شماره اشتراک", Icons.Filled.Home),
        ).forEach { (t, s, i) ->
            Surface({ toast("نمایشی") }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = edge()) {
                Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Icon(i, null, Modifier.size(32.dp), MaterialTheme.colorScheme.primary)
                    Column { Text(t, style = MaterialTheme.typography.titleMedium); Sub(s) }
                }
            }
        }
    }
}

@Composable
private fun Settings(th: String, sc: Float, onTh: (String) -> Unit, onSc: (Float) -> Unit) = Page {
    Title("تنظیمات")
    Panel {
        Text("پوسته (تم)", style = MaterialTheme.typography.titleMedium)
        Pals.forEach { p ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { onTh(p.id) }, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                RadioButton(th == p.id, { onTh(p.id) })
                Box(Modifier.size(24.dp).clip(CircleShape).background(p.p))
                Box(Modifier.size(24.dp).clip(CircleShape).background(p.acc))
                Text(p.name, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    Panel {
        Text("اندازه متن", style = MaterialTheme.typography.titleMedium)
        listOf("عادی" to 1f, "بزرگ" to 1.15f, "خیلی بزرگ" to 1.3f).forEach { (n, v) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { onSc(v) }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(sc == v, { onSc(v) })
                Text(n, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    Panel {
        Text("درباره", style = MaterialTheme.typography.titleMedium)
        Sub("طراحی مجدد رابط باران؛ نسخه نمایشی با داده‌های ساختگی و مستقل از بانک کشاورزی.")
    }
}

// ───────── App ─────────
private val tabs = listOf(
    "خانه" to Icons.Filled.Home, "حساب‌ها" to Icons.AutoMirrored.Filled.List, "کارت‌ها" to Icons.Filled.AccountBox,
    "تسهیلات" to Icons.Filled.DateRange, "تنظیمات" to Icons.Filled.Settings,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sp = getSharedPreferences("baran", MODE_PRIVATE)
        setContent { BaranApp(sp) }
    }
}

@Composable
fun BaranApp(sp: SharedPreferences) {
    var th by remember { mutableStateOf(sp.getString("t", "green") ?: "green") }
    var sc by remember { mutableStateOf(sp.getFloat("s", 1.15f)) }
    val d = LocalDensity.current
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides Density(d.density, d.fontScale * sc),
    ) {
        BaranTheme(Pals.firstOrNull { it.id == th } ?: Pals[0]) {
            Root(th, sc, { th = it; sp.edit().putString("t", it).apply() }, { sc = it; sp.edit().putFloat("s", it).apply() })
        }
    }
}

@Composable
private fun Root(th: String, sc: Float, onTh: (String) -> Unit, onSc: (Float) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var sub by remember { mutableStateOf<String?>(null) }
    BackHandler(sub != null) { sub = null }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 12.dp),
                    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
                ) {
                    if (sub != null) IconButton({ sub = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
                    Image(painterResource(R.drawable.logo), null, Modifier.size(40.dp))
                    Text("باران", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        bottomBar = {
            if (sub == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(tab == i, { tab = i }, { Icon(icon, null) }, label = { Text(label, maxLines = 1) })
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (sub) {
                "transfer" -> Transfer()
                "bills" -> Bills()
                else -> when (tab) {
                    0 -> Home { sub = it }
                    1 -> Accounts()
                    2 -> Cards()
                    3 -> Loans()
                    else -> Settings(th, sc, onTh, onSc)
                }
            }
        }
    }
}
