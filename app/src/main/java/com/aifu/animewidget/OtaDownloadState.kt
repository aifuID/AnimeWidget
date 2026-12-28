package com.aifu.animewidget

import java.util.concurrent.CopyOnWriteArraySet

object OtaDownloadState {
    data class Snapshot(
        val active: Boolean = false,
        val tag: String = "",
        val mirror: String = "",
        val statusText: String = "",
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
        val bytesPerSec: Long = 0L,
        val percent: Int = 0,
        val completed: Boolean = false,
        val failed: Boolean = false,
        val apkPath: String = "",
        val githubUrl: String = "",
        val gdriveUrl: String = "",
        val sizeBytes: Long = 0L,
        val sha256: String = ""
    )

    interface Listener {
        fun onOtaStateChanged(state: Snapshot)
    }

    @Volatile
    var current: Snapshot = Snapshot()
        private set

    private val listeners = CopyOnWriteArraySet<Listener>()

    fun addListener(l: Listener) {
        listeners.add(l)
        l.onOtaStateChanged(current)
    }

    fun removeListener(l: Listener) {
        listeners.remove(l)
    }

    fun update(transform: (Snapshot) -> Snapshot) {
        val next = transform(current)
        current = next
        listeners.forEach { it.onOtaStateChanged(next) }
    }
}
