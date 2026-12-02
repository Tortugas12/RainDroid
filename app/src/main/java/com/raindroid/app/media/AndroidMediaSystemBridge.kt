package com.raindroid.app.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.Rating
import android.media.browse.MediaBrowser
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.support.v4.media.session.PlaybackStateCompat
import android.view.KeyEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Serialized Android Media bridge implementing the 4-stage background wake pipeline:
 * 1) MediaBrowserService connect
 * 2) MediaSessionService start/bind discovery
 * 3) Targeted ACTION_MEDIA_BUTTON broadcast (KEYCODE_MEDIA_PLAY)
 * 4) Foreground app launch fallback ONLY if all background wake stages fail
 */
class AndroidMediaSystemBridge(
    private val context: Context,
    private val sessionRegistry: ActiveMediaSessionRegistry,
    private val adapterRegistry: MediaSourceAdapterRegistry,
) : MediaSystemBridge {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val wakeMutex = Mutex()

    override suspend fun executeCommand(
        command: MediaTransportCommand,
        targetPackage: String?,
        skipSeconds: Int,
    ): Boolean {
        if (command == MediaTransportCommand.OPEN_AUDIO_OUTPUT) {
            return openAudioOutputPicker()
        }
        val controller = sessionRegistry.getController(targetPackage)
        if (controller == null) {
            val fallbackSource = AudioSource.fromPackageName(targetPackage)
            if (command == MediaTransportCommand.PLAY_PAUSE || command == MediaTransportCommand.PLAY) {
                if (fallbackSource != AudioSource.GENERIC) {
                    return wakeAndPlaySource(fallbackSource)
                }
                dispatchGlobalMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                return true
            }
            return false
        }

        val controls = controller.transportControls
        val pkg = controller.packageName
        val adapter = adapterRegistry.resolveForPackage(pkg)

        return when (command) {
            MediaTransportCommand.PLAY_PAUSE -> {
                if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    controls.pause()
                } else {
                    controls.play()
                }
                true
            }
            MediaTransportCommand.PLAY -> {
                controls.play()
                true
            }
            MediaTransportCommand.PAUSE -> {
                controls.pause()
                true
            }
            MediaTransportCommand.NEXT -> {
                controls.skipToNext()
                true
            }
            MediaTransportCommand.PREVIOUS -> {
                controls.skipToPrevious()
                true
            }
            MediaTransportCommand.SKIP_FORWARD -> {
                val pos = controller.playbackState?.position ?: 0L
                val deltaMs = skipSeconds.coerceAtLeast(5) * 1000L
                controls.seekTo(pos + deltaMs)
                true
            }
            MediaTransportCommand.SKIP_BACKWARD -> {
                val pos = controller.playbackState?.position ?: 0L
                val deltaMs = skipSeconds.coerceAtLeast(5) * 1000L
                controls.seekTo((pos - deltaMs).coerceAtLeast(0L))
                true
            }
            MediaTransportCommand.TOGGLE_SHUFFLE -> {
                val compat = sessionRegistry.getMediaControllerCompat(controller)
                val mask = controller.playbackState?.actions ?: 0L
                if (compat != null && (mask and PlaybackStateCompat.ACTION_SET_SHUFFLE_MODE) != 0L) {
                    val nextMode = if (compat.shuffleMode == PlaybackStateCompat.SHUFFLE_MODE_ALL) {
                        PlaybackStateCompat.SHUFFLE_MODE_NONE
                    } else {
                        PlaybackStateCompat.SHUFFLE_MODE_ALL
                    }
                    compat.transportControls.setShuffleMode(nextMode)
                    true
                } else {
                    triggerNotificationAction(pkg) { adapter.isShuffleActionTitle(it) }
                }
            }
            MediaTransportCommand.TOGGLE_LIKE -> {
                val mask = controller.playbackState?.actions ?: 0L
                if ((mask and PlaybackStateCompat.ACTION_SET_RATING) != 0L) {
                    val currentlyLiked = controller.metadata?.getRating(android.media.MediaMetadata.METADATA_KEY_USER_RATING)?.hasHeart() == true
                    controls.setRating(Rating.newHeartRating(!currentlyLiked))
                    true
                } else {
                    triggerNotificationAction(pkg) { adapter.isLikeActionTitle(it) }
                }
            }
            MediaTransportCommand.OPEN_AUDIO_OUTPUT -> openAudioOutputPicker()
        }
    }

    override suspend fun seekTo(positionMs: Long, targetPackage: String?): Boolean {
        val controller = sessionRegistry.getController(targetPackage) ?: return false
        controller.transportControls.seekTo(positionMs.coerceAtLeast(0L))
        return true
    }

    override suspend fun pauseAllOtherPlayingSources(keepPackage: String) {
        sessionRegistry.getAllControllers().forEach { controller ->
            if (!controller.packageName.equals(keepPackage, ignoreCase = true) &&
                controller.playbackState?.state == PlaybackState.STATE_PLAYING
            ) {
                runCatching { controller.transportControls.pause() }
            }
        }
    }

    override suspend fun wakeAndPlaySource(source: AudioSource): Boolean {
        return wakeAndPlayPackage(source.packageName)
    }

    override suspend fun wakeAndPlayPackage(packageName: String): Boolean = wakeMutex.withLock {
        val pkg = packageName
        if (pkg.isBlank()) {
            dispatchGlobalMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            return@withLock true
        }
        sessionRegistry.setPreferredPackage(pkg)

        // If already active, play directly
        sessionRegistry.getController(pkg)?.let { existing ->
            sessionRegistry.recordWakeStep("Direct active MediaController.play() ($pkg)")
            existing.transportControls.play()
            return@withLock true
        }

        // Stage 1: MediaBrowserService wake
        if (tryMediaBrowserWake(pkg)) {
            sessionRegistry.recordWakeStep("Stage 1 MediaBrowser wake succeeded ($pkg)")
            delay(250)
            sessionRegistry.getController(pkg)?.transportControls?.play()
            return@withLock true
        }

        // Stage 2: MediaSessionService / MediaButton receiver targeted wake
        if (tryTargetedMediaButtonBroadcast(pkg)) {
            sessionRegistry.recordWakeStep("Stage 2/3 Targeted ACTION_MEDIA_BUTTON sent ($pkg)")
            delay(350)
            sessionRegistry.getController(pkg)?.let { ctrl ->
                ctrl.transportControls.play()
                return@withLock true
            }
        }

        // Stage 4: Foreground app launch fallback (only if background paths could not wake session)
        val launched = launchAppFallback(pkg)
        sessionRegistry.recordWakeStep(
            if (launched) "Stage 4 Foreground launch fallback ($pkg)" else "Wake failed ($pkg not installed)",
        )
        launched
    }

    override fun setVolume(volumeLevel: Int) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volumeLevel.coerceIn(0, max), 0)
    }

    override fun adjustVolume(direction: Int) {
        val adj = when {
            direction > 0 -> AudioManager.ADJUST_RAISE
            direction < 0 -> AudioManager.ADJUST_LOWER
            else -> AudioManager.ADJUST_SAME
        }
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, adj, 0)
    }

    override fun toggleMute() {
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0)
    }

    private suspend fun tryMediaBrowserWake(pkg: String): Boolean {
        val intent = Intent("android.media.browse.MediaBrowserService").setPackage(pkg)
        val services = context.packageManager.queryIntentServices(intent, 0)
        val serviceInfo = services.firstOrNull()?.serviceInfo ?: return false
        val component = ComponentName(serviceInfo.packageName, serviceInfo.name)

        return withTimeoutOrNull(1800L) {
            suspendCancellableCoroutine { cont ->
                mainHandler.post {
                    var browser: MediaBrowser? = null
                    val callback = object : MediaBrowser.ConnectionCallback() {
                        override fun onConnected() {
                            runCatching { browser?.disconnect() }
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onConnectionFailed() {
                            runCatching { browser?.disconnect() }
                            if (cont.isActive) cont.resume(false)
                        }
                    }
                    runCatching {
                        val instance = MediaBrowser(context, component, callback, null)
                        browser = instance
                        instance.connect()
                    }.onFailure {
                        if (cont.isActive) cont.resume(false)
                    }
                }
            }
        } ?: false
    }

    private fun tryTargetedMediaButtonBroadcast(pkg: String): Boolean {
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg)
        val receivers = context.packageManager.queryBroadcastReceivers(intent, 0)
        val receiverInfo = receivers.firstOrNull()?.activityInfo
        val targetComponent = receiverInfo?.let { ComponentName(it.packageName, it.name) }

        val down = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            setPackage(pkg)
            if (targetComponent != null) component = targetComponent
            putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY))
        }
        val up = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            setPackage(pkg)
            if (targetComponent != null) component = targetComponent
            putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY))
        }
        return runCatching {
            context.sendBroadcast(down)
            context.sendBroadcast(up)
            targetComponent != null
        }.getOrDefault(false)
    }

    private fun launchAppFallback(pkg: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    private fun dispatchGlobalMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun triggerNotificationAction(pkg: String, matcher: (String) -> Boolean): Boolean {
        val action = sessionRegistry.getNotificationActions(pkg)
            .firstOrNull { act -> act.title?.toString()?.let(matcher) == true }
            ?: return false
        return runCatching {
            action.actionIntent.send()
            true
        }.getOrDefault(false)
    }

    private fun openAudioOutputPicker(): Boolean {
        val candidates = listOf(
            Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG"),
            Intent(Settings.ACTION_SOUND_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return true
        }
        return false
    }
}
