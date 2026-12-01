package ir.baran.redesign

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Base64
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.reflect.KProperty

const val REPO = "OWNER/REPO" // replaced by the workflow with the real repository
const val PIN_LEN = 5
private const val CFG_URL = "https://raw.githubusercontent.com/$REPO/main/config.json"

// ───────── Persisted + observable preference ─────────
class Pref<T : Any>(private val sp: SharedPreferences, private val k: String, private val d: T) {
    private val st = mutableStateOf(read())

    @Suppress("UNCHECKED_CAST")
    private fun read(): T = when (d) {
        is Boolean -> sp.getBoolean(k, d)
        is Int -> sp.getInt(k, d)
        is Long -> sp.getLong(k, d)
        is Float -> sp.getFloat(k, d)
        else -> sp.getString(k, d as String) ?: d
    } as T

    operator fun getValue(o: Any?, p: KProperty<*>): T = st.value

    operator fun setValue(o: Any?, p: KProperty<*>, v: T) {
        st.value = v
        val e = sp.edit()
        when (v) {
            is Boolean -> e.putBoolean(k, v)
            is Int -> e.putInt(k, v)
            is Long -> e.putLong(k, v)
            is Float -> e.putFloat(k, v)
            else -> e.putString(k, v as String)
        }
        e.apply()
    }
}

class Store(ctx: Context) {
    val sp: SharedPreferences = ctx.getSharedPreferences("baran", Context.MODE_PRIVATE)
    var theme by Pref(sp, "theme", "green")
    var scale by Pref(sp, "scale", 1.15f)
    var salt by Pref(sp, "salt", "")
    var pinHash by Pref(sp, "pin", "")
    var bio by Pref(sp, "bio", false)
    var lockSec by Pref(sp, "lock", 60)
    var notif by Pref(sp, "notif", true)
    var asked by Pref(sp, "asked", false)
    var hideBal by Pref(sp, "hide", true)
    var secure by Pref(sp, "secure", false)
    var balance by Pref(sp, "bal", 12_500_000L)
    var hist by Pref(sp, "hist", "")
    var inbox by Pref(sp, "inbox", "")
    var seen by Pref(sp, "seen", 0)
    var cfgJson by Pref(sp, "cfg", "")
    var fails by Pref(sp, "fails", 0)
    var lockUntil by Pref(sp, "until", 0L)

    val hasPin get() = pinHash.isNotEmpty()
    private fun hash(pin: String) = MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }
    fun setPin(pin: String) {
        salt = ByteArray(8).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        pinHash = hash(pin)
    }
    fun checkPin(pin: String) = hasPin && hash(pin) == pinHash
    private fun String.clean() = replace("|", " ").replace("\n", " ")
    private fun push(old: String, line: String, n: Int) = (listOf(line) + old.lines()).filter { it.isNotBlank() }.take(n).joinToString("\n")
    fun addHist(title: String, amount: Long) { hist = push(hist, "${System.currentTimeMillis()}|${title.clean()}|$amount", 30) }
    fun addInbox(title: String, body: String) { inbox = push(inbox, "${System.currentTimeMillis()}|${title.clean()}|${body.clean()}", 20) }
    fun reset() { sp.edit().clear().apply() }
}

// ───────── Remote config (config.json in the repo) ─────────
class Poster(val t: String, val s: String, val c: Int)
class Cfg(val nid: Int, val nt: String, val nb: String, val banner: String, val posters: List<Poster>)

val defaultPosters = listOf(
    Poster("امنیت حساب شما اولویت ماست", "رمز و اثر انگشت را از تنظیمات فعال کنید", 0xFF057A66.toInt()),
    Poster("پرداخت قبوض، ساده و سریع", "همه قبض‌ها در چند لمس", 0xFF1F3A5F.toInt()),
    Poster("اعلان‌ها را از دست ندهید", "اطلاعیه‌ها را در همین برنامه دریافت کنید", 0xFF7A4B1E.toInt()),
)

fun color(h: String): Int = try { android.graphics.Color.parseColor(h) } catch (e: Exception) { 0xFF057A66.toInt() }

fun parseCfg(s: String): Cfg = try {
    val j = JSONObject(s)
    val n = j.optJSONObject("notice") ?: JSONObject()
    val a = j.optJSONArray("posters") ?: JSONArray()
    val ps = (0 until a.length()).map { a.getJSONObject(it).let { o -> Poster(o.optString("t"), o.optString("s"), color(o.optString("c"))) } }
    Cfg(n.optInt("id"), n.optString("title"), n.optString("body"), j.optString("banner"), ps.filter { it.t.isNotBlank() }.ifEmpty { defaultPosters })
} catch (e: Exception) {
    Cfg(0, "", "", "", defaultPosters)
}

fun buildJson(id: Int, title: String, body: String, banner: String, ps: List<List<String>>): String =
    JSONObject()
        .put("notice", JSONObject().put("id", id).put("title", title).put("body", body))
        .put("banner", banner)
        .put("posters", JSONArray(ps.filter { it[0].isNotBlank() }.map { JSONObject().put("t", it[0]).put("s", it[1]).put("c", it[2]) }))
        .toString(2)

fun httpGet(u: String): String? = try {
    (URL(u).openConnection() as HttpURLConnection).run {
        connectTimeout = 8000
        readTimeout = 8000
        if (responseCode == 200) inputStream.bufferedReader().use { it.readText() } else null
    }
} catch (e: Exception) {
    null
}

/** Commits config.json to the repo through the GitHub API (throws on failure). */
fun publish(repo: String, token: String, json: String) {
    val api = "https://api.github.com/repos/$repo/contents/config.json"
    fun call(m: String, body: String?): String {
        val c = URL(api).openConnection() as HttpURLConnection
        c.requestMethod = m
        c.setRequestProperty("Authorization", "Bearer $token")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = c.responseCode
        val txt = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code >= 400) throw Exception("HTTP $code")
        return txt
    }
    val sha = try { JSONObject(call("GET", null)).optString("sha") } catch (e: Exception) { "" }
    val b = JSONObject().put("message", "update config").put("content", Base64.encodeToString(json.toByteArray(), Base64.NO_WRAP))
    if (sha.isNotEmpty()) b.put("sha", sha)
    call("PUT", b.toString())
}

// ───────── Notifications ─────────
fun notify(ctx: Context, title: String, body: String) {
    val nm = NotificationManagerCompat.from(ctx)
    nm.createNotificationChannel(NotificationChannelCompat.Builder("main", NotificationManagerCompat.IMPORTANCE_DEFAULT).setName("اعلان‌های باران").build())
    if (!nm.areNotificationsEnabled()) return
    val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val n = NotificationCompat.Builder(ctx, "main")
        .setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true).build()
    try { nm.notify(System.currentTimeMillis().toInt(), n) } catch (e: SecurityException) { }
}

/** Fetches config.json; a notice with a higher id than the last seen one goes to the inbox and the status bar. */
fun checkNotice(ctx: Context, st: Store) {
    val j = httpGet("$CFG_URL?t=${System.currentTimeMillis()}") ?: return
    st.cfgJson = j
    val c = parseCfg(j)
    if (c.nid > st.seen && c.nt.isNotBlank()) {
        st.seen = c.nid
        st.addInbox(c.nt, c.nb)
        if (st.notif) notify(ctx, c.nt, c.nb)
    }
}

class CfgWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        checkNotice(applicationContext, Store(applicationContext))
        return Result.success()
    }
}

fun schedule(ctx: Context, on: Boolean) {
    val wm = WorkManager.getInstance(ctx)
    if (on) {
        val req = PeriodicWorkRequest.Builder(CfgWorker::class.java, 15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        wm.enqueueUniquePeriodicWork("cfg", ExistingPeriodicWorkPolicy.KEEP, req)
    } else wm.cancelUniqueWork("cfg")
}

// ───────── Formatting ─────────
fun String.fa() = map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
fun String.en() = map { if (it in '۰'..'۹') '0' + (it - '۰') else it }.joinToString("")
fun fmt(n: Long) = ("%,d".format(Locale.US, n).replace(',', '٬') + " ریال").fa()

private fun jalali(ts: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = ts }
    val gy = c.get(Calendar.YEAR); val gm = c.get(Calendar.MONTH) + 1; val gd = c.get(Calendar.DAY_OF_MONTH)
    val dm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + dm[gm - 1]
    var jy = -1595 + 33 * (days / 12053); days %= 12053
    jy += 4 * (days / 1461); days %= 1461
    if (days > 365) { jy += (days - 1) / 365; days = (days - 1) % 365 }
    val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
    val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
    return "%04d/%02d/%02d".format(Locale.US, jy, jm, jd)
}

fun stamp(ts: Long) = (jalali(ts) + "  " + SimpleDateFormat("HH:mm", Locale.US).format(Date(ts))).fa()
