package com.aifu.animewidget

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object MediaState {
    var controller: MediaController? = null
    var metadata: MediaMetadata? = null
    var playback: PlaybackState? = null
    var albumArt: Bitmap? = null
    private var cachedKey: String? = null
    private var cachedScaled: Bitmap? = null
    private var syncPos: Long = 0L
    private var syncTime: Long = 0L
    private var syncPlaying: Boolean = false
    private var syncSpeed: Float = 1f

    val isPlaying: Boolean get() = playback?.state == PlaybackState.STATE_PLAYING
    val title: String get() = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "Tidak ada media"
    val artist: String get() = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "Buka aplikasi musik"
    val durationMs: Long
        get() = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    val positionMs: Long
        get() {
            var pos = syncPos
            if (syncPlaying && syncTime > 0L) {
                val elapsed = SystemClock.elapsedRealtime() - syncTime
                pos += (elapsed * syncSpeed).toLong()
            }
            val dur = durationMs
            if (dur > 0L) pos = pos.coerceIn(0L, dur)
            return pos.coerceAtLeast(0L)
        }
    val progressFraction: Float
        get() {
            val dur = durationMs
            if (dur <= 0L) return 0f
            return (positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        }

    fun refresh(ctx: Context) {
        val mgr = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        if (mgr == null) { clear(); return }
        val comp = ComponentName(ctx, MediaNotificationListenerService::class.java)
        val sessions = try { mgr.getActiveSessions(comp) } catch (_: Exception) { emptyList() }
        val chosen = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
        controller = chosen
        metadata = chosen?.metadata
        playback = chosen?.playbackState
        albumArt = try {
            metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        } catch (_: Exception) { null }
        val pb = playback
        if (pb != null) {
            syncPos = pb.position
            syncTime = SystemClock.elapsedRealtime()
            syncPlaying = pb.state == PlaybackState.STATE_PLAYING
            val sp = pb.playbackSpeed
            syncSpeed = if (sp > 0f) sp else 1f
        } else {
            syncPos = 0L; syncTime = 0L; syncPlaying = false; syncSpeed = 1f
        }
    }

    fun clear() {
        controller = null; metadata = null; playback = null; albumArt = null
        syncPos = 0L; syncTime = 0L; syncPlaying = false; syncSpeed = 1f
    }

    fun scaledArtwork(ctx: Context): Bitmap {
        val key = title + "|" + artist + "|" + (albumArt?.hashCode() ?: 0)
        if (key == cachedKey && cachedScaled != null) return cachedScaled!!
        val b = if (albumArt != null) BitmapUtils.centerCrop(albumArt!!, 800, 320) else ArtworkRenderer.getDefault(ctx)
        cachedKey = key; cachedScaled = b
        return b
    }
}

class MediaNotificationListenerService : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private var current: MediaController? = null
    private var waveRunning = false

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) { onMediaChanged() }
        override fun onMetadataChanged(metadata: MediaMetadata?) { onMediaChanged() }
        override fun onSessionDestroyed() { onMediaChanged() }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers -> attach(controllers) }

    private val waveRunnable = object : Runnable {
        override fun run() {
            if (!MediaState.isPlaying) { waveRunning = false; return }
            WidgetUpdater.updateWaveformOnly(applicationContext)
            handler.postDelayed(this, 400)
        }
    }

    private val twsPollRunnable = object : Runnable {
        override fun run() {
            TwsBatteryReader.refreshConnection(applicationContext)
            if (TwsBatteryReader.tryReadBondedBattery(applicationContext)) {
                WidgetUpdater.updateAllAsync(applicationContext, false)
            }
            handler.postDelayed(this, 15000)
        }
    }

    private val weatherPollRunnable = object : Runnable {
        override fun run() {
            CoroutineScope(Dispatchers.IO).launch {
                if (WeatherFetcher.fetch(applicationContext, true)) {
                    WidgetUpdater.updateAllAsync(applicationContext, false)
                }
            }
            handler.postDelayed(this, 10 * 60 * 1000)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val comp = ComponentName(this, MediaNotificationListenerService::class.java)
            mgr.addOnActiveSessionsChangedListener(sessionsListener, comp)
            attach(try { mgr.getActiveSessions(comp) } catch (_: Exception) { emptyList() })
        } catch (_: Exception) {}
        TwsBatteryReader.refreshConnection(this)
        TwsBatteryReader.tryReadBondedBattery(this)
        handler.removeCallbacks(twsPollRunnable)
        handler.postDelayed(twsPollRunnable, 15000)
        handler.removeCallbacks(weatherPollRunnable)
        handler.postDelayed(weatherPollRunnable, 10 * 60 * 1000)
        WidgetUpdater.updateAllAsync(this, false)
    }

    override fun onListenerDisconnected() {
        try {
            val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            mgr.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {}
        detach()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        detach()
        handler.removeCallbacks(twsPollRunnable)
        handler.removeCallbacks(weatherPollRunnable)
        super.onDestroy()
    }

    private fun attach(controllers: List<MediaController>?) {
        current?.unregisterCallback(callback)
        val chosen = controllers?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: controllers?.firstOrNull()
        current = chosen
        chosen?.registerCallback(callback)
        MediaState.refresh(this)
        WidgetUpdater.updateAllAsync(this, false)
        updateWaveLoop()
    }

    private fun detach() {
        current?.unregisterCallback(callback); current = null
        waveRunning = false; handler.removeCallbacks(waveRunnable)
    }

    private fun onMediaChanged() {
        MediaState.refresh(this)
        WidgetUpdater.updateAllAsync(this, false)
        updateWaveLoop()
    }

    private fun updateWaveLoop() {
        if (MediaState.isPlaying) {
            if (!waveRunning) { waveRunning = true; handler.post(waveRunnable) }
        } else {
            waveRunning = false; handler.removeCallbacks(waveRunnable)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (TwsBatteryReader.onNotification(this, sbn)) WidgetUpdater.updateAllAsync(this, false)
    }
}

class MediaControlReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val c = ctx.applicationContext
        MediaState.refresh(c)
        val ctrl = MediaState.controller
        when (intent.action) {
            "com.aifu.animewidget.TOGGLE" -> {
                if (ctrl != null) {
                    if (MediaState.isPlaying) ctrl.transportControls.pause() else ctrl.transportControls.play()
                }
            }
            "com.aifu.animewidget.PREV" -> ctrl?.transportControls?.skipToPrevious()
            "com.aifu.animewidget.NEXT" -> ctrl?.transportControls?.skipToNext()
            "com.aifu.animewidget.LIKE" -> {
                val sp = c.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                sp.edit().putBoolean("liked", !sp.getBoolean("liked", false)).apply()
            }
            "com.aifu.animewidget.SHUFFLE" -> {
                val sp = c.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                val on = !sp.getBoolean("shuffle", false)
                sp.edit().putBoolean("shuffle", on).apply()
                try {
                    val tc = ctrl?.transportControls
                    if (tc != null) {
                        val m = tc.javaClass.getMethod("setShuffleMode", Integer.TYPE)
                        m.invoke(tc, if (on) 1 else 0)
                    }
                } catch (_: Exception) {}
            }
            "com.aifu.animewidget.SEEK" -> {
                val frac = intent.getFloatExtra("seek_fraction", -1f)
                val dur = MediaState.durationMs
                if (frac >= 0f && dur > 0L && ctrl != null) {
                    ctrl.transportControls.seekTo((dur * frac).toLong())
                }
            }
            "com.aifu.animewidget.REFRESH_WEATHER" -> {
                CoroutineScope(Dispatchers.IO).launch {
                    WeatherFetcher.fetch(c, true)
                    WidgetUpdater.updateAllNow(c, false)
                }
                return
            }
            "com.aifu.animewidget.OPEN_SEEK" -> {
                val i = Intent(c, SeekActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                c.startActivity(i)
                return
            }
            "com.aifu.animewidget.OPEN_MEDIA" -> {
                val pkg = ctrl?.packageName
                val launch = if (pkg != null) c.packageManager.getLaunchIntentForPackage(pkg) else null
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try { c.startActivity(launch); return } catch (_: Exception) {}
                }
                val main = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                c.startActivity(main)
                return
            }
        }
        CoroutineScope(Dispatchers.IO).launch {
            delay(400)
            WidgetUpdater.updateAllNow(c, false)
        }
    }
}
