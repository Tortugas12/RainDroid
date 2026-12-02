package com.raindroid.app.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observes real-time STREAM_MUSIC volume changes, screen state, and external media broadcasts
 * (com.android.music.*, com.spotify.music.*) so playback state updates immediately.
 */
class SystemVolumeObserver(
    private val context: Context,
    private val onScreenStateChanged: (isScreenOn: Boolean) -> Unit = {},
    private val onVolumeChanged: (MediaVolumeState) -> Unit = {},
    private val onExternalMediaBroadcast: (action: String) -> Unit = {},
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var registered = false

    private val _volumeState = MutableStateFlow(readCurrentVolume())
    val volumeState: StateFlow<MediaVolumeState> = _volumeState.asStateFlow()

    private val contentObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            refreshVolume()
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (val action = intent?.action) {
                "android.media.VOLUME_CHANGED_ACTION",
                AudioManager.ACTION_AUDIO_BECOMING_NOISY,
                -> refreshVolume()
                Intent.ACTION_SCREEN_ON -> onScreenStateChanged(true)
                Intent.ACTION_SCREEN_OFF -> onScreenStateChanged(false)
                "com.android.music.metachanged",
                "com.android.music.playstatechanged",
                "com.spotify.music.metadatachanged",
                "com.spotify.music.playbackstatechanged",
                -> onExternalMediaBroadcast(action)
            }
        }
    }

    fun start() {
        if (registered) return
        registered = true
        refreshVolume()
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                contentObserver,
            )
            val filter = IntentFilter().apply {
                addAction("android.media.VOLUME_CHANGED_ACTION")
                addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction("com.android.music.metachanged")
                addAction("com.android.music.playstatechanged")
                addAction("com.spotify.music.metadatachanged")
                addAction("com.spotify.music.playbackstatechanged")
            }
            ContextCompat.registerReceiver(
                context,
                systemReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
        }
    }

    fun stop() {
        if (!registered) return
        registered = false
        runCatching { context.contentResolver.unregisterContentObserver(contentObserver) }
        runCatching { context.unregisterReceiver(systemReceiver) }
    }

    fun refreshVolume() {
        val current = readCurrentVolume()
        if (current != _volumeState.value) {
            _volumeState.value = current
            onVolumeChanged(current)
        }
    }

    private fun readCurrentVolume(): MediaVolumeState {
        val current = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
        val max = runCatching { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(15)
        val muted = runCatching { audioManager.isStreamMute(AudioManager.STREAM_MUSIC) }.getOrDefault(current == 0)
        return MediaVolumeState(current = current, max = max.coerceAtLeast(1), isMuted = muted || current == 0)
    }
}
