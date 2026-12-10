/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/*
 * Four more home screen widgets: a glass clock, a doodle clock, weather and a music player.
 * Weather and music are off until you turn them on in Widgets and tiles. While they are off they do nothing at all:
 * no internet, no location, no listening.
 */

class GlassClockWidget : AshuWidget("glassclock")
/** The doodle clock is a picture: it is drawn again when the widget is resized and when the date, the time or the time zone changes. */
class DoodleClockWidget : AshuWidget("doodle") {
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        try { HomeWidgets.refreshOne(context, appWidgetId) } catch (_: Exception) {}
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                try { HomeWidgets.refreshKind(context, "doodle") } catch (_: Exception) {}
            }
        }
    }
}
class MusicWidget : AshuWidget("music")
class TiltClockWidget : AshuWidget("tilt")
class BatteryGlassWidget : AshuWidget("batteryglass")

/** The weather refreshes itself when the system updates the widget, about every half hour, and only when it is on. */
class WeatherWidget : AshuWidget("weather") {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        if (Weather.enabled(context) && Weather.stale(context)) {
            val p = goAsync()
            val app = context.applicationContext
            Thread {
                try { Weather.refresh(app) } catch (_: Exception) {} finally { try { p.finish() } catch (_: Exception) {} }
            }.start()
        }
    }
}

// ------------------------------------------------------------------ weather

/**
 * Weather from Open-Meteo (open source, no key, no account) and place names from Open-Meteo geocoding and OpenStreetMap.
 * Nothing is requested unless the weather widget is turned on.
 */
object Weather {
    class Place(val name: String, val sub: String, val lat: Double, val lon: Double)
    class Now(val temp: Int, val code: Int, val day: Boolean, val place: String)

    fun enabled(ctx: Context) = LockStore.bool(ctx, "wx_on", false)
    fun fahrenheit(ctx: Context) = LockStore.bool(ctx, "wx_f", false)
    fun place(ctx: Context): String = LockStore.str(ctx, "wx_place", "")
    fun hasPlace(ctx: Context) = LockStore.str(ctx, "wx_lat", "").isNotEmpty() && LockStore.str(ctx, "wx_lon", "").isNotEmpty()

    fun cached(ctx: Context): Now? {
        val t = LockStore.str(ctx, "wx_temp", "").toIntOrNull() ?: return null
        return Now(t, LockStore.int(ctx, "wx_code", 0), LockStore.bool(ctx, "wx_day", true), place(ctx))
    }

    fun stale(ctx: Context): Boolean {
        val at = LockStore.str(ctx, "wx_at", "").toLongOrNull() ?: return true
        return System.currentTimeMillis() - at > 25 * 60_000L
    }

    fun text(code: Int, day: Boolean): String = when (code) {
        0 -> if (day) "Clear sky" else "Clear night"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
        71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Thunderstorm"
        else -> "Cloudy"
    }

    fun icon(code: Int, day: Boolean): Int = when (code) {
        0, 1 -> if (day) R.drawable.wx_sun else R.drawable.wx_moon
        2 -> if (day) R.drawable.wx_part_day else R.drawable.wx_part_night
        45, 48 -> R.drawable.wx_fog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.drawable.wx_rain
        71, 73, 75, 77, 85, 86 -> R.drawable.wx_snow
        95, 96, 99 -> R.drawable.wx_storm
        else -> R.drawable.wx_cloud
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "Ashutool/5 (https://github.com/ashutoshnishad799-svg/AshuTools)")
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Places that match a name. Blocking, call it off the main thread. */
    fun search(q: String): List<Place> {
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=6&language=en&format=json&name=" + URLEncoder.encode(q.trim(), "UTF-8")
        val arr = JSONObject(get(url)).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<Place>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val sub = listOf(o.optString("admin1"), o.optString("country")).filter { it.isNotEmpty() }.joinToString(", ")
            out.add(Place(o.optString("name"), sub, o.getDouble("latitude"), o.getDouble("longitude")))
        }
        return out
    }

    private fun nameAt(lat: Double, lon: Double): String {
        val a = JSONObject(get("https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=10&lat=$lat&lon=$lon")).optJSONObject("address") ?: return ""
        for (k in listOf("city", "town", "village", "suburb", "county", "state_district", "state")) {
            val s = a.optString(k)
            if (s.isNotEmpty()) return s
        }
        return ""
    }

    /** Where the phone last was, named by OpenStreetMap. Null when there is no permission or no location yet. Blocking. */
    fun fromDevice(ctx: Context): Place? {
        if (ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var best: Location? = null
        for (p in lm.getProviders(true)) {
            val l: Location? = try { lm.getLastKnownLocation(p) } catch (e: SecurityException) { null }
            if (l != null && (best == null || l.time > best.time)) best = l
        }
        val b = best ?: return null
        val name = try { nameAt(b.latitude, b.longitude) } catch (e: Exception) { "" }
        return Place(if (name.isEmpty()) "My location" else name, "", b.latitude, b.longitude)
    }

    fun setPlace(ctx: Context, name: String, lat: Double, lon: Double) {
        LockStore.setStr(ctx, "wx_place", name)
        LockStore.setStr(ctx, "wx_lat", lat.toString())
        LockStore.setStr(ctx, "wx_lon", lon.toString())
        LockStore.setStr(ctx, "wx_at", "")
    }

    /** Reads the weather now and updates the widgets. Blocking. Empty text when it worked, else the reason. */
    fun refresh(ctx: Context): String {
        if (!enabled(ctx)) return "The weather widget is off"
        if (!hasPlace(ctx)) return "Choose a place first"
        return try {
            val lat = LockStore.str(ctx, "wx_lat", "")
            val lon = LockStore.str(ctx, "wx_lon", "")
            val unit = if (fahrenheit(ctx)) "&temperature_unit=fahrenheit" else ""
            val body = get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&timezone=auto$unit")
            val o = JSONObject(body).getJSONObject("current")
            LockStore.setStr(ctx, "wx_temp", Math.round(o.getDouble("temperature_2m")).toInt().toString())
            LockStore.setInt(ctx, "wx_code", o.getInt("weather_code"))
            LockStore.setBool(ctx, "wx_day", o.optInt("is_day", 1) == 1)
            LockStore.setStr(ctx, "wx_at", System.currentTimeMillis().toString())
            HomeWidgets.pushKinds(ctx, listOf("weather"))
            ""
        } catch (e: Exception) {
            e.message ?: "No answer"
        }
    }
}

// -------------------------------------------------------------------- music

/** Play, back and next for whatever music app is active, through the media keys. Needs no permission. */
object MusicCtl {
    private fun key(ctx: Context, code: Int) {
        val am = ctx.getSystemService(AudioManager::class.java)
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    fun prev(ctx: Context) = key(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    fun playPause(ctx: Context) = key(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    fun next(ctx: Context) = key(ctx, KeyEvent.KEYCODE_MEDIA_NEXT)
}

/**
 * Follows the music app that is playing, for the music widget. It runs inside the notification listener and only while the
 * music widget is on. It reads the title, the artist, the cover and the position of the active media session and nothing else.
 */
object MusicWatcher {
    @Volatile var has = false
    @Volatile var title = ""
    @Volatile var artist = ""
    @Volatile var playing = false
    @Volatile var dur = 0L
    @Volatile var art: Bitmap? = null
    private var pos = 0L
    private var posAt = 0L

    private val main = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private var sessions: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private var ctl: MediaController? = null
    private var cb: MediaController.Callback? = null
    private var tick: Runnable? = null

    /** The position now, counted on from the last report while the song plays. */
    fun position(): Long {
        val p = if (playing) pos + (SystemClock.elapsedRealtime() - posAt) else pos
        return if (dur > 0) p.coerceIn(0L, dur) else p.coerceAtLeast(0L)
    }

    fun start(ctx: Context) {
        val app = ctx.applicationContext
        main.post {
            try {
                stopNow()
                val m = app.getSystemService(MediaSessionManager::class.java)
                manager = m
                val comp = ComponentName(app, CallNameService::class.java)
                val l = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(app, list) }
                sessions = l
                m.addOnActiveSessionsChangedListener(l, comp, main)
                pick(app, m.getActiveSessions(comp))
            } catch (_: Exception) {}
        }
    }

    fun stop() { main.post { stopNow() } }

    private fun stopNow() {
        try { sessions?.let { manager?.removeOnActiveSessionsChangedListener(it) } } catch (_: Exception) {}
        sessions = null
        detach()
        tick?.let { main.removeCallbacks(it) }
        tick = null
        has = false
        art = null
    }

    private fun detach() {
        try { cb?.let { ctl?.unregisterCallback(it) } } catch (_: Exception) {}
        cb = null
        ctl = null
    }

    private fun pick(app: Context, list: List<MediaController>?) {
        val c = list?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list?.firstOrNull()
        detach()
        ctl = c
        if (c == null) {
            has = false
            playing = false
            art = null
            push(app)
            return
        }
        val k = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) { read(c); push(app); schedule(app) }
            override fun onMetadataChanged(metadata: MediaMetadata?) { read(c); push(app) }
            override fun onSessionDestroyed() { has = false; playing = false; push(app) }
        }
        cb = k
        try { c.registerCallback(k, main) } catch (_: Exception) {}
        read(c)
        push(app)
        schedule(app)
    }

    private fun read(c: MediaController) {
        try {
            val md = c.metadata
            val st = c.playbackState
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
            dur = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            playing = st?.state == PlaybackState.STATE_PLAYING
            pos = st?.position ?: 0L
            posAt = SystemClock.elapsedRealtime()
            val raw = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            art = if (raw != null) Bitmap.createScaledBitmap(raw, 180, 180, true) else null
            has = title.isNotEmpty()
        } catch (_: Exception) {}
    }

    /** While a song plays the bar moves, so the widget is drawn again every few seconds. It stops when the music stops. */
    private fun schedule(app: Context) {
        tick?.let { main.removeCallbacks(it) }
        tick = null
        if (!playing) return
        val r = object : Runnable {
            override fun run() {
                if (!playing) return
                push(app)
                main.postDelayed(this, 5000)
            }
        }
        tick = r
        main.postDelayed(r, 5000)
    }

    private fun push(app: Context) {
        try { HomeWidgets.pushKinds(app, listOf("music")) } catch (_: Exception) {}
    }

    fun hasAccess(ctx: Context): Boolean =
        try { NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName) } catch (e: Exception) { false }
}

// --------------------------------------------------------- setup on the page

@Composable
fun WeatherSetupCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(Weather.enabled(ctx)) }
    var place by remember { mutableStateOf(Weather.place(ctx)) }
    var fahr by remember { mutableStateOf(Weather.fahrenheit(ctx)) }
    var q by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Weather.Place>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    fun choose(p: Weather.Place) {
        Weather.setPlace(ctx, p.name, p.lat, p.lon)
        place = p.name
        found = emptyList()
        scope.launch {
            busy = true
            val r = withContext(Dispatchers.IO) { Weather.refresh(ctx) }
            busy = false
            toast(ctx, if (r.isEmpty()) "Weather updated for ${p.name}" else r)
        }
    }

    fun locate() {
        scope.launch {
            busy = true
            val p = withContext(Dispatchers.IO) { try { Weather.fromDevice(ctx) } catch (e: Exception) { null } }
            busy = false
            if (p == null) toast(ctx, "No location yet. Open a map app once, or search for your city.") else choose(p)
        }
    }

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) locate() else toast(ctx, "Location was not allowed. Search for your city instead.")
    }

    Glass {
        SectionTitle("Weather widget", "off until you turn it on")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (on) (if (place.isEmpty()) "On. Choose a place below." else "On for $place") else "Off. No internet is used.",
                color = TextHi, fontSize = 14.sp, modifier = Modifier.weight(1f)
            )
            Switch(
                checked = on,
                onCheckedChange = {
                    on = it
                    LockStore.setBool(ctx, "wx_on", it)
                    if (it && Weather.hasPlace(ctx)) scope.launch(Dispatchers.IO) { Weather.refresh(ctx) }
                    HomeWidgets.pushKinds(ctx, listOf("weather"))
                },
                colors = glassSwitchColors()
            )
        }
        Hint("Weather comes from Open-Meteo and place names from OpenStreetMap, both open source. The internet is used only while this is on.")
        if (on) {
            SubLabel("Place")
            SearchField(q, "City or place") { q = it }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GradButton(if (busy) "Wait" else "Search", GTeal, Icons.Outlined.Search) {
                    if (q.isNotBlank() && !busy) scope.launch {
                        busy = true
                        val r = withContext(Dispatchers.IO) { try { Weather.search(q) } catch (e: Exception) { null } }
                        busy = false
                        if (r == null) toast(ctx, "Could not search. Check the internet.")
                        else if (r.isEmpty()) toast(ctx, "No place found")
                        found = r ?: emptyList()
                    }
                }
                GlassButton(Icons.Outlined.MyLocation, "Use my location") {
                    if (ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) locate()
                    else perm.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }
            found.forEach { p ->
                Column(
                    Modifier.fillMaxWidth().bounceClick { choose(p) }.padding(vertical = 8.dp)
                ) {
                    Text(p.name, color = TextHi, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    if (p.sub.isNotEmpty()) Text(p.sub, color = TextLo, fontSize = 12.sp)
                }
            }
            SubLabel("Temperature")
            Segmented(listOf("Celsius", "Fahrenheit"), if (fahr) 1 else 0) {
                fahr = it == 1
                LockStore.setBool(ctx, "wx_f", fahr)
                scope.launch(Dispatchers.IO) { Weather.refresh(ctx) }
            }
            Spacer(Modifier.height(10.dp))
            GlassButton(Icons.Outlined.Refresh, "Update now") {
                scope.launch {
                    busy = true
                    val r = withContext(Dispatchers.IO) { Weather.refresh(ctx) }
                    busy = false
                    toast(ctx, if (r.isEmpty()) "Weather updated" else r)
                }
            }
        }
    }
}

@Composable
fun MusicSetupCard() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(LockStore.bool(ctx, "mw_on", false)) }
    var access by remember { mutableStateOf(MusicWatcher.hasAccess(ctx)) }
    WhileVisible { while (true) { access = MusicWatcher.hasAccess(ctx); delay(1500) } }
    Glass {
        SectionTitle("Music widget", "off until you turn it on")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (!on) "Off. Nothing is listened to." else if (access) "On. Following your music app." else "On. Allow notification access to see the song.",
                color = TextHi, fontSize = 14.sp, modifier = Modifier.weight(1f)
            )
            Switch(
                checked = on,
                onCheckedChange = {
                    on = it
                    LockStore.setBool(ctx, "mw_on", it)
                    if (it) {
                        CallNames.set(ctx, true)
                        Thread { CallNames.grant(ctx) }.start()
                    } else {
                        MusicWatcher.stop()
                        CallNames.set(ctx, CallNames.wanted(ctx))
                    }
                    HomeWidgets.pushKinds(ctx, listOf("music"))
                },
                colors = glassSwitchColors()
            )
        }
        Hint("Shows the song, the artist, the cover and the position, with play, back and next. It reads only the media player of your music app, nothing else. Play, back and next also work without notification access.")
        if (on && !access) {
            Spacer(Modifier.height(8.dp))
            GradButton("Allow notification access", GTeal, Icons.Outlined.Notifications) {
                try {
                    ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) { toast(ctx, "Open Settings, Notifications, Notification access") }
            }
        }
    }
}
