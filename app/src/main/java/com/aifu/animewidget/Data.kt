package com.aifu.animewidget

import android.Manifest
import android.app.Notification
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

class TwsStateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val app = ctx.applicationContext
        TwsBatteryReader.refreshConnection(app)
        TwsBatteryReader.tryReadBondedBattery(app)
        WidgetUpdater.updateAllAsync(app, false)
    }
}

object WeatherFetcher {
    private const val P = "weather_prefs"
    data class Weather(
        val temp: Int, val humidity: Int, val wind: Int,
        val feelsLike: Int, val precip: Double,
        val rangeMin: Int, val rangeMax: Int,
        val code: Int, val desc: String, val loc: String, val updated: Long
    )
    fun get(ctx: Context): Weather {
        val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
        return Weather(
            sp.getInt("temp", 0), sp.getInt("hum", 0), sp.getInt("wind", 0),
            sp.getInt("feels", 0), sp.getFloat("precip", 0f).toDouble(),
            sp.getInt("min", 0), sp.getInt("max", 0), sp.getInt("code", 2),
            sp.getString("desc", "Memuat...") ?: "Memuat...",
            sp.getString("loc", "Lokasi...") ?: "Lokasi...",
            sp.getLong("updated", 0L)
        )
    }
    fun shouldFetch(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val updated = sp.getLong("updated", 0L)
        val lastAttempt = sp.getLong("last_attempt", 0L)
        if (updated == 0L) return now - lastAttempt > 60 * 1000
        return now - updated > 10 * 60 * 1000 && now - lastAttempt > 60 * 1000
    }
    private val fetching = AtomicBoolean(false)
    suspend fun fetch(ctx: Context, force: Boolean = false): Boolean {
        if (!fetching.compareAndSet(false, true)) return false
        return try {
            if (!force && !shouldFetch(ctx)) return false
            withContext(Dispatchers.IO) { doFetch(ctx) }
        } finally { fetching.set(false) }
    }
    private fun doFetch(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
        sp.edit().putLong("last_attempt", System.currentTimeMillis()).apply()
        var lat = -6.2088
        var lon = 106.8456
        var loc = sp.getString("loc", "Jakarta") ?: "Jakarta"
        try {
            val j = JSONObject(httpGet("https://ipapi.co/json/"))
            if (j.has("latitude") && j.has("longitude")) {
                lat = j.getDouble("latitude"); lon = j.getDouble("longitude")
            }
            val city = j.optString("city", "")
            val region = j.optString("region", "")
            val cc = j.optString("country_code", "")
            loc = when {
                city.isNotBlank() -> "$city${if (cc.isNotBlank()) ", $cc" else ""}"
                region.isNotBlank() -> "$region${if (cc.isNotBlank()) ", $cc" else ""}"
                else -> loc
            }
        } catch (_: Exception) {}
        return try {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto"
            val root = JSONObject(httpGet(url))
            val cur = root.getJSONObject("current")
            val temp = Math.round(cur.getDouble("temperature_2m")).toInt()
            val hum = Math.round(cur.getDouble("relative_humidity_2m")).toInt()
            val feels = if (cur.has("apparent_temperature")) Math.round(cur.getDouble("apparent_temperature")).toInt() else temp
            val precip = if (cur.has("precipitation")) cur.getDouble("precipitation") else 0.0
            val wind = if (cur.has("wind_speed_10m")) Math.round(cur.getDouble("wind_speed_10m")).toInt() else 0
            val code = cur.getInt("weather_code")
            var maxT = temp
            var minT = temp
            val daily = root.optJSONObject("daily")
            daily?.optJSONArray("temperature_2m_max")?.let { if (it.length() > 0) maxT = Math.round(it.getDouble(0)).toInt() }
            daily?.optJSONArray("temperature_2m_min")?.let { if (it.length() > 0) minT = Math.round(it.getDouble(0)).toInt() }
            val desc = map(code)
            sp.edit().putInt("temp", temp).putInt("hum", hum).putInt("wind", wind)
                .putInt("feels", feels).putFloat("precip", precip.toFloat())
                .putInt("min", minT).putInt("max", maxT)
                .putInt("code", code).putString("desc", desc)
                .putString("loc", loc)
                .putLong("updated", System.currentTimeMillis()).apply()
            true
        } catch (_: Exception) { false }
    }
    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000; conn.readTimeout = 10000
        conn.setRequestProperty("User-Agent", "AnimeWidget/1.0")
        return conn.inputStream.bufferedReader().use { it.readText() }
    }
    private fun map(code: Int): String = when (code) {
        0 -> "Cerah"
        1 -> "Cerah Berawan"
        2 -> "Berawan"
        3 -> "Mendung"
        45, 48 -> "Berkabut"
        51, 53, 55 -> "Gerimis"
        56, 57 -> "Gerimis Beku"
        61, 63 -> "Hujan Ringan"
        65 -> "Hujan Lebat"
        66, 67 -> "Hujan Beku"
        71, 73, 75, 77 -> "Salju"
        80, 81 -> "Hujan Lokal"
        82 -> "Hujan Deras"
        85, 86 -> "Hujan Salju"
        95 -> "Badai Petir"
        96, 99 -> "Badai Es"
        else -> "Berawan"
    }
}

object TwsBatteryReader {
    private const val P = "tws_prefs"
    data class Tws(val l: Int, val r: Int, val c: Int, val connected: Boolean, val name: String)
    fun get(ctx: Context): Tws {
        val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
        return Tws(sp.getInt("l", 0), sp.getInt("r", 0), sp.getInt("c", 0),
            sp.getBoolean("connected", false), sp.getString("name", "TWS") ?: "TWS")
    }
    private fun hasBt(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31)
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        else true
    fun refreshConnection(ctx: Context) {
        if (!hasBt(ctx)) return
        try {
            val a = BluetoothAdapter.getDefaultAdapter() ?: return
            val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
            if (!a.isEnabled) {
                if (sp.getBoolean("connected", false)) sp.edit().putBoolean("connected", false).apply()
                return
            }
            val a2dp = a.getProfileConnectionState(BluetoothProfile.A2DP)
            val hs = a.getProfileConnectionState(BluetoothProfile.HEADSET)
            val connected = a2dp == BluetoothAdapter.STATE_CONNECTED || hs == BluetoothAdapter.STATE_CONNECTED
            if (!connected && sp.getBoolean("connected", false)) {
                sp.edit().putBoolean("connected", false).apply()
            }
        } catch (_: Exception) {}
    }
    fun tryReadBondedBattery(ctx: Context): Boolean {
        if (!hasBt(ctx)) return false
        return try {
            val a = BluetoothAdapter.getDefaultAdapter() ?: return false
            val devices = a.bondedDevices ?: return false
            val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
            val oldL = sp.getInt("l", 0); val oldR = sp.getInt("r", 0); val oldC = sp.getInt("c", 0)
            val oldConn = sp.getBoolean("connected", false); val oldName = sp.getString("name", "TWS") ?: "TWS"
            for (d in devices) {
                val m = d.javaClass.getMethod("getBatteryLevel")
                val level = (m.invoke(d) as? Int) ?: continue
                if (level in 1..100) {
                    val c = if (oldC in 1..100) oldC else 0
                    val name = try { d.name ?: "TWS" } catch (_: Exception) { "TWS" }
                    val changed = oldL != level || oldR != level || oldC != c || !oldConn || oldName != name
                    if (changed) {
                        sp.edit().putInt("l", level).putInt("r", level).putInt("c", c)
                            .putBoolean("connected", true).putString("name", name)
                            .putLong("updated", System.currentTimeMillis()).apply()
                    }
                    return changed
                }
            }
            false
        } catch (_: Exception) { false }
    }
    fun onNotification(ctx: Context, sbn: StatusBarNotification): Boolean {
        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val big = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
        val sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString() ?: ""
        val all = "$title $text $big $sub"
        val pkg = sbn.packageName.lowercase()
        val low = all.lowercase()
        val looks = pkg.contains("bluetooth") || low.contains("tws") || low.contains("bud") ||
            low.contains("ear") || low.contains("headphone") ||
            (low.contains("battery") && (low.contains("left") || low.contains("right") || low.contains("case")))
        if (!looks) return false
        val nums = Regex("(\\d{1,3})\\s*%").findAll(all).map { it.groupValues[1].toInt() }.toList()
        if (nums.isEmpty()) return false
        val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
        var l = sp.getInt("l", 0); var r = sp.getInt("r", 0); var c = sp.getInt("c", 0)
        when {
            nums.size >= 3 -> { l = nums[0]; r = nums[1]; c = nums[2] }
            nums.size == 2 -> { l = nums[0]; r = nums[1] }
            else -> { l = nums[0]; r = nums[0] }
        }
        val oldL = sp.getInt("l", 0); val oldR = sp.getInt("r", 0); val oldC = sp.getInt("c", 0)
        val oldConn = sp.getBoolean("connected", false)
        if (oldConn && oldL == l && oldR == r && oldC == c) return false
        sp.edit().putInt("l", l).putInt("r", r).putInt("c", c)
            .putBoolean("connected", true).putString("name", title.ifBlank { "TWS" })
            .putLong("updated", System.currentTimeMillis()).apply()
        return true
    }
}
