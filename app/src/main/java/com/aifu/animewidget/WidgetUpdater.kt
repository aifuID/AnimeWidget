package com.aifu.animewidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HudWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pr = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { WidgetUpdater.updateAllNow(context.applicationContext, true) } finally { pr.finish() }
        }
    }
    override fun onEnabled(context: Context) { WidgetUpdater.updateAllAsync(context, true) }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
}

class HudMediaBoxWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAllAsync(context.applicationContext, true)
    }
    override fun onEnabled(context: Context) { WidgetUpdater.updateAllAsync(context, true) }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
}

class AvatarClockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
}

class AvatarOnlyWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
}

class WeatherWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAllAsync(context.applicationContext, true)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, true)
    }
}

class TwsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
}

class MediaWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
}

class MediaBoxVerticalWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAllAsync(context, false)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
}

class MediaBoxWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.updateAllAsync(context.applicationContext, false)
    }
}

object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isMediaEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).getBoolean("show_media", true)

    fun updateAllAsync(ctx: Context, fetchWeather: Boolean = false) {
        val app = ctx.applicationContext
        scope.launch { updateAllNow(app, fetchWeather) }
    }

    suspend fun updateAllNow(ctx: Context, fetchWeather: Boolean) {
        try {
            if (fetchWeather && WeatherFetcher.shouldFetch(ctx)) WeatherFetcher.fetch(ctx)
            TwsBatteryReader.refreshConnection(ctx)
            TwsBatteryReader.tryReadBondedBattery(ctx)
            MediaState.refresh(ctx)
            buildAndUpdate(ctx)
        } catch (_: Exception) {}
    }

    fun updateWaveformOnly(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return
        val wf = WaveformRenderer.render(
            MediaState.progressFraction, MediaState.isPlaying, SystemClock.elapsedRealtime()
        )
        val cur = formatTime(MediaState.positionMs)
        val tot = formatTime(MediaState.durationMs)

        for ((cls, layout) in listOf(
            HudWidgetProvider::class.java to R.layout.widget_anime,
            MediaWidgetProvider::class.java to R.layout.widget_media_only
        )) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids != null && ids.isNotEmpty()) {
                val partial = RemoteViews(ctx.packageName, layout)
                partial.setImageViewBitmap(R.id.waveform, wf)
                try { mgr.partiallyUpdateAppWidget(ids, partial) } catch (_: Exception) {}
            }
        }

                val ringBmp = CircularWaveRingRenderer.render(
            MediaState.progressFraction, MediaState.isPlaying, SystemClock.elapsedRealtime(), 128
        )
        for ((cls, layout) in listOf(
            MediaBoxWidgetProvider::class.java to R.layout.widget_media_box,
            MediaBoxVerticalWidgetProvider::class.java to R.layout.widget_media_box_1x2,
            HudMediaBoxWidgetProvider::class.java to R.layout.widget_hud_media_box
        )) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids != null && ids.isNotEmpty()) {
                val partial = RemoteViews(ctx.packageName, layout)
                partial.setTextViewText(R.id.media_time_current, cur)
                partial.setTextViewText(R.id.media_time_total, tot)
                partial.setImageViewBitmap(R.id.play_wave_ring, ringBmp)
                try { mgr.partiallyUpdateAppWidget(ids, partial) } catch (_: Exception) {}
            }
        }
        }

    private fun applyCustomBg(ctx: Context, v: RemoteViews, wPx: Int = 0, hPx: Int = 0) {
        val bg = if (wPx > 0 && hPx > 0) HudBgManager.getRoundedBitmapForSize(ctx, wPx, hPx)
                 else HudBgManager.getRoundedBitmap(ctx)
        if (bg != null) {
            v.setViewVisibility(R.id.root_wall_bg, View.VISIBLE)
            v.setImageViewBitmap(R.id.root_wall_bg, bg)
            v.setViewVisibility(R.id.root_dim, View.GONE)
            try { v.setViewVisibility(R.id.root_glass, View.GONE) } catch (_: Throwable) {}
        } else {
            v.setViewVisibility(R.id.root_wall_bg, View.GONE)
            v.setViewVisibility(R.id.root_dim, View.GONE)
            try { v.setViewVisibility(R.id.root_glass, View.VISIBLE) } catch (_: Throwable) {}
        }
    }

    private fun dp(ctx: Context, v: Int): Int = (ctx.resources.displayMetrics.density * v).toInt()

    private fun updateWidgets(ctx: Context, provider: Class<*>, layoutId: Int, build: (RemoteViews, Boolean, Int, Int) -> Unit) {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, provider))
        if (ids == null || ids.isEmpty()) return
        for (id in ids) {
            val opts = try { mgr.getAppWidgetOptions(id) } catch (_: Exception) { Bundle() }
            val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            val isLandscape = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val curW = if (isLandscape) maxW else minW
            val curH = if (isLandscape) minH else maxH
            val compact = curH in 1..95
            val d = ctx.resources.displayMetrics.density
        val wDp = if (curW > 0) curW else if (maxW > 0) maxW else if (minW > 0) minW else 160
        val hDp = if (curH > 0) curH else if (maxH > 0) maxH else if (minH > 0) minH else 100
        val padPx = (8 * d).toInt()
        val innerW = ((wDp * d).toInt() - padPx * 2).coerceAtLeast(60)
        val innerH = ((hDp * d).toInt() - padPx * 2).coerceAtLeast(60)
        val ratio = innerW.toFloat() / innerH.toFloat()
        val prefs = ctx.getSharedPreferences("live_widget_size", 0)
        prefs.edit().putFloat("ratio_${provider.simpleName}", ratio).apply()
        if (layoutId == R.layout.widget_hud_media_box || layoutId == R.layout.widget_avatar_clock || layoutId == R.layout.widget_media_box) {
            prefs.edit().putFloat("main_ratio", ratio).apply()
        }
        val v = RemoteViews(ctx.packageName, layoutId)
        build(v, compact, innerW, innerH)
        applyResponsiveScale(v, layoutId, wDp, hDp, isMediaEnabled(ctx))
        mgr.updateAppWidget(id, v)
        }
    }

        private fun updateWidgetsAdaptive(
        ctx: Context,
        provider: Class<*>,
        compactLayout: Int,
        tallLayout: Int,
        build: (RemoteViews, Boolean, Int, Int) -> Unit
    ) {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, provider))
        if (ids == null || ids.isEmpty()) return
        val d = ctx.resources.displayMetrics.density
        val isLandscape = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        for (id in ids) {
            val opts = try { mgr.getAppWidgetOptions(id) } catch (_: Exception) { Bundle() }
            val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            val curW = if (isLandscape) maxW else minW
            val curH = if (isLandscape) minH else maxH
            val wDp = if (curW > 0) curW else if (maxW > 0) maxW else if (minW > 0) minW else 90
            val hDp = if (curH > 0) curH else if (maxH > 0) maxH else if (minH > 0) minH else 90
            val isTall = hDp >= 105 && hDp >= (wDp * 1.15f)
            val padPx = (8 * d).toInt()
            val innerW = ((wDp * d).toInt() - padPx * 2).coerceAtLeast(60)
            val innerH = ((hDp * d).toInt() - padPx * 2).coerceAtLeast(60)
            val layoutId = if (isTall) tallLayout else compactLayout
            val v = RemoteViews(ctx.packageName, layoutId)
            build(v, isTall, innerW, innerH)
            applyResponsiveScale(v, layoutId, wDp, hDp, isMediaEnabled(ctx))
            mgr.updateAppWidget(id, v)
        }
    }

    private fun buildAndUpdate(ctx: Context) {
        buildFull(ctx)
        buildHudMediaBox(ctx)
        buildAvatarClock(ctx)
        buildAvatarOnly(ctx)
        buildWeatherOnly(ctx)
        buildTwsOnly(ctx)
        buildMediaOnly(ctx)
        buildMediaBox(ctx)
        buildMediaBoxVertical(ctx)
    }

    private fun buildFull(ctx: Context) {
        val showMedia = isMediaEnabled(ctx)
        val fallbackBg = HudBgManager.getRoundedBitmap(ctx)
        val w = WeatherFetcher.get(ctx)
        val tws = TwsBatteryReader.get(ctx)

        updateWidgets(ctx, HudWidgetProvider::class.java, R.layout.widget_anime) { v, compact, wPx, hPx ->
            val sizedBg = if (wPx > 0 && hPx > 0) HudBgManager.getRoundedBitmapForSize(ctx, wPx, hPx) else null
            val rootBg = sizedBg ?: fallbackBg
            if (showMedia) {
                v.setInt(R.id.widget_root, "setBackgroundColor", Color.TRANSPARENT)
                v.setViewPadding(R.id.content_wrap, dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6))
                v.setViewPadding(R.id.top_panel, 0, 0, 0, 0)
                v.setInt(R.id.top_panel, "setBackgroundResource", R.drawable.bg_subpanel_glass)
                v.setInt(R.id.top_row, "setBackgroundColor", Color.TRANSPARENT)
                v.setViewVisibility(R.id.compact_wall_bg, View.GONE)
                v.setViewVisibility(R.id.compact_dim, View.GONE)
                v.setViewVisibility(R.id.root_dim, View.GONE)
                if (rootBg != null) {
                    v.setViewVisibility(R.id.root_glass, View.GONE)
                    v.setViewVisibility(R.id.root_wall_bg, View.VISIBLE)
                    v.setImageViewBitmap(R.id.root_wall_bg, rootBg)
                } else {
                    v.setViewVisibility(R.id.root_glass, View.VISIBLE)
                    v.setViewVisibility(R.id.root_wall_bg, View.GONE)
                }
            } else {
                v.setInt(R.id.widget_root, "setBackgroundColor", Color.TRANSPARENT)
                v.setViewPadding(R.id.content_wrap, 0, 0, 0, 0)
                v.setViewVisibility(R.id.root_glass, View.GONE)
                v.setViewVisibility(R.id.root_wall_bg, View.GONE)
                v.setViewVisibility(R.id.root_dim, View.GONE)
                v.setViewVisibility(R.id.compact_dim, View.GONE)
                v.setInt(R.id.top_row, "setBackgroundColor", Color.TRANSPARENT)
                if (rootBg != null) {
                    v.setInt(R.id.top_panel, "setBackgroundColor", Color.TRANSPARENT)
                    v.setViewVisibility(R.id.compact_wall_bg, View.VISIBLE)
                    v.setImageViewBitmap(R.id.compact_wall_bg, (if (wPx > 0) HudBgManager.getRoundedBitmapForSize(ctx, wPx, hPx) ?: rootBg else rootBg))
                } else {
                    v.setInt(R.id.top_panel, "setBackgroundResource", R.drawable.bg_widget_glass)
                    v.setViewVisibility(R.id.compact_wall_bg, View.GONE)
                }
            }

            v.setImageViewBitmap(R.id.avatar, renderAvatarProfile(ctx, AvatarProfileStore.PROFILE_HUD))
            v.setTextViewText(R.id.date, SimpleDateFormat("EEE, d MMM", LangManager.locale(ctx)).format(Date()))
            populateWeather(ctx, v, w, compactWind = (wPx / ctx.resources.displayMetrics.density) < 380f)
            populateTws(ctx, v, tws)
            setSyncStatus(ctx, v, w)

            val openMain = activityPi(ctx, 1)
            v.setOnClickPendingIntent(R.id.avatar, openMain)
            v.setOnClickPendingIntent(R.id.weather_card, broadcastPi(ctx, "com.aifu.animewidget.REFRESH_WEATHER", 9))

            if (!showMedia) {
                v.setViewVisibility(R.id.media_card, View.GONE)
            } else {
                v.setViewVisibility(R.id.media_card, View.VISIBLE)
                populateMedia(ctx, v, 10, compact)
            }
        }
    }

    private fun buildHudMediaBox(ctx: Context) {
        val w = WeatherFetcher.get(ctx)
        val tws = TwsBatteryReader.get(ctx)
        updateWidgets(ctx, HudMediaBoxWidgetProvider::class.java, R.layout.widget_hud_media_box) { v, compact, wPx, hPx ->
            applyCustomBg(ctx, v, wPx, hPx)
            populateQsMediaBox(ctx, v, 90, showWaveRing = true)
            v.setTextViewText(R.id.date, SimpleDateFormat("EEEE, d MMM yyyy", LangManager.locale(ctx)).format(Date()))
            populateWeather(ctx, v, w, compactWind = (wPx / ctx.resources.displayMetrics.density) < 380f)
            populateTws(ctx, v, tws)
            setSyncStatus(ctx, v, w)
            v.setOnClickPendingIntent(R.id.weather_card, broadcastPi(ctx, "com.aifu.animewidget.REFRESH_WEATHER", 99))
        }
    }

    private fun buildAvatarClock(ctx: Context) {
        val w = WeatherFetcher.get(ctx)
        updateWidgets(ctx, AvatarClockWidgetProvider::class.java, R.layout.widget_avatar_clock) { v, compact, wPx, hPx ->
            applyCustomBg(ctx, v, wPx, hPx)
            v.setImageViewBitmap(R.id.avatar, renderAvatarProfile(ctx, AvatarProfileStore.PROFILE_HUD))
            v.setTextViewText(R.id.date, SimpleDateFormat("EEEE, d MMM yyyy", LangManager.locale(ctx)).format(Date()))
            setSyncStatus(ctx, v, w)
            v.setOnClickPendingIntent(R.id.avatar, activityPi(ctx, 31))
            v.setOnClickPendingIntent(R.id.synced_label, activityPi(ctx, 32))
        }
    }

    private fun buildAvatarOnly(ctx: Context) {
        updateWidgets(ctx, AvatarOnlyWidgetProvider::class.java, R.layout.widget_avatar_only) { v, compact, wPx, hPx ->
            applyCustomBg(ctx, v, wPx, hPx)
            v.setImageViewBitmap(R.id.avatar, renderAvatarProfile(ctx, AvatarProfileStore.PROFILE_HUD))
            v.setOnClickPendingIntent(R.id.avatar, activityPi(ctx, 41))
        }
    }

    private fun buildWeatherOnly(ctx: Context) {
        val w = WeatherFetcher.get(ctx)
        updateWidgetsAdaptive(
            ctx, WeatherWidgetProvider::class.java,
            R.layout.widget_weather_only, R.layout.widget_weather_only_1x2
        ) { v, _, wPx, hPx ->
            applyCustomBg(ctx, v, wPx, hPx)
            populateWeather(ctx, v, w)
            v.setOnClickPendingIntent(R.id.weather_card, broadcastPi(ctx, "com.aifu.animewidget.REFRESH_WEATHER", 51))
        }
    }

    private fun buildTwsOnly(ctx: Context) {
        val tws = TwsBatteryReader.get(ctx)
        updateWidgetsAdaptive(
            ctx, TwsWidgetProvider::class.java,
            R.layout.widget_tws_only, R.layout.widget_tws_only_1x2
        ) { v, _, wPx, hPx ->
            applyCustomBg(ctx, v, wPx, hPx)
            populateTws(ctx, v, tws)
            v.setOnClickPendingIntent(R.id.tws_card, activityPi(ctx, 55))
        }
    }

    private fun buildMediaOnly(ctx: Context) {
        updateWidgets(ctx, MediaWidgetProvider::class.java, R.layout.widget_media_only) { v, compact, wPx, hPx ->
            applyCustomBg(ctx, v, wPx, hPx)
            populateMedia(ctx, v, 60, compact)
        }
    }

    private fun buildMediaBox(ctx: Context) {
        updateWidgets(ctx, MediaBoxWidgetProvider::class.java, R.layout.widget_media_box) { v, _, wPx, hPx ->
            applyCustomBg(ctx, v, wPx, hPx)
            populateQsMediaBox(ctx, v, 80, showWaveRing = true, standalone24 = true)
        }
    }

    private fun buildMediaBoxVertical(ctx: Context) {
        updateWidgets(ctx, MediaBoxVerticalWidgetProvider::class.java, R.layout.widget_media_box_1x2) { v, _, wPx, hPx ->
            applyCustomBg(ctx, v, wPx, hPx)
            populateQsMediaBox(ctx, v, 85, showWaveRing = true, standalone24 = true)
        }
    }

    private fun populateQsMediaBox(ctx: Context, v: RemoteViews, baseCode: Int, showWaveRing: Boolean = false, standalone24: Boolean = false) {
        val hasMedia = MediaState.controller != null && MediaState.metadata != null
        v.setTextViewText(R.id.track_title, if (hasMedia) MediaState.title else LangManager.t(ctx, "no_media"))
        v.setTextViewText(R.id.track_artist, if (hasMedia) MediaState.artist else LangManager.t(ctx, "open_music"))

        val tws = TwsBatteryReader.get(ctx)
        v.setImageViewResource(R.id.chip_output, if (tws.connected) R.drawable.ic_earbuds else R.drawable.ic_phone)
        v.setInt(R.id.chip_output, "setColorFilter", Color.WHITE)

        if (hasMedia && MediaState.isPlaying) {
            v.setInt(R.id.qs_media_box, "setBackgroundResource", if (standalone24) R.drawable.bg_media_glass_24 else R.drawable.bg_media_glass)
            v.setInt(R.id.media_overlay, "setBackgroundResource", R.drawable.bg_media_scrim)
            v.setViewVisibility(R.id.media_art, View.VISIBLE)
            v.setImageViewBitmap(R.id.media_art, MediaState.scaledArtwork(ctx))
        } else {
            v.setInt(R.id.qs_media_box, "setBackgroundResource", if (standalone24) R.drawable.bg_media_idle_glass_24 else R.drawable.bg_media_idle_glass)
            v.setInt(R.id.media_overlay, "setBackgroundResource", R.drawable.bg_media_scrim_idle)
            v.setViewVisibility(R.id.media_art, View.GONE)
        }

        val playRes = if (MediaState.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        v.setImageViewResource(R.id.play_btn, playRes)
        if (showWaveRing) {
            v.setImageViewBitmap(
                R.id.play_wave_ring,
                CircularWaveRingRenderer.render(MediaState.progressFraction, MediaState.isPlaying, SystemClock.elapsedRealtime(), 128)
            )
            v.setOnClickPendingIntent(R.id.play_wave_ring, broadcastPi(ctx, "com.aifu.animewidget.TOGGLE", baseCode + 1))
        }
        v.setInt(R.id.play_btn, "setColorFilter", Color.WHITE)
        v.setInt(R.id.btn_prev, "setColorFilter", Color.WHITE)
        v.setInt(R.id.btn_next, "setColorFilter", Color.WHITE)

        val pos = MediaState.positionMs
        val dur = MediaState.durationMs
        v.setTextViewText(R.id.media_time_current, formatTime(pos))
        v.setTextViewText(R.id.media_time_total, formatTime(dur))

        val openMain = activityPi(ctx, baseCode + 9)
        v.setOnClickPendingIntent(R.id.chip_output, openMain)
        v.setOnClickPendingIntent(R.id.play_btn, broadcastPi(ctx, "com.aifu.animewidget.TOGGLE", baseCode + 1))
        v.setOnClickPendingIntent(R.id.btn_prev, broadcastPi(ctx, "com.aifu.animewidget.PREV", baseCode + 2))
        v.setOnClickPendingIntent(R.id.btn_next, broadcastPi(ctx, "com.aifu.animewidget.NEXT", baseCode + 3))
        // Sengaja TIDAK ada seek_open_area / scrub gesture
        v.setOnClickPendingIntent(R.id.qs_media_box, broadcastPi(ctx, "com.aifu.animewidget.OPEN_MEDIA", baseCode + 5))
    }

    private fun populateWeather(ctx: Context, v: RemoteViews, w: WeatherFetcher.Weather, compactWind: Boolean = false) {
        v.setImageViewResource(R.id.weather_icon, WeatherIcons.resForCode(w.code))
        v.setTextViewText(R.id.weather_temp, if (w.updated == 0L) "--°" else "${w.temp}°")
        v.setTextViewText(R.id.weather_range, if (w.updated == 0L) "--° --°" else "${w.rangeMin}° ${w.rangeMax}°")
        v.setTextViewText(R.id.weather_desc, if (w.updated == 0L) LangManager.t(ctx, "w_loading") else LangManager.weatherDesc(ctx, w.code))
        v.setTextViewText(R.id.weather_loc, w.loc)
        v.setTextViewText(R.id.weather_hum, if (w.updated == 0L) "--%" else "${w.humidity}%")
        v.setTextViewText(R.id.weather_wind, if (w.updated == 0L) (if (compactWind) "--k/h" else "-- km/h") else (if (compactWind) "${w.wind}k/h" else "${w.wind} km/h"))
    }

    private fun populateTws(ctx: Context, v: RemoteViews, tws: TwsBatteryReader.Tws) {
        if (tws.connected && (tws.l > 0 || tws.r > 0)) {
            v.setTextViewText(R.id.tws_on, LangManager.t(ctx, "tws_on"))
            v.setTextColor(R.id.tws_on, Color.parseColor("#6DD58C"))
            v.setProgressBar(R.id.tws_l_bar, 100, tws.l.coerceIn(0, 100), false)
            v.setProgressBar(R.id.tws_r_bar, 100, tws.r.coerceIn(0, 100), false)
            v.setTextViewText(R.id.tws_l_text, "L ${tws.l}%")
            v.setTextViewText(R.id.tws_r_text, "R ${tws.r}%")
            v.setTextViewText(R.id.tws_footer, tws.name.take(20) + " • AAC")
        } else {
            v.setTextViewText(R.id.tws_on, LangManager.t(ctx, "tws_off"))
            v.setTextColor(R.id.tws_on, Color.parseColor("#CCFFFFFF"))
            v.setProgressBar(R.id.tws_l_bar, 100, 0, false)
            v.setProgressBar(R.id.tws_r_bar, 100, 0, false)
            v.setTextViewText(R.id.tws_l_text, "L --%")
            v.setTextViewText(R.id.tws_r_text, "R --%")
            v.setTextViewText(R.id.tws_footer, LangManager.t(ctx, "tws_disconnected"))
        }
    }

    private fun setSyncStatus(ctx: Context, v: RemoteViews, w: WeatherFetcher.Weather) {
        val wUpdated = w.updated
        if (wUpdated > 0L) {
            val tStr = SimpleDateFormat("HH:mm", LangManager.locale(ctx)).format(Date(wUpdated))
            val ageMin = (System.currentTimeMillis() - wUpdated) / 60000L
            if (MediaState.isPlaying) {
                v.setTextViewText(R.id.synced_label, LangManager.t(ctx, "playing", MediaState.artist.take(18)))
                v.setTextColor(R.id.sync_dot, Color.parseColor("#6DD58C"))
            } else {
                v.setTextViewText(R.id.synced_label, LangManager.t(ctx, "sync_time", tStr))
                v.setTextColor(R.id.sync_dot, Color.parseColor(if (ageMin <= 15) "#6DD58C" else "#FFD54F"))
            }
        } else {
            v.setTextViewText(R.id.synced_label, LangManager.t(ctx, "waiting_sync"))
            v.setTextColor(R.id.sync_dot, Color.parseColor("#FFB4AB"))
        }
    }

    private fun populateMedia(ctx: Context, v: RemoteViews, baseCode: Int, compact: Boolean) {
        val hasMedia = MediaState.controller != null && MediaState.metadata != null
        v.setTextViewText(R.id.track_title, if (hasMedia) MediaState.title else LangManager.t(ctx, "no_media"))
        v.setTextViewText(R.id.track_artist, if (hasMedia) MediaState.artist else LangManager.t(ctx, "open_music"))
        v.setTextViewText(R.id.chip_output_text, LangManager.t(ctx, "phone_this"))

        v.setViewVisibility(R.id.waveform, View.VISIBLE)
        if (compact) {
            v.setViewVisibility(R.id.track_artist, View.GONE)
            v.setTextViewTextSize(R.id.track_title, TypedValue.COMPLEX_UNIT_SP, 13f)
        } else {
            v.setViewVisibility(R.id.track_artist, View.VISIBLE)
            v.setTextViewTextSize(R.id.track_title, TypedValue.COMPLEX_UNIT_SP, 15f)
        }

        if (hasMedia && MediaState.isPlaying) {
            v.setInt(R.id.media_card, "setBackgroundResource", R.drawable.bg_media_glass)
            v.setInt(R.id.media_overlay, "setBackgroundResource", R.drawable.bg_media_scrim)
            v.setViewVisibility(R.id.media_art, View.VISIBLE)
            v.setImageViewBitmap(R.id.media_art, MediaState.scaledArtwork(ctx))
        } else {
            v.setInt(R.id.media_card, "setBackgroundResource", R.drawable.bg_media_idle_glass)
            v.setInt(R.id.media_overlay, "setBackgroundResource", R.drawable.bg_media_scrim_idle)
            v.setViewVisibility(R.id.media_art, View.GONE)
        }

        val playRes = if (MediaState.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        v.setImageViewResource(R.id.play_btn, playRes)
        v.setInt(R.id.play_btn, "setColorFilter", Color.parseColor("#0B1D38"))
        v.setImageViewResource(R.id.mini_play, playRes)
        v.setInt(R.id.mini_play, "setColorFilter", Color.WHITE)

        val sp = ctx.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val liked = sp.getBoolean("liked", false)
        v.setImageViewResource(R.id.btn_like, R.drawable.ic_thumb)
        v.setInt(R.id.btn_like, "setColorFilter", if (liked) Color.parseColor("#FFB4AB") else Color.WHITE)
        val shuffle = sp.getBoolean("shuffle", false)
        v.setInt(R.id.btn_shuffle, "setColorFilter", if (shuffle) Color.parseColor("#D6E3FF") else Color.WHITE)
        v.setInt(R.id.btn_prev, "setColorFilter", Color.WHITE)
        v.setInt(R.id.btn_next, "setColorFilter", Color.WHITE)

        v.setImageViewBitmap(R.id.waveform,
            WaveformRenderer.render(MediaState.progressFraction, MediaState.isPlaying, SystemClock.elapsedRealtime()))

        v.setOnClickPendingIntent(R.id.chip_output, activityPi(ctx, baseCode))
        v.setOnClickPendingIntent(R.id.play_btn, broadcastPi(ctx, "com.aifu.animewidget.TOGGLE", baseCode + 1))
        v.setOnClickPendingIntent(R.id.mini_play, broadcastPi(ctx, "com.aifu.animewidget.TOGGLE", baseCode + 2))
        v.setOnClickPendingIntent(R.id.btn_prev, broadcastPi(ctx, "com.aifu.animewidget.PREV", baseCode + 3))
        v.setOnClickPendingIntent(R.id.btn_next, broadcastPi(ctx, "com.aifu.animewidget.NEXT", baseCode + 4))
        v.setOnClickPendingIntent(R.id.btn_like, broadcastPi(ctx, "com.aifu.animewidget.LIKE", baseCode + 5))
        v.setOnClickPendingIntent(R.id.btn_shuffle, broadcastPi(ctx, "com.aifu.animewidget.SHUFFLE", baseCode + 6))
        v.setOnClickPendingIntent(R.id.media_art, broadcastPi(ctx, "com.aifu.animewidget.OPEN_MEDIA", baseCode + 8))
        // Sengaja TIDAK set OPEN_SEEK / wave_zone scrub
    }

    private fun applyResponsiveScale(v: RemoteViews, layoutId: Int, wDp: Int, hDp: Int, showMedia: Boolean = true) {
        val unit = TypedValue.COMPLEX_UNIT_DIP
        fun setDpText(id: Int, dpVal: Float) {
            try { v.setTextViewTextSize(id, unit, dpVal) } catch (_: Throwable) {}
        }

        when (layoutId) {
            R.layout.widget_anime -> {
                val innerW = (wDp - 32).coerceAtLeast(220)
                val leftColW = innerW * (2.25f / 4.25f)
                val estTopH = if (showMedia) ((hDp - 33f) * 0.475f).coerceAtLeast(70f) else (hDp - 28f).coerceAtLeast(70f)
                val avatarDp = minOf(leftColW * 0.34f, estTopH * 0.62f).coerceIn(48f, 64f)
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    try {
                        v.setViewLayoutWidth(R.id.avatar, avatarDp, unit)
                        v.setViewLayoutHeight(R.id.avatar, avatarDp, unit)
                    } catch (_: Throwable) {}
                }
                val clockColW = (leftColW - avatarDp - 10f).coerceAtLeast(68f)
                setDpText(R.id.clock, (clockColW * 0.215f).coerceIn(17.5f, 27f))
                setDpText(R.id.date, (clockColW * 0.082f).coerceIn(7.2f, 10f))
                setDpText(R.id.sync_dot, (clockColW * 0.068f).coerceIn(6f, 8f))
                setDpText(R.id.synced_label, (clockColW * 0.075f).coerceIn(6.8f, 9f))

                val subColW = innerW * (1.0f / 4.25f)
                setDpText(R.id.weather_temp, (subColW * 0.175f).coerceIn(13f, 18f))
                setDpText(R.id.weather_range, (subColW * 0.082f).coerceIn(6.5f, 8.5f))
                setDpText(R.id.weather_desc, (subColW * 0.092f).coerceIn(7f, 9.5f))
                setDpText(R.id.weather_loc, (subColW * 0.086f).coerceIn(6.8f, 9f))
                setDpText(R.id.weather_hum, (subColW * 0.084f).coerceIn(6.2f, 8.2f))
                setDpText(R.id.weather_wind, (subColW * 0.080f).coerceIn(6.0f, 8.0f))

                setDpText(R.id.tws_on, (subColW * 0.085f).coerceIn(6.5f, 8.8f))
                setDpText(R.id.tws_l_text, (subColW * 0.095f).coerceIn(7.2f, 9.8f))
                setDpText(R.id.tws_r_text, (subColW * 0.095f).coerceIn(7.2f, 9.8f))
                setDpText(R.id.tws_footer, (subColW * 0.088f).coerceIn(6.8f, 9.2f))

                setDpText(R.id.chip_output_text, (innerW * 0.024f).coerceIn(7.5f, 9.5f))
                setDpText(R.id.track_title, (innerW * 0.042f).coerceIn(12.5f, 15.5f))
                setDpText(R.id.track_artist, (innerW * 0.027f).coerceIn(8.5f, 10.5f))
            }

            R.layout.widget_hud_media_box -> {
                val innerW = (wDp - 28).coerceAtLeast(220)
                val mediaW = (innerW * 0.275f).coerceIn(82f, 110f)
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    try { v.setViewLayoutWidth(R.id.qs_media_box, mediaW, unit) } catch (_: Throwable) {}
                }
                val remW = (innerW - mediaW - 12f).coerceAtLeast(140f)
                val clockW = remW * (1.2f / 3.55f)
                val weatherW = remW * (1.3f / 3.55f)
                val twsW = remW * (1.05f / 3.55f)

                setDpText(R.id.track_title, (mediaW * 0.092f).coerceIn(8f, 10.5f))
                setDpText(R.id.track_artist, (mediaW * 0.074f).coerceIn(6.8f, 8.5f))
                setDpText(R.id.media_time_current, (mediaW * 0.076f).coerceIn(6.8f, 8.5f))
                setDpText(R.id.media_time_total, (mediaW * 0.076f).coerceIn(6.8f, 8.5f))

                setDpText(R.id.clock, (clockW * 0.29f).coerceIn(21f, 32f))
                setDpText(R.id.date, (clockW * 0.095f).coerceIn(7.2f, 10f))
                setDpText(R.id.sync_dot, (clockW * 0.08f).coerceIn(6.2f, 8.5f))
                setDpText(R.id.synced_label, (clockW * 0.088f).coerceIn(6.8f, 9f))

                setDpText(R.id.weather_temp, (weatherW * 0.165f).coerceIn(13f, 17.5f))
                setDpText(R.id.weather_range, (weatherW * 0.082f).coerceIn(6.5f, 8.5f))
                setDpText(R.id.weather_desc, (weatherW * 0.088f).coerceIn(7f, 9.2f))
                setDpText(R.id.weather_loc, (weatherW * 0.082f).coerceIn(6.8f, 8.8f))
                setDpText(R.id.weather_hum, (weatherW * 0.076f).coerceIn(6.2f, 8.2f))
                setDpText(R.id.weather_wind, (weatherW * 0.074f).coerceIn(6.0f, 8.0f))

                setDpText(R.id.tws_on, (twsW * 0.092f).coerceIn(6.5f, 8.8f))
                setDpText(R.id.tws_l_text, (twsW * 0.105f).coerceIn(7.2f, 10f))
                setDpText(R.id.tws_r_text, (twsW * 0.105f).coerceIn(7.2f, 10f))
                setDpText(R.id.tws_footer, (twsW * 0.095f).coerceIn(7f, 9.5f))
            }

            R.layout.widget_weather_only_1x2 -> {
                val innerW = (wDp - 28).coerceAtLeast(56)
                val innerH = (hDp - 28).coerceAtLeast(110)
                val minDim = minOf(innerW.toFloat(), innerH * 0.55f)
                setDpText(R.id.weather_temp, (minDim * 0.25f).coerceIn(15f, 22f))
                setDpText(R.id.weather_range, (innerW * 0.105f).coerceIn(7f, 9f))
                setDpText(R.id.weather_desc, (innerW * 0.115f).coerceIn(7.5f, 9.8f))
                setDpText(R.id.weather_loc, (innerW * 0.10f).coerceIn(6.8f, 8.5f))
                setDpText(R.id.weather_hum, (innerW * 0.105f).coerceIn(7f, 9f))
                setDpText(R.id.weather_wind, (innerW * 0.10f).coerceIn(6.8f, 8.8f))
            }

            R.layout.widget_tws_only_1x2 -> {
                val innerW = (wDp - 32).coerceAtLeast(54)
                val innerH = (hDp - 32).coerceAtLeast(110)
                val s = minOf(innerW.toFloat(), innerH * 0.52f)
                setDpText(R.id.tws_on, (s * 0.115f).coerceIn(7f, 9.5f))
                setDpText(R.id.tws_l_text, (s * 0.135f).coerceIn(8.2f, 11.5f))
                setDpText(R.id.tws_r_text, (s * 0.135f).coerceIn(8.2f, 11.5f))
                setDpText(R.id.tws_footer, (s * 0.118f).coerceIn(7.2f, 10f))
            }

            R.layout.widget_avatar_clock -> {
                val innerW = (wDp - 28).coerceAtLeast(150)
                val clockW = innerW * 0.58f
                setDpText(R.id.clock, (clockW * 0.23f).coerceIn(19f, 28f))
                setDpText(R.id.date, (clockW * 0.082f).coerceIn(7.2f, 10f))
                setDpText(R.id.sync_dot, (clockW * 0.07f).coerceIn(6f, 8f))
                setDpText(R.id.synced_label, (clockW * 0.075f).coerceIn(6.8f, 9f))
            }

            R.layout.widget_weather_only -> {
                val innerW = (wDp - 26).coerceAtLeast(120)
                setDpText(R.id.weather_temp, (innerW * 0.11f).coerceIn(12.5f, 16.5f))
                setDpText(R.id.weather_desc, (innerW * 0.068f).coerceIn(7.5f, 9.8f))
                setDpText(R.id.weather_hum, (innerW * 0.065f).coerceIn(7f, 9f))
                setDpText(R.id.weather_wind, (innerW * 0.065f).coerceIn(7f, 9f))
            }

            R.layout.widget_tws_only -> {
                val innerW = (wDp - 26).coerceAtLeast(120)
                setDpText(R.id.tws_on, (innerW * 0.062f).coerceIn(6.8f, 8.8f))
                setDpText(R.id.tws_l_text, (innerW * 0.068f).coerceIn(7.5f, 9.8f))
                setDpText(R.id.tws_r_text, (innerW * 0.068f).coerceIn(7.5f, 9.8f))
                setDpText(R.id.tws_footer, (innerW * 0.065f).coerceIn(7.2f, 9.2f))
            }

            R.layout.widget_media_box -> {
                val innerW = (wDp - 34).coerceAtLeast(120)
                setDpText(R.id.track_title, (innerW * 0.085f).coerceIn(10f, 13f))
                setDpText(R.id.track_artist, (innerW * 0.068f).coerceIn(8f, 10f))
                setDpText(R.id.media_time_current, (innerW * 0.06f).coerceIn(7f, 8.8f))
                setDpText(R.id.media_time_total, (innerW * 0.06f).coerceIn(7f, 8.8f))
            }

            R.layout.widget_media_box_1x2 -> {
                val innerW = (wDp - 28).coerceAtLeast(56)
                setDpText(R.id.track_title, (innerW * 0.135f).coerceIn(8.5f, 11.5f))
                setDpText(R.id.track_artist, (innerW * 0.105f).coerceIn(7f, 8.8f))
                setDpText(R.id.media_time_current, (innerW * 0.095f).coerceIn(6.5f, 8.2f))
                setDpText(R.id.media_time_total, (innerW * 0.095f).coerceIn(6.5f, 8.2f))
            }
        }
    }

    private fun formatTime(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSec = ms / 1000L
        val m = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", m, sec)
    }

    private fun activityPi(ctx: Context, req: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun broadcastPi(ctx: Context, action: String, req: Int): PendingIntent {
        val i = Intent(ctx, MediaControlReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

private fun renderAvatarProfile(ctx: android.content.Context, profile: String): android.graphics.Bitmap? {
    return try {
        AvatarProfileStore.renderAvatar(ctx, profile, 512, 512, 512f * 0.18f)
    } catch (_: Throwable) {
        null
    }
}
