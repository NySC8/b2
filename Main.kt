@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package ir.baran.redesign

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

fun canBio(c: Context) =
    BiometricManager.from(c).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

class MainActivity : FragmentActivity() {
    var store by mutableStateOf<Store?>(null)
    var locked by mutableStateOf(true)
    var tick by mutableIntStateOf(0)
    private var stopAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        applySecure()
        setContent { store?.let { BaranApp(this, it) } }
    }

    override fun onStart() {
        super.onStart()
        val s = Store(this)
        if (stopAt > 0 && System.currentTimeMillis() - stopAt > s.lockSec * 1000L) locked = true
        store = s
        tick++
    }

    override fun onStop() {
        super.onStop()
        stopAt = System.currentTimeMillis()
    }

    fun applySecure() {
        if (store?.secure == true) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun bio(ok: () -> Unit, fail: (String) -> Unit) {
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("ورود با اثر انگشت").setNegativeButtonText("استفاده از رمز")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build()
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = ok()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = fail(errString.toString())
        }).authenticate(info)
    }
}

@Composable
fun BaranApp(a: MainActivity, st: Store) {
    val d = LocalDensity.current
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides Density(d.density, d.fontScale * st.scale),
    ) {
        BaranTheme(Pals.firstOrNull { it.id == st.theme } ?: Pals[0]) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when {
                    !st.hasPin -> Setup(st) { a.locked = false }
                    a.locked -> Login(a, st)
                    else -> Root(a, st)
                }
            }
        }
    }
}

// ───────── Login / PIN ─────────
@Composable
fun PinPad(title: String, hint: String, onFull: (String) -> Unit, bio: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    var pin by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(24.dp), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(hint, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(PIN_LEN) { i -> Box(Modifier.size(18.dp).clip(CircleShape).background(if (i < pin.length) c.primary else c.outlineVariant)) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("123", "456", "789", "b0d").forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { ch ->
                            Box(Modifier.size(76.dp), Alignment.Center) {
                                when (ch) {
                                    'b' -> bio?.let { IconButton(it, Modifier.size(76.dp)) { I("fingerprint", Modifier.size(34.dp), c.primary) } }
                                    'd' -> IconButton({ pin = pin.dropLast(1) }, Modifier.size(76.dp)) { I("del", Modifier.size(30.dp)) }
                                    else -> Surface(
                                        { pin += ch; if (pin.length == PIN_LEN) { val p = pin; pin = ""; onFull(p) } },
                                        Modifier.size(76.dp), shape = CircleShape, color = c.surface, border = edge(),
                                    ) { Box(Modifier.fillMaxSize(), Alignment.Center) { Text(ch.toString().fa(), style = MaterialTheme.typography.titleLarge) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Brand(sub: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Image(painterResource(R.drawable.logo), null, Modifier.size(84.dp))
    Text("باران", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
    Sub(sub)
}

@Composable
fun Setup(st: Store, done: () -> Unit) {
    var first by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.Center, Alignment.CenterHorizontally) {
        Brand("خوش آمدید؛ ابتدا رمز ورود بسازید")
        PinPad(
            if (first.isEmpty()) "رمز ورود تازه" else "تکرار رمز",
            if (first.isEmpty()) err.ifEmpty { "یک رمز $PIN_LEN رقمی انتخاب کنید".fa() } else "برای تأیید، همان رمز را دوباره بزنید",
            { p ->
                if (first.isEmpty()) { first = p; err = "" }
                else if (first == p) { st.setPin(p); done() }
                else { first = ""; err = "دو رمز یکسان نبود؛ دوباره شروع کنید" }
            },
        )
    }
}

@Composable
fun Login(a: MainActivity, st: Store) {
    var err by remember { mutableStateOf("") }
    var forgot by remember { mutableStateOf(false) }
    val can = st.bio && canBio(a)
    LaunchedEffect(Unit) { if (can) a.bio({ a.locked = false }, {}) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.Center, Alignment.CenterHorizontally) {
        Brand("ورود به حساب")
        PinPad("رمز ورود را وارد کنید", err, { p ->
            val now = System.currentTimeMillis()
            if (now < st.lockUntil) err = "چند تلاش ناموفق؛ ${(st.lockUntil - now) / 1000 + 1} ثانیه صبر کنید".fa()
            else if (st.checkPin(p)) { st.fails = 0; a.locked = false }
            else {
                st.fails += 1
                if (st.fails >= 5) { st.lockUntil = now + 30_000; st.fails = 0; err = "رمز ۵ بار اشتباه بود؛ ۳۰ ثانیه صبر کنید" }
                else err = "رمز اشتباه است؛ ${5 - st.fails} تلاش باقی مانده".fa()
            }
        }, if (can) ({ a.bio({ a.locked = false }, { err = it }) }) else null)
        TextButton({ forgot = true }) { Text("رمز را فراموش کرده‌اید؟", style = MaterialTheme.typography.labelLarge) }
    }
    if (forgot) AlertDialog(
        onDismissRequest = { forgot = false },
        title = { Text("بازنشانی برنامه") },
        text = { Text("برای ساخت رمز تازه، همه اطلاعات این برنامه پاک می‌شود.") },
        confirmButton = { TextButton({ st.reset(); schedule(a, false); a.recreate() }) { Text("پاک کن") } },
        dismissButton = { TextButton({ forgot = false }) { Text("انصراف") } },
    )
}

@Composable
fun ChangePin(st: Store, done: () -> Unit) {
    val toast = toaster()
    var step by remember { mutableIntStateOf(0) }
    var first by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Page {
        PinPad(
            listOf("رمز فعلی", "رمز تازه", "تکرار رمز تازه")[step], err,
            { p ->
                when (step) {
                    0 -> if (st.checkPin(p)) { step = 1; err = "" } else err = "رمز فعلی درست نیست"
                    1 -> { first = p; step = 2; err = "" }
                    else -> if (p == first) { st.setPin(p); toast("رمز تغییر کرد"); done() } else { step = 1; err = "دو رمز یکسان نبود" }
                }
            },
        )
    }
}

// ───────── Navigation ─────────
private val tabs = listOf("خانه" to "home", "حساب‌ها" to "wallet", "کارت‌ها" to "card", "تسهیلات" to "loan", "تنظیمات" to "settings")

@Composable
fun notifPermission(res: (Boolean) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val l = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), res)
    return {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            l.launch(Manifest.permission.POST_NOTIFICATIONS)
        else res(true)
    }
}

@Composable
fun Root(a: MainActivity, st: Store) {
    val toast = toaster()
    var tab by remember { mutableIntStateOf(0) }
    var sub by remember { mutableStateOf<String?>(null) }
    val cfg = remember(st.cfgJson) { parseCfg(st.cfgJson) }
    val ask = notifPermission { ok -> if (ok) schedule(a, st.notif) }
    LaunchedEffect(Unit) {
        if (st.notif && !st.asked) { st.asked = true; ask() } else schedule(a, st.notif)
    }
    LaunchedEffect(a.tick) { withContext(Dispatchers.IO) { checkNotice(a, st) } }
    BackHandler(sub != null) { sub = null }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    if (sub != null) IconButton({ sub = null }) { I("back") }
                    Image(painterResource(R.drawable.logo), null, Modifier.size(40.dp))
                    Text("باران", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    IconButton({ sub = "inbox" }) { I("bell") }
                    IconButton({ a.locked = true }) { I("lock") }
                }
            }
        },
        bottomBar = {
            if (sub == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { i, (label, ic) ->
                    NavigationBarItem(tab == i, { tab = i }, { I(ic) }, label = { Text(label, maxLines = 1) })
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (sub) {
                "transfer" -> Pay(st, "انتقال پول", listOf("مبدا (کارت یا حساب)", "مقصد (کارت، حساب یا شبا)"), "انتقال به") { sub = null }
                "bills" -> Pay(st, "پرداخت قبوض", listOf("شناسه قبض"), "قبض") { sub = null }
                "charge" -> Pay(st, "خرید شارژ", listOf("شماره موبایل"), "شارژ") { sub = null }
                "inbox" -> Inbox(st)
                "pin" -> ChangePin(st) { sub = null }
                "admin" -> Admin(st, cfg)
                else -> when (tab) {
                    0 -> Home(st, cfg) { id -> if (id == "stmt") tab = 1 else if (id in listOf("transfer", "bills", "charge")) sub = id else toast("در نسخه نمایشی فعال نیست") }
                    1 -> Accounts(st)
                    2 -> Cards()
                    3 -> Loans()
                    else -> SettingsScreen(a, st) { sub = it }
                }
            }
        }
    }
}

// ───────── Home + posters ─────────
@Composable
fun Posters(ps: List<Poster>) {
    val pg = rememberPagerState { ps.size }
    LaunchedEffect(ps.size) { while (ps.size > 1) { delay(4500); pg.animateScrollToPage((pg.currentPage + 1) % ps.size) } }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        HorizontalPager(pg, Modifier.fillMaxWidth().height(150.dp), pageSpacing = 12.dp) { i ->
            val p = ps[i]
            val c = Color(p.c)
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(c, c.copy(alpha = 0.72f))))
                    .drawBehind {
                        drawCircle(Color.White.copy(alpha = 0.10f), size.height * 0.9f, Offset(size.width * 0.15f, size.height * 0.2f))
                        drawCircle(Color.White.copy(alpha = 0.08f), size.height * 0.5f, Offset(size.width * 0.35f, size.height))
                    }.padding(20.dp),
                Alignment.CenterStart,
            ) {
                Image(painterResource(R.drawable.logo), null, Modifier.align(Alignment.CenterEnd).size(80.dp), alpha = 0.3f)
                Column(Modifier.fillMaxWidth(0.72f), Arrangement.spacedBy(6.dp)) {
                    Text(p.t, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(p.s, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (ps.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(ps.size) { i -> Box(Modifier.height(8.dp).width(if (i == pg.currentPage) 22.dp else 8.dp).clip(CircleShape).background(if (i == pg.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) }
        }
    }
}

private val homeTiles = listOf(
    Triple("transfer", "انتقال پول", "transfer"), Triple("bills", "پرداخت قبوض", "bill"),
    Triple("net", "بسته اینترنت", "net"), Triple("charge", "خرید شارژ", "charge"),
    Triple("stmt", "صورت‌حساب", "stmt"), Triple("chq", "خدمات چک", "cheque"),
)

@Composable
fun TxList(st: Store, n: Int) {
    val h = st.hist.lines().filter { it.isNotBlank() }.take(n)
    if (h.isEmpty()) Sub("تراکنشی ثبت نشده است.")
    h.forEach { l ->
        val p = l.split("|")
        val amt = p.getOrNull(2)?.toLongOrNull() ?: 0L
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.getOrElse(1) { "" }, style = MaterialTheme.typography.titleSmall)
                Sub(stamp(p[0].toLongOrNull() ?: 0L))
            }
            Text(
                (if (amt < 0) "− " else "+ ") + fmt(abs(amt)), style = MaterialTheme.typography.titleSmall,
                color = if (amt < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun Home(st: Store, cfg: Cfg, go: (String) -> Unit) {
    var show by remember { mutableStateOf(!st.hideBal) }
    val on = MaterialTheme.colorScheme.onPrimary
    Page {
        Posters(cfg.posters)
        if (cfg.banner.isNotBlank()) Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)) {
            Text(cfg.banner, Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Hero {
            Text("موجودی حساب", color = on, style = MaterialTheme.typography.bodyMedium)
            Text(if (show) fmt(st.balance) else "••••••••", color = on, style = MaterialTheme.typography.headlineMedium)
            TextButton({ show = !show }) {
                I(if (show) "eyeoff" else "eye", Modifier.size(22.dp), on)
                Spacer(Modifier.width(8.dp))
                Text(if (show) "پنهان کردن" else "نمایش موجودی", color = on, style = MaterialTheme.typography.labelLarge)
            }
        }
        homeTiles.chunked(2).forEach { row -> Duo { row.forEach { (id, label, ic) -> Tile(ic, label, Modifier.weight(1f)) { go(id) } } } }
        Panel { Text("تراکنش‌های اخیر", style = MaterialTheme.typography.titleMedium); TxList(st, 3) }
    }
}

// ───────── Other tabs ─────────
@Composable
fun Accounts(st: Store) = Page {
    Title("حساب‌ها")
    Panel {
        Text("سپرده کوتاه‌مدت عادی", style = MaterialTheme.typography.titleMedium)
        Sub("شماره حساب: ۱۲۳۴۵۶۷۸۹۰ — باز")
        Text(fmt(st.balance), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
    }
    Panel { Text("صورت‌حساب", style = MaterialTheme.typography.titleMedium); TxList(st, 30) }
}

@Composable
fun Cards() {
    val toast = toaster()
    val on = MaterialTheme.colorScheme.onPrimary
    Page {
        Title("کارت‌ها")
        Hero {
            Text("بانک کشاورزی", color = on, style = MaterialTheme.typography.titleMedium)
            Text("۶۰۳۷ - ۹۹•• - •••• - ۱۲۳۴", color = on, style = MaterialTheme.typography.titleLarge)
            Text("کاربر نمونه", color = on, style = MaterialTheme.typography.bodyLarge)
        }
        listOf(listOf("رمز پویا" to "lock", "کارت به کارت" to "transfer"), listOf("مدیریت کارت" to "settings", "فعال‌سازی کارت" to "shield"))
            .forEach { row -> Duo { row.forEach { (t, i) -> Tile(i, t, Modifier.weight(1f)) { toast("نمایشی") } } } }
    }
}

@Composable
fun Loans() {
    val toast = toaster()
    Page {
        Title("تسهیلات")
        Panel { Text("تسهیلات فعالی برای نمایش وجود ندارد.", style = MaterialTheme.typography.bodyLarge) }
        Btn("درخواست تسهیلات") { toast("نمایشی") }
        Btn("پرداخت قسط", ghost = true) { toast("نمایشی") }
        Btn("جدول اقساط", ghost = true) { toast("نمایشی") }
    }
}

// ───────── Payments (PIN-confirmed) ─────────
@Composable
fun Confirm(st: Store, text: String, onOk: () -> Unit, onNo: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text("تأیید با رمز") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text)
                OutlinedTextField(
                    pin, { pin = it.take(PIN_LEN) }, label = { Text(if (bad) "رمز نادرست است" else "رمز ورود") }, isError = bad, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            }
        },
        confirmButton = { TextButton({ if (st.checkPin(pin.en())) onOk() else bad = true }) { Text("تأیید") } },
        dismissButton = { TextButton(onNo) { Text("انصراف") } },
    )
}

@Composable
fun Pay(st: Store, title: String, labels: List<String>, memo: String, done: () -> Unit) {
    val toast = toaster()
    val f = remember { mutableStateListOf(*Array(labels.size + 1) { "" }) }
    var ask by remember { mutableStateOf(false) }
    val amt = f.last().en().toLongOrNull() ?: 0L
    Page {
        Title(title)
        Sub("موجودی: ${fmt(st.balance)}")
        labels.forEachIndexed { i, l -> OutlinedTextField(f[i], { f[i] = it }, Modifier.fillMaxWidth(), label = { Text(l) }, singleLine = true) }
        OutlinedTextField(
            f.last(), { f[f.lastIndex] = it }, Modifier.fillMaxWidth(), label = { Text("مبلغ (ریال)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Btn("ادامه") {
            when {
                f.take(labels.size).any { it.isBlank() } || amt <= 0 -> toast("همه فیلدها را درست پر کنید")
                amt > st.balance -> toast("موجودی کافی نیست")
                else -> ask = true
            }
        }
    }
    if (ask) Confirm(st, "مبلغ ${fmt(amt)} پرداخت شود؟ (نسخه نمایشی)", {
        st.balance -= amt
        st.addHist("$memo ${f[labels.lastIndex]}", -amt)
        ask = false; toast("انجام شد"); done()
    }, { ask = false })
}

// ───────── Inbox + Settings ─────────
@Composable
fun Inbox(st: Store) = Page {
    Title("اعلان‌ها")
    val rows = st.inbox.lines().filter { it.isNotBlank() }
    if (rows.isEmpty()) Panel { Sub("هنوز اعلانی دریافت نشده است.") }
    rows.forEach { l ->
        val p = l.split("|")
        Panel {
            Text(p.getOrElse(1) { "" }, style = MaterialTheme.typography.titleMedium)
            Text(p.getOrElse(2) { "" }, style = MaterialTheme.typography.bodyMedium)
            Sub(stamp(p[0].toLongOrNull() ?: 0L))
        }
    }
}

@Composable
fun SettingsScreen(a: MainActivity, st: Store, go: (String) -> Unit) {
    val toast = toaster()
    val scope = rememberCoroutineScope()
    var taps by remember { mutableIntStateOf(0) }
    var wipe by remember { mutableStateOf(false) }
    val ask = notifPermission { ok -> st.notif = ok; schedule(a, ok); if (!ok) toast("اجازه اعلان داده نشد") }
    Page {
        Title("تنظیمات")
        Panel {
            Text("ظاهر", style = MaterialTheme.typography.titleMedium)
            Pals.forEach { p ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickableRow { st.theme = p.id }, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    RadioButton(st.theme == p.id, { st.theme = p.id })
                    Box(Modifier.size(24.dp).clip(CircleShape).background(p.p))
                    Box(Modifier.size(24.dp).clip(CircleShape).background(p.acc))
                    Text(p.name, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Text("اندازه متن", style = MaterialTheme.typography.titleMedium)
            listOf("عادی" to 1f, "بزرگ" to 1.15f, "خیلی بزرگ" to 1.3f).forEach { (n, v) -> Opt(n, st.scale == v) { st.scale = v } }
        }
        Panel {
            Text("امنیت", style = MaterialTheme.typography.titleMedium)
            Sw("ورود با اثر انگشت", st.bio) { on ->
                if (!on) st.bio = false
                else if (!canBio(a)) toast("اثر انگشت روی این دستگاه فعال نیست")
                else a.bio({ st.bio = true }, { toast(it) })
            }
            Btn("تغییر رمز ورود", ghost = true) { go("pin") }
            Text("قفل خودکار پس از خروج از برنامه", style = MaterialTheme.typography.titleSmall)
            listOf("بلافاصله" to 0, "۳۰ ثانیه" to 30, "۱ دقیقه" to 60, "۵ دقیقه" to 300).forEach { (n, v) -> Opt(n, st.lockSec == v) { st.lockSec = v } }
            Sw("جلوگیری از اسکرین‌شات", st.secure) { st.secure = it; a.applySecure() }
            Sw("موجودی پنهان باشد", st.hideBal) { st.hideBal = it }
        }
        Panel {
            Text("اعلان‌ها", style = MaterialTheme.typography.titleMedium)
            Sw("دریافت اعلان‌ها", st.notif) { on -> if (on) ask() else { st.notif = false; schedule(a, false) } }
            Btn("اعلان آزمایشی", ghost = true) { notify(a, "باران", "این یک اعلان آزمایشی است"); toast("ارسال شد") }
            Btn("بررسی پیام جدید", ghost = true) { scope.launch { withContext(Dispatchers.IO) { checkNotice(a, st) }; toast("بررسی شد") } }
        }
        Panel {
            Text("حساب کاربری", style = MaterialTheme.typography.titleMedium)
            Btn("قفل برنامه", ghost = true) { a.locked = true }
            Btn("بازنشانی کامل برنامه", ghost = true) { wipe = true }
        }
        Panel {
            Text("درباره", style = MaterialTheme.typography.titleMedium)
            Text("نسخه ۰٫۲٫۰", Modifier.clickableRow { taps++; if (taps >= 7) { taps = 0; go("admin") } })
            Sub("طراحی مجدد رابط باران؛ نسخه نمایشی با داده‌های ساختگی و مستقل از بانک کشاورزی.")
        }
    }
    if (wipe) AlertDialog(
        onDismissRequest = { wipe = false },
        title = { Text("بازنشانی کامل") },
        text = { Text("رمز، تنظیمات و تراکنش‌های نمایشی پاک می‌شود.") },
        confirmButton = { TextButton({ st.reset(); schedule(a, false); a.recreate() }) { Text("پاک کن") } },
        dismissButton = { TextButton({ wipe = false }) { Text("انصراف") } },
    )
}

// ───────── Admin panel (7 taps on version) ─────────
@Composable
fun Admin(st: Store, cfg: Cfg) {
    val toast = toaster()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var repo by remember { mutableStateOf(REPO) }
    var token by remember { mutableStateOf("") }
    var title by remember { mutableStateOf(cfg.nt) }
    var body by remember { mutableStateOf(cfg.nb) }
    var banner by remember { mutableStateOf(cfg.banner) }
    var fresh by remember { mutableStateOf(true) }
    val ps = remember {
        mutableStateListOf<List<String>>().apply {
            repeat(3) { i -> add(cfg.posters.getOrNull(i)?.let { listOf(it.t, it.s, "#%06X".format(it.c and 0xFFFFFF)) } ?: listOf("", "", "#057A66")) }
        }
    }
    @Composable
    fun F(l: String, v: String, on: (String) -> Unit) = OutlinedTextField(v, on, Modifier.fillMaxWidth(), label = { Text(l) })
    Page {
        Title("پنل مدیریت")
        Sub("تنظیمات در config.json مخزن گیت‌هاب ذخیره می‌شود و همه نسخه‌های برنامه آن را دریافت می‌کنند.")
        Panel {
            Text("اعلان", style = MaterialTheme.typography.titleMedium)
            F("عنوان", title) { title = it }
            F("متن", body) { body = it }
            Sw("اعلان جدید ارسال شود (شناسه ${(cfg.nid + 1)})".fa(), fresh) { fresh = it }
            F("بنر اطلاعیه بالای صفحه خانه", banner) { banner = it }
        }
        ps.forEachIndexed { i, p ->
            Panel {
                Text("پوستر ${i + 1}".fa(), style = MaterialTheme.typography.titleMedium)
                F("عنوان", p[0]) { ps[i] = listOf(it, p[1], p[2]) }
                F("زیرعنوان", p[1]) { ps[i] = listOf(p[0], it, p[2]) }
                F("رنگ (مثلاً #057A66)", p[2]) { ps[i] = listOf(p[0], p[1], it) }
            }
        }
        Panel {
            Text("انتشار", style = MaterialTheme.typography.titleMedium)
            F("مخزن (owner/repo)", repo) { repo = it }
            OutlinedTextField(token, { token = it }, Modifier.fillMaxWidth(), label = { Text("توکن گیت‌هاب (ذخیره نمی‌شود)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            Btn("انتشار در GitHub") {
                val json = buildJson(if (fresh) cfg.nid + 1 else cfg.nid, title, body, banner, ps.toList())
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { publish(repo.trim(), token.trim(), json) }.fold({ "منتشر شد؛ تا چند دقیقه دیگر اعمال می‌شود" }, { "خطا: ${it.message}" }) }
                    toast(r)
                }
            }
            Btn("اعلان آزمایشی روی همین دستگاه", ghost = true) { notify(ctx, title.ifBlank { "باران" }, body); toast("ارسال شد") }
        }
    }
}
