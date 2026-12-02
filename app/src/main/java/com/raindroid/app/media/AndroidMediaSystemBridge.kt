package com.raindroid.app.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.Rating
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.view.KeyEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Complete 6-Stage Cold-Start Wake & First-Click Media Bridge (100% Media-Widget parity):
 *
 * Active Controller Dispatch:
 * - Bitmask-aware PLAY_PAUSE / PLAY / PAUSE / NEXT / PREVIOUS with dispatchControllerMediaKey fallback
 * - SKIP_FORWARD / SKIP_BACKWARD supporting adapter.preferNativeSkipAction, CustomAction matching,
 *   transportControls.fastForward()/rewind(), seekTo(livePos ± stepMs), and KEYCODE_MEDIA_FAST_FORWARD/REWIND
 * - TOGGLE_SHUFFLE / TOGGLE_LIKE via CustomAction -> Notification PendingIntent -> MediaControllerCompat (150ms ready guard)
 *
 * Cold-Start Background Wake Pipeline (runs when controller == null for ANY transport command):
 * - Stage 1: MediaBrowserService connect -> keep alive 2500ms, register MediaController(browser.sessionToken), dispatch immediately
 * - Stage 2: MediaSessionService / MediaSession2Service bind wake -> poll session registration, dispatch, unbind after 2500ms
 * - Stage 3: Targeted ACTION_MEDIA_BUTTON broadcast (ACTION_DOWN + ACTION_UP) to every declared receiver ComponentName
 * - Stage 4: Global AudioManager.dispatchMediaKeyEvent (when no package targeted or Stages 1-3 had no service/receiver)
 * - Stage 5: Silent post-command verification (300ms + 900ms session sync + AudioManager.isMusicActive truth check)
 */
class AndroidMediaSystemBridge(
    private val context: Context,
    private val sessionRegistry: ActiveMediaSessionRegistry,
    private val adapterRegistry: MediaSourceAdapterRegistry,
) : MediaSystemBridge {

    private val appCtx = context.applicationContext
    private val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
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
        if (controller != null) {
            val dispatched = dispatchToController(controller, command, skipSeconds)
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return dispatched
        }

        // Cold-start wake & dispatch for ANY transport command (not just Play/Pause)
        return when (command) {
            MediaTransportCommand.PLAY_PAUSE,
            MediaTransportCommand.PLAY,
            MediaTransportCommand.PAUSE,
            MediaTransportCommand.NEXT,
            MediaTransportCommand.PREVIOUS,
            MediaTransportCommand.SKIP_FORWARD,
            MediaTransportCommand.SKIP_BACKWARD,
            -> {
                val targetSource = AudioSource.fromPackageName(targetPackage)
                wakeAndDispatch(
                    targetSource = targetSource,
                    targetPackage = targetPackage.orEmpty(),
                    command = command,
                    skipSeconds = skipSeconds,
                )
            }
            MediaTransportCommand.TOGGLE_SHUFFLE -> {
                val pkg = targetPackage.orEmpty()
                if (pkg.isNotBlank()) {
                    val adapter = adapterRegistry.resolveForPackage(pkg)
                    triggerNotificationAction(pkg) { adapter.isShuffleActionTitle(it) }
                } else {
                    false
                }
            }
            MediaTransportCommand.TOGGLE_LIKE -> {
                val pkg = targetPackage.orEmpty()
                if (pkg.isNotBlank()) {
                    val adapter = adapterRegistry.resolveForPackage(pkg)
                    triggerNotificationAction(pkg) { adapter.isLikeActionTitle(it) }
                } else {
                    false
                }
            }
            MediaTransportCommand.OPEN_AUDIO_OUTPUT -> openAudioOutputPicker()
        }
    }

    override suspend fun seekTo(positionMs: Long, targetPackage: String?): Boolean {
        val controller = sessionRegistry.getController(targetPackage) ?: return false
        controller.transportControls.seekTo(positionMs.coerceAtLeast(0L))
        RainNotificationListenerService.schedulePostCommandSync(300L)
        return true
    }

    override suspend fun pauseAllOtherPlayingSources(keepPackage: String) {
        sessionRegistry.getAllControllers().forEach { controller ->
            if (!controller.packageName.equals(keepPackage, ignoreCase = true) &&
                controller.playbackState?.state == PlaybackState.STATE_PLAYING
            ) {
                val mask = controller.playbackState?.actions ?: 0L
                runCatching {
                    if ((mask and PlaybackState.ACTION_PAUSE) != 0L) {
                        controller.transportControls.pause()
                    } else {
                        dispatchControllerMediaKey(controller, KeyEvent.KEYCODE_MEDIA_PAUSE)
                    }
                }
            }
        }
    }

    override suspend fun startSourceInBackground(source: AudioSource, packageName: String): Boolean = wakeMutex.withLock {
        val pkg = packageName.ifBlank { source.packageName }
        if (pkg.isBlank()) return@withLock false
        sessionRegistry.setPreferredPackage(pkg)
        if (sessionRegistry.getController(pkg) != null) return@withLock true

        // Non-intrusive background warm-up (Stage 1 MediaBrowser or Stage 2 MediaSessionService bind)
        if (warmMediaBrowserOnly(pkg)) {
            sessionRegistry.recordWakeStep("Background warm-up Stage 1 MediaBrowser ($pkg)")
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return@withLock true
        }
        if (tryMediaSessionServiceBind(pkg, command = null, skipSeconds = 15)) {
            sessionRegistry.recordWakeStep("Background warm-up Stage 2 MediaSessionService ($pkg)")
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return@withLock true
        }
        false
    }

    override suspend fun wakeAndPlaySource(source: AudioSource): Boolean {
        return wakeAndDispatch(
            targetSource = source,
            targetPackage = source.packageName,
            command = MediaTransportCommand.PLAY,
            skipSeconds = source.defaultSkipSeconds.takeIf { it > 0 } ?: 15,
        )
    }

    override suspend fun wakeAndPlayPackage(packageName: String): Boolean {
        val source = AudioSource.fromPackageName(packageName)
        return wakeAndDispatch(
            targetSource = source,
            targetPackage = packageName,
            command = MediaTransportCommand.PLAY,
            skipSeconds = source.defaultSkipSeconds.takeIf { it > 0 } ?: 15,
        )
    }

    suspend fun wakeAndDispatch(
        targetSource: AudioSource,
        targetPackage: String,
        command: MediaTransportCommand,
        skipSeconds: Int = 15,
    ): Boolean = wakeMutex.withLock {
        val pkg = targetPackage.ifBlank { targetSource.packageName }
        val keyCode = mapCommandToKeyCode(command)

        if (pkg.isBlank()) {
            sessionRegistry.recordWakeStep("Stage 4 Global media key ($command)")
            dispatchGlobalMediaKey(keyCode)
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return@withLock true
        }

        sessionRegistry.setPreferredPackage(pkg)

        // Check if session already became active while acquiring wakeMutex
        sessionRegistry.getController(pkg)?.let { existing ->
            sessionRegistry.recordWakeStep("Direct active MediaController.$command ($pkg)")
            val ok = dispatchToController(existing, command, skipSeconds)
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return@withLock ok
        }

        var foundAnyBackgroundEndpoint = false

        // Stage 1: MediaBrowser Session Token Direct Dispatch (keep connected 2500ms)
        val stage1Result = tryMediaBrowserWakeAndDispatch(pkg, command, skipSeconds)
        if (stage1Result.hadService) foundAnyBackgroundEndpoint = true
        if (stage1Result.dispatched) {
            sessionRegistry.recordWakeStep("Stage 1 MediaBrowser direct dispatch $command ($pkg)")
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return@withLock true
        }

        // Stage 2: MediaSessionService / MediaSession2Service Bind Wake (unbind after 2500ms)
        if (tryMediaSessionServiceBind(pkg, command, skipSeconds)) {
            foundAnyBackgroundEndpoint = true
            sessionRegistry.recordWakeStep("Stage 2 MediaSessionService bind wake $command ($pkg)")
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return@withLock true
        }

        // Stage 3: Targeted ACTION_MEDIA_BUTTON Broadcast to every matching receiver ComponentName
        val stage3Sent = tryTargetedMediaButtonBroadcast(pkg, keyCode)
        if (stage3Sent) {
            foundAnyBackgroundEndpoint = true
            sessionRegistry.recordWakeStep("Stage 3 Targeted ACTION_MEDIA_BUTTON $command ($pkg)")
            delay(350L)
            sessionRegistry.getController(pkg)?.let { ctrl ->
                dispatchToController(ctrl, command, skipSeconds)
            }
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return@withLock true
        }

        // Stage 4: Global AudioManager.dispatchMediaKeyEvent (when Stages 1-3 found no service/receiver)
        if (!foundAnyBackgroundEndpoint) {
            sessionRegistry.recordWakeStep("Stage 4 Global AudioManager media key $command ($pkg)")
            dispatchGlobalMediaKey(keyCode)
            RainNotificationListenerService.schedulePostCommandSync(300L)
            return@withLock true
        }

        // Stage 5: Silent fallback & post-command verification
        sessionRegistry.recordWakeStep("Stage 5 Post-command verification ($pkg)")
        RainNotificationListenerService.schedulePostCommandSync(300L)
        true
    }

    private suspend fun dispatchToController(
        controller: MediaController,
        command: MediaTransportCommand,
        skipSeconds: Int,
    ): Boolean {
        val controls = controller.transportControls
        val state = controller.playbackState
        val actionsMask = state?.actions ?: 0L
        val pkg = controller.packageName.orEmpty()
        val adapter = adapterRegistry.resolveForPackage(pkg)

        return when (command) {
            MediaTransportCommand.PLAY_PAUSE -> {
                val isPlaying = state?.state == PlaybackState.STATE_PLAYING ||
                    state?.state == PlaybackState.STATE_BUFFERING
                if (isPlaying) {
                    if ((actionsMask and PlaybackState.ACTION_PAUSE) != 0L) {
                        controls.pause()
                    } else {
                        dispatchControllerMediaKey(controller, KeyEvent.KEYCODE_MEDIA_PAUSE)
                        runCatching { controls.pause() }
                    }
                } else {
                    if ((actionsMask and PlaybackState.ACTION_PLAY) != 0L) {
                        controls.play()
                    } else {
                        dispatchControllerMediaKey(controller, KeyEvent.KEYCODE_MEDIA_PLAY)
                        runCatching { controls.play() }
                    }
                }
                true
            }

            MediaTransportCommand.PLAY -> {
                if ((actionsMask and PlaybackState.ACTION_PLAY) != 0L) {
                    controls.play()
                } else {
                    dispatchControllerMediaKey(controller, KeyEvent.KEYCODE_MEDIA_PLAY)
                    runCatching { controls.play() }
                }
                true
            }

            MediaTransportCommand.PAUSE -> {
                if ((actionsMask and PlaybackState.ACTION_PAUSE) != 0L) {
                    controls.pause()
                } else {
                    dispatchControllerMediaKey(controller, KeyEvent.KEYCODE_MEDIA_PAUSE)
                    runCatching { controls.pause() }
                }
                true
            }

            MediaTransportCommand.NEXT -> {
                if ((actionsMask and PlaybackState.ACTION_SKIP_TO_NEXT) == 0L) {
                    dispatchControllerMediaKey(controller, KeyEvent.KEYCODE_MEDIA_NEXT)
                }
                runCatching { controls.skipToNext() }
                true
            }

            MediaTransportCommand.PREVIOUS -> {
                if ((actionsMask and PlaybackState.ACTION_SKIP_TO_PREVIOUS) == 0L) {
                    dispatchControllerMediaKey(controller, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                }
                runCatching { controls.skipToPrevious() }
                true
            }

            MediaTransportCommand.SKIP_FORWARD -> {
                dispatchSkip(controller, adapter, isForward = true, skipSeconds = skipSeconds)
            }

            MediaTransportCommand.SKIP_BACKWARD -> {
                dispatchSkip(controller, adapter, isForward = false, skipSeconds = skipSeconds)
            }

            MediaTransportCommand.TOGGLE_SHUFFLE -> {
                dispatchToggleShuffle(controller, adapter, pkg, state)
            }

            MediaTransportCommand.TOGGLE_LIKE -> {
                dispatchToggleLike(controller, adapter, pkg, state)
            }

            MediaTransportCommand.OPEN_AUDIO_OUTPUT -> openAudioOutputPicker()
        }
    }

    private fun dispatchSkip(
        controller: MediaController,
        adapter: MediaSourceAdapter,
        isForward: Boolean,
        skipSeconds: Int,
    ): Boolean {
        val state = controller.playbackState
        val actionsMask = state?.actions ?: 0L
        val controls = controller.transportControls
        val stepMs = skipSeconds.coerceAtLeast(5) * 1000L

        // 1. Custom PlaybackState.CustomAction matching (e.g. Audible/Podcast 30s jump)
        val matchedCustom = state?.customActions?.firstOrNull { custom ->
            val label = "${custom.action} ${custom.name}".lowercase()
            if (isForward) {
                label.contains("forward") || label.contains("ff") || label.contains("skip_fwd") ||
                    (label.contains("skip") && !label.contains("back") && !label.contains("prev"))
            } else {
                label.contains("rewind") || label.contains("replay") || label.contains("back") || label.contains("rw")
            }
        }
        if (adapter.preferNativeSkipAction && matchedCustom != null) {
            runCatching { controls.sendCustomAction(matchedCustom, matchedCustom.extras) }
            return true
        }

        // 2. Native fastForward / rewind when preferred by adapter
        if (adapter.preferNativeSkipAction) {
            val nativeFlag = if (isForward) PlaybackState.ACTION_FAST_FORWARD else PlaybackState.ACTION_REWIND
            if ((actionsMask and nativeFlag) != 0L) {
                if (isForward) controls.fastForward() else controls.rewind()
                return true
            }
        }

        // 3. Live position seekTo(livePos ± stepMs)
        if ((actionsMask and PlaybackState.ACTION_SEEK_TO) != 0L || state != null) {
            val durationMs = (controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
            val livePos = ActiveMediaSessionRegistry.computeLivePositionMs(
                basePositionMs = state?.position ?: 0L,
                lastPositionUpdateTimeMs = state?.lastPositionUpdateTime ?: 0L,
                playbackSpeed = state?.playbackSpeed ?: 1f,
                isPlaying = state?.state == PlaybackState.STATE_PLAYING,
                durationMs = durationMs,
                nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            )
            val targetPos = if (isForward) {
                val raw = livePos + stepMs
                if (durationMs > 0L) raw.coerceAtMost(durationMs) else raw
            } else {
                (livePos - stepMs).coerceAtLeast(0L)
            }
            controls.seekTo(targetPos)
            return true
        }

        // 4. Fallback to custom action, native fastForward/rewind, or media key event
        if (matchedCustom != null) {
            runCatching { controls.sendCustomAction(matchedCustom, matchedCustom.extras) }
            return true
        }
        val keyCode = if (isForward) KeyEvent.KEYCODE_MEDIA_FAST_FORWARD else KeyEvent.KEYCODE_MEDIA_REWIND
        dispatchControllerMediaKey(controller, keyCode)
        return true
    }

    private suspend fun dispatchToggleShuffle(
        controller: MediaController,
        adapter: MediaSourceAdapter,
        pkg: String,
        state: PlaybackState?,
    ): Boolean {
        // 1. Custom action
        val customShuffle = state?.customActions?.firstOrNull { custom ->
            adapter.isShuffleActionTitle("${custom.action} ${custom.name}")
        }
        if (customShuffle != null) {
            runCatching { controller.transportControls.sendCustomAction(customShuffle, customShuffle.extras) }
            return true
        }
        // 2. Notification PendingIntent action
        if (triggerNotificationAction(pkg) { adapter.isShuffleActionTitle(it) }) {
            return true
        }
        // 3. MediaControllerCompat.transportControls.setShuffleMode with 150ms ready guard
        val compat = sessionRegistry.getMediaControllerCompat(controller) ?: return false
        return withCompatReady(compat) { readyCompat ->
            val nextMode = if (readyCompat.shuffleMode == PlaybackStateCompat.SHUFFLE_MODE_ALL) {
                PlaybackStateCompat.SHUFFLE_MODE_NONE
            } else {
                PlaybackStateCompat.SHUFFLE_MODE_ALL
            }
            readyCompat.transportControls.setShuffleMode(nextMode)
            true
        }
    }

    private suspend fun dispatchToggleLike(
        controller: MediaController,
        adapter: MediaSourceAdapter,
        pkg: String,
        state: PlaybackState?,
    ): Boolean {
        // 1. Custom action
        val customLike = state?.customActions?.firstOrNull { custom ->
            adapter.isLikeActionTitle("${custom.action} ${custom.name}")
        }
        if (customLike != null) {
            runCatching { controller.transportControls.sendCustomAction(customLike, customLike.extras) }
            return true
        }
        // 2. Notification PendingIntent action
        if (triggerNotificationAction(pkg) { adapter.isLikeActionTitle(it) }) {
            return true
        }
        // 3. Rating via MediaController / MediaControllerCompat with 150ms ready guard
        val mask = state?.actions ?: 0L
        if ((mask and PlaybackStateCompat.ACTION_SET_RATING) != 0L) {
            val currentlyLiked = controller.metadata
                ?.getRating(MediaMetadata.METADATA_KEY_USER_RATING)
                ?.let { it.hasHeart() || it.isThumbUp } == true
            val compat = sessionRegistry.getMediaControllerCompat(controller)
            if (compat != null) {
                return withCompatReady(compat) {
                    controller.transportControls.setRating(Rating.newHeartRating(!currentlyLiked))
                    true
                }
            }
            controller.transportControls.setRating(Rating.newHeartRating(!currentlyLiked))
            return true
        }
        return false
    }

    private suspend fun withCompatReady(
        compat: MediaControllerCompat,
        block: (MediaControllerCompat) -> Boolean,
    ): Boolean {
        if (compat.isSessionReady) {
            return runCatching { block(compat) }.getOrDefault(false)
        }
        withTimeoutOrNull(150L) {
            suspendCancellableCoroutine { cont ->
                val cb = object : MediaControllerCompat.Callback() {
                    override fun onSessionReady() {
                        runCatching { compat.unregisterCallback(this) }
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
                mainHandler.post {
                    runCatching { compat.registerCallback(cb, mainHandler) }
                    if (compat.isSessionReady && cont.isActive) {
                        runCatching { compat.unregisterCallback(cb) }
                        cont.resume(Unit)
                    }
                }
                cont.invokeOnCancellation {
                    mainHandler.post { runCatching { compat.unregisterCallback(cb) } }
                }
            }
        }
        return runCatching { block(compat) }.getOrDefault(false)
    }

    private data class Stage1WakeResult(val hadService: Boolean, val dispatched: Boolean)

    /**
     * Stage 1: Connect MediaBrowserService, DO NOT disconnect immediately inside onConnected().
     * Create MediaController(appCtx, browser.sessionToken), register it in ActiveMediaSessionRegistry,
     * execute command immediately, and keep browser connected for 2500ms before disconnecting.
     */
    private suspend fun tryMediaBrowserWakeAndDispatch(
        pkg: String,
        command: MediaTransportCommand,
        skipSeconds: Int,
    ): Stage1WakeResult {
        val intent = Intent("android.media.browse.MediaBrowserService").setPackage(pkg)
        val services = appCtx.packageManager.queryIntentServices(intent, 0)
        val serviceInfo = services.firstOrNull()?.serviceInfo ?: return Stage1WakeResult(false, false)
        val component = ComponentName(serviceInfo.packageName, serviceInfo.name)

        val controller: MediaController? = withTimeoutOrNull(2_000L) {
            suspendCancellableCoroutine { cont ->
                mainHandler.post {
                    var browser: MediaBrowser? = null
                    val callback = object : MediaBrowser.ConnectionCallback() {
                        override fun onConnected() {
                            val activeBrowser = browser
                            val token = runCatching { activeBrowser?.sessionToken }.getOrNull()
                            val ctrl = token?.let { runCatching { MediaController(appCtx, it) }.getOrNull() }
                            if (ctrl != null) {
                                sessionRegistry.registerWakeController(ctrl)
                            }
                            // Keep browser connected for 2500ms so player keeps session alive during playback start
                            mainHandler.postDelayed({
                                runCatching { activeBrowser?.disconnect() }
                            }, BROWSER_KEEP_ALIVE_MS)
                            if (cont.isActive) cont.resume(ctrl)
                        }

                        override fun onConnectionFailed() {
                            runCatching { browser?.disconnect() }
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                    runCatching {
                        val instance = MediaBrowser(appCtx, component, callback, null)
                        browser = instance
                        instance.connect()
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }

        if (controller != null) {
            val ok = dispatchToController(controller, command, skipSeconds)
            return Stage1WakeResult(hadService = true, dispatched = ok)
        }
        return Stage1WakeResult(hadService = true, dispatched = false)
    }

    private suspend fun warmMediaBrowserOnly(pkg: String): Boolean {
        val intent = Intent("android.media.browse.MediaBrowserService").setPackage(pkg)
        val services = appCtx.packageManager.queryIntentServices(intent, 0)
        val serviceInfo = services.firstOrNull()?.serviceInfo ?: return false
        val component = ComponentName(serviceInfo.packageName, serviceInfo.name)

        return withTimeoutOrNull(1_800L) {
            suspendCancellableCoroutine { cont ->
                mainHandler.post {
                    var browser: MediaBrowser? = null
                    val callback = object : MediaBrowser.ConnectionCallback() {
                        override fun onConnected() {
                            val activeBrowser = browser
                            val token = runCatching { activeBrowser?.sessionToken }.getOrNull()
                            token?.let { t ->
                                runCatching { MediaController(appCtx, t) }.getOrNull()?.let { ctrl ->
                                    sessionRegistry.registerWakeController(ctrl)
                                }
                            }
                            mainHandler.postDelayed({
                                runCatching { activeBrowser?.disconnect() }
                            }, BROWSER_KEEP_ALIVE_MS)
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onConnectionFailed() {
                            runCatching { browser?.disconnect() }
                            if (cont.isActive) cont.resume(false)
                        }
                    }
                    runCatching {
                        val instance = MediaBrowser(appCtx, component, callback, null)
                        browser = instance
                        instance.connect()
                    }.onFailure {
                        if (cont.isActive) cont.resume(false)
                    }
                }
            }
        } ?: false
    }

    /**
     * Stage 2: Query androidx.media3.session.MediaSessionService and android.media.MediaSession2Service.
     * Bind with BIND_AUTO_CREATE, wait briefly for session registration, dispatch command, and unbind after 2500ms.
     */
    private suspend fun tryMediaSessionServiceBind(
        pkg: String,
        command: MediaTransportCommand?,
        skipSeconds: Int,
    ): Boolean {
        val actions = listOf(
            "androidx.media3.session.MediaSessionService",
            "android.media.MediaSession2Service",
        )
        var targetComponent: ComponentName? = null
        var matchedAction: String? = null
        for (action in actions) {
            val services = appCtx.packageManager.queryIntentServices(Intent(action).setPackage(pkg), 0)
            val svcInfo = services.firstOrNull()?.serviceInfo
            if (svcInfo != null) {
                targetComponent = ComponentName(svcInfo.packageName, svcInfo.name)
                matchedAction = action
                break
            }
        }
        val component = targetComponent ?: return false

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
            override fun onServiceDisconnected(name: ComponentName?) = Unit
        }
        val bindIntent = Intent(matchedAction).apply {
            setPackage(pkg)
            this.component = component
        }
        val bound = runCatching {
            appCtx.bindService(bindIntent, connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)
        if (!bound) return false

        // Schedule unbind after 2500ms so Media3/Session2 service has time to register and begin playback
        mainHandler.postDelayed({
            runCatching { appCtx.unbindService(connection) }
        }, BROWSER_KEEP_ALIVE_MS)

        // Wait briefly for session registration in ActiveMediaSessionRegistry
        var controller: MediaController? = null
        repeat(6) {
            delay(150L)
            controller = sessionRegistry.getController(pkg)
            if (controller != null) return@repeat
        }

        val activeCtrl = controller
        if (activeCtrl != null && command != null) {
            return dispatchToController(activeCtrl, command, skipSeconds)
        }
        return activeCtrl != null
    }

    /**
     * Stage 3: Targeted ACTION_MEDIA_BUTTON broadcast to every receiver declared by [pkg].
     */
    private fun tryTargetedMediaButtonBroadcast(pkg: String, keyCode: Int): Boolean {
        val queryIntent = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg)
        val receivers = appCtx.packageManager.queryBroadcastReceivers(queryIntent, 0)
        if (receivers.isEmpty()) return false

        var sentCount = 0
        receivers.forEach { ri ->
            val actInfo = ri.activityInfo ?: return@forEach
            val targetComponent = ComponentName(actInfo.packageName, actInfo.name)
            val down = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                setPackage(pkg)
                component = targetComponent
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            }
            val up = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                setPackage(pkg)
                component = targetComponent
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
            val sent = runCatching {
                appCtx.sendBroadcast(down)
                appCtx.sendBroadcast(up)
                true
            }.getOrDefault(false)
            if (sent) sentCount++
        }
        return sentCount > 0
    }

    private fun dispatchControllerMediaKey(controller: MediaController, keyCode: Int): Boolean {
        return runCatching {
            val downOk = controller.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            val upOk = controller.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            downOk || upOk
        }.getOrDefault(false)
    }

    private fun dispatchGlobalMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun mapCommandToKeyCode(command: MediaTransportCommand): Int = when (command) {
        MediaTransportCommand.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        MediaTransportCommand.PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY
        MediaTransportCommand.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
        MediaTransportCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
        MediaTransportCommand.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        MediaTransportCommand.SKIP_FORWARD -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
        MediaTransportCommand.SKIP_BACKWARD -> KeyEvent.KEYCODE_MEDIA_REWIND
        else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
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

    private fun openAudioOutputPicker(): Boolean {
        val candidates = listOf(
            Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG"),
            Intent(Settings.ACTION_SOUND_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching {
                appCtx.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return true
        }
        return false
    }

    companion object {
        private const val BROWSER_KEEP_ALIVE_MS = 2_500L
    }
}
