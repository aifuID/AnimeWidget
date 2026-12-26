package com.aifu.animewidget

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView

class SeekActivity : Activity() {
    private lateinit var seekBar: SeekBar
    private lateinit var seekTime: TextView
    private lateinit var seekTitle: TextView
    private lateinit var seekArtist: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var userDragging = false

    private val ticker = object : Runnable {
        override fun run() {
            updateFromState()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seek)
        seekBar = findViewById(R.id.seekBar)
        seekTime = findViewById(R.id.seekTime)
        seekTitle = findViewById(R.id.seekTitle)
        seekArtist = findViewById(R.id.seekArtist)

        MediaState.refresh(this)
        seekTitle.text = MediaState.title
        seekArtist.text = MediaState.artist

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                userDragging = true
                val dur = MediaState.durationMs
                val target = (dur * progress / 1000f).toLong()
                seekTime.text = "${fmt(target)} / ${fmt(dur)}"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) { userDragging = true }
            override fun onStopTrackingTouch(sb: SeekBar?) {
                val dur = MediaState.durationMs
                if (dur > 0) {
                    val target = (dur * (sb?.progress ?: 0) / 1000f).toLong()
                    MediaState.controller?.transportControls?.seekTo(target)
                }
                userDragging = false
            }
        })

        findViewById<Button>(R.id.btnMinus15).setOnClickListener { seekRelative(-15000L) }
        findViewById<Button>(R.id.btnPlus15).setOnClickListener { seekRelative(15000L) }
        findViewById<Button>(R.id.btnSeekClose).setOnClickListener { finish() }
    }

    private fun seekRelative(delta: Long) {
        val dur = MediaState.durationMs
        if (dur <= 0) return
        val target = (MediaState.positionMs + delta).coerceIn(0L, dur)
        MediaState.controller?.transportControls?.seekTo(target)
        updateFromState()
    }

    private fun updateFromState() {
        val dur = MediaState.durationMs
        val pos = MediaState.positionMs
        seekTitle.text = MediaState.title
        seekArtist.text = MediaState.artist
        if (!userDragging && dur > 0) {
            val p = ((pos.toFloat() / dur.toFloat()) * 1000f).toInt().coerceIn(0, 1000)
            seekBar.progress = p
        }
        seekTime.text = "${fmt(pos)} / ${fmt(dur)}"
    }

    private fun fmt(ms: Long): String {
        if (ms <= 0) return "00:00"
        val totalSec = ms / 1000
        val m = totalSec / 60
        val s = totalSec % 60
        return "%02d:%02d".format(m, s)
    }

    override fun onStart() { super.onStart(); handler.post(ticker) }
    override fun onStop() { super.onStop(); handler.removeCallbacks(ticker) }
}
