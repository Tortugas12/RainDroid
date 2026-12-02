package com.raindroid.app.media

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class CachedNotificationMediaEntry(
    val packageName: String,
    val title: String,
    val subtitle: String,
    val token: MediaSession.Token?,
    val actions: List<Notification.Action>,
    val largeIcon: Bitmap?,
)

/**
 * Pure descriptor used by [ActiveMediaSessionRegistry.selectPrimaryPackage] so active-playing
 * promotion and 15-second switch grace logic can be deterministically unit tested.
 */
data class SessionSelectionCandidate(
    val packageName: String,
    val isPlayingOrBuffering: Boolean,
    val isPaused: Boolean,
    val lastUpdatedMs: Long,
)

/**
 * Non-destructive dual-path active media session registry (rev_02):
 * 1) Maintains separate [sessionManagerControllers] and [notificationTokenControllers] maps
 *    so notification-derived tokens are never wiped when MediaSessionManager ticks.
 * 2) Registers MediaController.Callback + MediaControllerCompat.Callback ONLY when a session
 *    token is newly observed; unregisters ONLY when removed from both sources or destroyed.
 * 3) Immediately promotes any STATE_PLAYING / STATE_BUFFERING controller outside the 15-second
 *    manual-switch grace period, pausing the previously active source.
 * 4) Computes live playback position clamped to durationMs and cross-checks AudioManager.isMusicActive.
 */
class ActiveMediaSessionRegistry(
    private val context: Context,
    private val adapterRegistry: MediaSourceAdapterRegistry,
    private val artworkCache: LiveMediaArtworkCache,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val sessionManagerControllers = ConcurrentHashMap<String, MediaController>()
    private val notificationTokenControllers = ConcurrentHashMap<String, MediaController>()
    private val registeredTokens = ConcurrentHashMap<String, MediaSession.Token>()
    private val activeCallbacks = ConcurrentHashMap<String, MediaController.Callback>()
    private val activeCompatControllers = ConcurrentHashMap<String, MediaControllerCompat>()
    private val activeCompatCallbacks = ConcurrentHashMap<String, MediaControllerCompat.Callback>()
    private val lastUpdatedByPackage = ConcurrentHashMap<String, Long>()
    private val notificationMediaCache = ConcurrentHashMap<String, CachedNotificationMediaEntry>()

    @Volatile
    private var listenerConnected: Boolean = false

    @Volatile
    private var preferredSourcePackage: String? = null

    @Volatile
    private var switchedAwayPackage: String? = null

    @Volatile
    private var switchedAwayTimestampMs: Long = 0L

    @Volatile
    private var lastWakeCommandTimestampMs: Long = 0L

    @Volatile
    private var lastWakePipelineStep: String = "Idle"

    @Volatile
    private var userSkipOverrideSeconds: Int = 0

    @Volatile
    private var lastKnownTrack: MediaTrackState = MediaTrackState()

    private val _trackState = MutableStateFlow(MediaTrackState())
    val trackState: StateFlow<MediaTrackState> = _trackState.asStateFlow()

    private val _diagnosticState = MutableStateFlow(SessionDiagnosticSnapshot())
    val diagnosticState: StateFlow<SessionDiagnosticSnapshot> = _diagnosticState.asStateFlow()

    private var onStateChangedListener: ((MediaTrackState) -> Unit)? = null

    fun setOnStateChangedListener(listener: (MediaTrackState) -> Unit) {
        onStateChangedListener = listener
    }

    /**
     * Seeds the persisted last-played track on app startup so idle widgets never appear blank.
     */
    fun seedLastKnownTrack(track: MediaTrackState) {
        if (track.title.isBlank() && track.sourcePackage.isBlank()) return
        val idleRestored = track.copy(isPlaying = false, hasActiveSession = false)
        lastKnownTrack = idleRestored
        if (!_trackState.value.hasActiveSession) {
            _trackState.value = idleRestored
        }
    }

    fun setListenerConnected(connected: Boolean) {
        listenerConnected = connected
        recomputeActiveState()
    }

    fun setUserSkipOverrideSeconds(seconds: Int) {
        userSkipOverrideSeconds = seconds
        recomputeActiveState()
    }

    fun recordWakeStep(step: String) {
        lastWakePipelineStep = step
        lastWakeCommandTimestampMs = System.currentTimeMillis()
        recomputeActiveState()
    }

    fun setPreferredPackage(packageName: String?) {
        val previous = preferredSourcePackage
        if (!previous.isNullOrBlank() && !previous.equals(packageName, ignoreCase = true)) {
            switchedAwayPackage = previous
            switchedAwayTimestampMs = System.currentTimeMillis()
        }
        preferredSourcePackage = packageName
        if (!packageName.isNullOrBlank()) {
            lastUpdatedByPackage[packageName] = System.currentTimeMillis()
        }
        recomputeActiveState()
    }

    /**
     * Registers a MediaController obtained directly from Stage 1 MediaBrowserService wake
     * without clearing any existing session-manager or notification controllers.
     */
    fun registerWakeController(controller: MediaController) {
        mainHandler.post {
            val pkg = controller.packageName
            if (pkg.isNullOrBlank()) return@post
            notificationTokenControllers[pkg] = controller
            lastUpdatedByPackage[pkg] = System.currentTimeMillis()
            ensureCallbacksRegistered(pkg, controller)
            recomputeActiveState()
        }
    }

    /**
     * Cross-checks AudioManager.isMusicActive during post-command sync when a player has just
     * been woken and its MediaSession state hasn't settled yet.
     */
    fun reconcileAudioManagerTruth() {
        mainHandler.post {
            recomputeActiveState(checkAudioManagerTruth = true)
        }
    }

    /**
     * Returns live status of every active media package (packageName -> isPlaying) for green/amber
     * source dots in MediaHubPopupActivity.
     */
    fun getActiveSessionStates(): Map<String, Boolean> {
        val states = LinkedHashMap<String, Boolean>()
        mergedControllers().forEach { (pkg, ctrl) ->
            val st = ctrl.playbackState?.state
            states[pkg] = st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
        }
        notificationMediaCache.forEach { (pkg, entry) ->
            if (!states.containsKey(pkg)) {
                val labels = entry.actions.mapNotNull { it.title?.toString() }
                states[pkg] = labels.any { it.contains("pause", ignoreCase = true) }
            }
        }
        return states
    }

    fun updateActiveControllers(controllers: List<MediaController>?) {
        mainHandler.post {
            val incoming = LinkedHashMap<String, MediaController>()
            controllers.orEmpty().forEach { controller ->
                val pkg = controller.packageName
                if (!pkg.isNullOrBlank()) {
                    incoming[pkg] = controller
                }
            }

            // Remove only controllers that disappeared from sessionManagerControllers
            val removedKeys = sessionManagerControllers.keys.filter { it !in incoming.keys }
            removedKeys.forEach { pkg ->
                sessionManagerControllers.remove(pkg)
                if (!notificationTokenControllers.containsKey(pkg)) {
                    unregisterCallbacksForPackage(pkg)
                }
            }

            // Add or update only when token changed — never destructively wipe active callbacks
            val now = System.currentTimeMillis()
            incoming.forEach { (pkg, controller) ->
                val prev = sessionManagerControllers[pkg]
                sessionManagerControllers[pkg] = controller
                if (prev == null || prev.sessionToken != controller.sessionToken) {
                    lastUpdatedByPackage[pkg] = now
                    ensureCallbacksRegistered(pkg, controller)
                }
            }

            recomputeActiveState()
        }
    }

    fun syncFromNotifications(notifications: Array<StatusBarNotification>?) {
        mainHandler.post {
            val freshCache = LinkedHashMap<String, CachedNotificationMediaEntry>()
            val freshTokenPkgs = HashSet<String>()
            val now = System.currentTimeMillis()

            notifications.orEmpty().forEach { sbn ->
                val extras = sbn.notification?.extras ?: return@forEach
                val token = extractMediaToken(sbn.notification)
                val isMediaStyle = token != null ||
                    sbn.notification.category == Notification.CATEGORY_TRANSPORT
                if (!isMediaStyle) return@forEach

                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                val actions = sbn.notification.actions?.toList().orEmpty()
                val largeIcon = extractLargeIcon(sbn.notification)
                freshCache[sbn.packageName] = CachedNotificationMediaEntry(
                    packageName = sbn.packageName,
                    title = title,
                    subtitle = text,
                    token = token,
                    actions = actions,
                    largeIcon = largeIcon,
                )

                if (token != null) {
                    freshTokenPkgs += sbn.packageName
                    val existing = notificationTokenControllers[sbn.packageName]
                    if (existing == null || existing.sessionToken != token) {
                        runCatching {
                            val fallbackController = MediaController(context, token)
                            notificationTokenControllers[sbn.packageName] = fallbackController
                            lastUpdatedByPackage[sbn.packageName] = now
                            if (!sessionManagerControllers.containsKey(sbn.packageName)) {
                                ensureCallbacksRegistered(sbn.packageName, fallbackController)
                            }
                        }
                    }
                }
            }

            notificationMediaCache.clear()
            notificationMediaCache.putAll(freshCache)

            // Prune stale notification controllers whose notifications were dismissed (and not in sessionManager)
            val staleNotifPkgs = notificationTokenControllers.keys.filter { pkg ->
                pkg !in freshTokenPkgs && (now - (lastUpdatedByPackage[pkg] ?: 0L)) > WAKE_CONTROLLER_TTL_MS
            }
            staleNotifPkgs.forEach { pkg ->
                notificationTokenControllers.remove(pkg)
                if (!sessionManagerControllers.containsKey(pkg)) {
                    unregisterCallbacksForPackage(pkg)
                }
            }

            recomputeActiveState()
        }
    }

    fun getController(packageName: String? = null): MediaController? {
        val merged = mergedControllers()
        if (!packageName.isNullOrBlank()) {
            return merged[packageName]
        }
        return selectPrimaryController()?.second
    }

    fun getAllControllers(): List<MediaController> = mergedControllers().values.toList()

    fun getNotificationActions(packageName: String): List<Notification.Action> =
        notificationMediaCache[packageName]?.actions.orEmpty()

    fun getMediaControllerCompat(controller: MediaController): MediaControllerCompat? {
        activeCompatControllers[controller.packageName]?.let { existing ->
            if (existing.sessionToken.token == controller.sessionToken) return existing
        }
        return runCatching {
            val compatToken = MediaSessionCompat.Token.fromToken(controller.sessionToken)
            MediaControllerCompat(context, compatToken)
        }.getOrNull()
    }

    fun inspectActiveSession(): SessionDiagnosticSnapshot = _diagnosticState.value

    fun release() {
        mainHandler.post {
            activeCallbacks.keys.toList().forEach { unregisterCallbacksForPackage(it) }
            sessionManagerControllers.clear()
            notificationTokenControllers.clear()
            notificationMediaCache.clear()
            listenerConnected = false
            recomputeActiveState()
        }
    }

    private fun mergedControllers(): Map<String, MediaController> {
        val merged = LinkedHashMap<String, MediaController>()
        notificationTokenControllers.forEach { (pkg, ctrl) -> merged[pkg] = ctrl }
        sessionManagerControllers.forEach { (pkg, ctrl) -> merged[pkg] = ctrl }
        return merged
    }

    private fun ensureCallbacksRegistered(pkg: String, controller: MediaController) {
        val existingToken = registeredTokens[pkg]
        if (existingToken != null && existingToken == controller.sessionToken && activeCallbacks.containsKey(pkg)) {
            return
        }
        unregisterCallbacksForPackage(pkg)

        val cb = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                lastUpdatedByPackage[pkg] = System.currentTimeMillis()
                recomputeActiveState()
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                lastUpdatedByPackage[pkg] = System.currentTimeMillis()
                recomputeActiveState()
            }

            override fun onExtrasChanged(extras: Bundle?) {
                lastUpdatedByPackage[pkg] = System.currentTimeMillis()
                recomputeActiveState()
            }

            override fun onSessionDestroyed() {
                sessionManagerControllers.remove(pkg)
                notificationTokenControllers.remove(pkg)
                unregisterCallbacksForPackage(pkg)
                recomputeActiveState()
            }
        }
        runCatching {
            controller.registerCallback(cb, mainHandler)
            activeCallbacks[pkg] = cb
            registeredTokens[pkg] = controller.sessionToken
        }

        // Also register MediaControllerCompat.Callback for shuffle mode, compat metadata, and compat playback state
        runCatching {
            val compatToken = MediaSessionCompat.Token.fromToken(controller.sessionToken)
            val compat = MediaControllerCompat(context, compatToken)
            val compatCb = object : MediaControllerCompat.Callback() {
                override fun onShuffleModeChanged(shuffleMode: Int) {
                    lastUpdatedByPackage[pkg] = System.currentTimeMillis()
                    recomputeActiveState()
                }

                override fun onMetadataChanged(metadata: MediaMetadataCompat?) {
                    lastUpdatedByPackage[pkg] = System.currentTimeMillis()
                    recomputeActiveState()
                }

                override fun onPlaybackStateChanged(state: PlaybackStateCompat?) {
                    lastUpdatedByPackage[pkg] = System.currentTimeMillis()
                    recomputeActiveState()
                }
            }
            compat.registerCallback(compatCb, mainHandler)
            activeCompatControllers[pkg] = compat
            activeCompatCallbacks[pkg] = compatCb
        }
    }

    private fun unregisterCallbacksForPackage(pkg: String) {
        activeCallbacks.remove(pkg)?.let { cb ->
            runCatching { sessionManagerControllers[pkg]?.unregisterCallback(cb) }
            runCatching { notificationTokenControllers[pkg]?.unregisterCallback(cb) }
        }
        val compat = activeCompatControllers.remove(pkg)
        val compatCb = activeCompatCallbacks.remove(pkg)
        if (compat != null && compatCb != null) {
            runCatching { compat.unregisterCallback(compatCb) }
        }
        registeredTokens.remove(pkg)
    }

    private fun selectPrimaryController(): Pair<String, MediaController>? {
        val merged = mergedControllers()
        if (merged.isEmpty()) return null

        val now = System.currentTimeMillis()
        val candidates = merged.map { (pkg, ctrl) ->
            val st = ctrl.playbackState?.state
            SessionSelectionCandidate(
                packageName = pkg,
                isPlayingOrBuffering = st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING,
                isPaused = st == PlaybackState.STATE_PAUSED,
                lastUpdatedMs = lastUpdatedByPackage[pkg] ?: 0L,
            )
        }

        val chosenPkg = selectPrimaryPackage(
            candidates = candidates,
            preferredPackage = preferredSourcePackage,
            switchedAwayPackage = switchedAwayPackage,
            switchedAwayTimestampMs = switchedAwayTimestampMs,
            nowMs = now,
        ) ?: return null

        val chosenCtrl = merged[chosenPkg] ?: return null
        val chosenState = chosenCtrl.playbackState?.state
        val isChosenActivelyPlaying = chosenState == PlaybackState.STATE_PLAYING || chosenState == PlaybackState.STATE_BUFFERING

        // Active-playing promotion: if another app started playing outside the 15s grace window,
        // promote it to preferredSourcePackage and pause any other playing controller.
        if (isChosenActivelyPlaying && !chosenPkg.equals(preferredSourcePackage, ignoreCase = true)) {
            val previousPreferred = preferredSourcePackage
            preferredSourcePackage = chosenPkg
            if (!previousPreferred.isNullOrBlank()) {
                merged[previousPreferred]?.let { prevCtrl ->
                    if (prevCtrl.playbackState?.state == PlaybackState.STATE_PLAYING) {
                        runCatching { prevCtrl.transportControls.pause() }
                    }
                }
            }
        }

        return chosenPkg to chosenCtrl
    }

    private fun recomputeActiveState(checkAudioManagerTruth: Boolean = false) {
        val selected = selectPrimaryController()
        if (selected != null) {
            val (pkg, controller) = selected
            val state = controller.playbackState
            val meta = controller.metadata
            val notifEntry = notificationMediaCache[pkg]
            val adapter = adapterRegistry.resolveForPackage(pkg)

            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: notifEntry?.title.orEmpty()
            val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: notifEntry?.subtitle.orEmpty()
            val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
            val duration = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)

            val rawState = state?.state ?: PlaybackState.STATE_NONE
            val recentWake = (System.currentTimeMillis() - lastWakeCommandTimestampMs) < AUDIO_TRUTH_WINDOW_MS
            val audioActiveTruth = checkAudioManagerTruth &&
                recentWake &&
                (rawState == PlaybackState.STATE_NONE || rawState == PlaybackState.STATE_PAUSED) &&
                runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)

            val isPlaying = rawState == PlaybackState.STATE_PLAYING ||
                rawState == PlaybackState.STATE_BUFFERING ||
                audioActiveTruth

            val speed = (state?.playbackSpeed ?: 1f).takeIf { it > 0f } ?: 1f
            val basePos = state?.position ?: 0L
            val positionMs = computeLivePositionMs(
                basePositionMs = basePos,
                lastPositionUpdateTimeMs = state?.lastPositionUpdateTime ?: 0L,
                playbackSpeed = speed,
                isPlaying = rawState == PlaybackState.STATE_PLAYING,
                durationMs = duration,
                nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            )

            val artBitmap = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: notifEntry?.largeIcon
            val artKey = if (artBitmap != null) "$pkg|$title|$artist" else lastKnownTrack.artworkKey
            if (artBitmap != null && artKey != null) {
                artworkCache.putArtwork(artKey, artBitmap, sourcePackage = pkg, persistToDisk = true)
            }

            val compat = getMediaControllerCompat(controller)
            val actionsMask = state?.actions ?: 0L
            val notifLabels = notifEntry?.actions?.mapNotNull { it.title?.toString() }.orEmpty()

            val shuffleViaCompat = compat != null &&
                (actionsMask and PlaybackStateCompat.ACTION_SET_SHUFFLE_MODE) != 0L
            val shuffleViaNotif = notifLabels.any { adapter.isShuffleActionTitle(it) }
            val shuffleEnabled = compat?.shuffleMode == PlaybackStateCompat.SHUFFLE_MODE_ALL ||
                compat?.shuffleMode == PlaybackStateCompat.SHUFFLE_MODE_GROUP

            val likeViaCompat = (actionsMask and PlaybackStateCompat.ACTION_SET_RATING) != 0L
            val likeViaNotif = notifLabels.any { adapter.isLikeActionTitle(it) }
            val isLiked = meta?.getRating(MediaMetadata.METADATA_KEY_USER_RATING)?.let {
                it.hasHeart() || it.isThumbUp
            } ?: false

            val raw = MediaTrackState(
                source = adapter.source,
                sourcePackage = pkg,
                title = title,
                artist = artist,
                album = album,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = duration,
                playbackSpeed = speed,
                supportsShuffle = shuffleViaCompat || shuffleViaNotif,
                shuffleEnabled = shuffleEnabled,
                supportsLike = likeViaCompat || likeViaNotif,
                isLiked = isLiked,
                hasActiveSession = true,
                artworkKey = artKey,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
            val normalized = adapter.normalizeTrack(raw, userSkipOverrideSeconds)
            if (normalized.title.isNotBlank() || normalized.sourcePackage.isNotBlank()) {
                lastKnownTrack = normalized
            }
            _trackState.value = normalized
            val discoveryPath = when {
                sessionManagerControllers.containsKey(pkg) -> "MediaSessionManager active controller"
                notifEntry != null -> "Notification EXTRA_MEDIA_SESSION token"
                else -> "MediaBrowser wake controller"
            }
            _diagnosticState.value = SessionDiagnosticSnapshot(
                listenerConnected = listenerConnected,
                activePackage = pkg,
                discoveryPath = discoveryPath,
                playbackStateName = if (audioActiveTruth) {
                    "${playbackStateLabel(rawState)} (AudioManager active)"
                } else {
                    playbackStateLabel(rawState)
                },
                trackTitle = normalized.title,
                trackArtist = normalized.artist,
                supportedActionsMask = actionsMask,
                supportsShuffle = normalized.supportsShuffle,
                supportsLike = normalized.supportsLike,
                notificationActionLabels = notifLabels,
                lastWakePipelineStep = lastWakePipelineStep,
                activeSessionPackages = mergedControllers().keys.toList(),
                capturedAtEpochMs = System.currentTimeMillis(),
            )
            onStateChangedListener?.invoke(normalized)
            return
        }

        // Pure notification fallback if no MediaController token is present
        val notifFallback = notificationMediaCache.values.firstOrNull()
        if (notifFallback != null) {
            val adapter = adapterRegistry.resolveForPackage(notifFallback.packageName)
            val labels = notifFallback.actions.mapNotNull { it.title?.toString() }
            val artKey = if (notifFallback.largeIcon != null) {
                "${notifFallback.packageName}|${notifFallback.title}|${notifFallback.subtitle}".also { key ->
                    artworkCache.putArtwork(key, notifFallback.largeIcon, sourcePackage = notifFallback.packageName)
                }
            } else {
                lastKnownTrack.artworkKey
            }
            val raw = MediaTrackState(
                source = adapter.source,
                sourcePackage = notifFallback.packageName,
                title = notifFallback.title,
                artist = notifFallback.subtitle,
                isPlaying = labels.any { it.contains("pause", ignoreCase = true) },
                supportsShuffle = labels.any { adapter.isShuffleActionTitle(it) },
                supportsLike = labels.any { adapter.isLikeActionTitle(it) },
                hasActiveSession = true,
                artworkKey = artKey,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
            val normalized = adapter.normalizeTrack(raw, userSkipOverrideSeconds)
            if (normalized.title.isNotBlank() || normalized.sourcePackage.isNotBlank()) {
                lastKnownTrack = normalized
            }
            _trackState.value = normalized
            _diagnosticState.value = SessionDiagnosticSnapshot(
                listenerConnected = listenerConnected,
                activePackage = notifFallback.packageName,
                discoveryPath = "Notification metadata/actions fallback",
                playbackStateName = if (normalized.isPlaying) "STATE_PLAYING (inferred)" else "STATE_PAUSED (inferred)",
                trackTitle = normalized.title,
                trackArtist = normalized.artist,
                notificationActionLabels = labels,
                lastWakePipelineStep = lastWakePipelineStep,
                activeSessionPackages = notificationMediaCache.keys.toList(),
                capturedAtEpochMs = System.currentTimeMillis(),
            )
            onStateChangedListener?.invoke(normalized)
            return
        }

        // Idle retention: NEVER wipe the last played track to blank when 0 sessions are active!
        val retainedIdle = retainLastKnownWhenIdle(lastKnownTrack, System.currentTimeMillis())
        _trackState.value = retainedIdle
        _diagnosticState.value = SessionDiagnosticSnapshot(
            listenerConnected = listenerConnected,
            activePackage = retainedIdle.sourcePackage.ifBlank { "None" },
            discoveryPath = if (retainedIdle.title.isNotBlank()) "Idle (retained last played)" else "None",
            playbackStateName = "STATE_IDLE",
            trackTitle = retainedIdle.title,
            trackArtist = retainedIdle.artist,
            lastWakePipelineStep = lastWakePipelineStep,
            capturedAtEpochMs = System.currentTimeMillis(),
        )
        onStateChangedListener?.invoke(retainedIdle)
    }

    @Suppress("DEPRECATION")
    private fun extractMediaToken(notification: Notification): MediaSession.Token? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notification.extras?.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            notification.extras?.getParcelable(Notification.EXTRA_MEDIA_SESSION)
        }
    }

    private fun extractLargeIcon(notification: Notification): Bitmap? {
        return runCatching {
            val icon = notification.getLargeIcon() ?: return null
            val drawable = icon.loadDrawable(context) ?: return null
            val w = drawable.intrinsicWidth.coerceIn(1, 192)
            val h = drawable.intrinsicHeight.coerceIn(1, 192)
            val bmp = createBitmap(w, h)
            val canvas = android.graphics.Canvas(bmp)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    private fun playbackStateLabel(state: Int?): String = when (state) {
        PlaybackState.STATE_PLAYING -> "STATE_PLAYING"
        PlaybackState.STATE_PAUSED -> "STATE_PAUSED"
        PlaybackState.STATE_BUFFERING -> "STATE_BUFFERING"
        PlaybackState.STATE_STOPPED -> "STATE_STOPPED"
        PlaybackState.STATE_FAST_FORWARDING -> "STATE_FAST_FORWARDING"
        PlaybackState.STATE_REWINDING -> "STATE_REWINDING"
        PlaybackState.STATE_ERROR -> "STATE_ERROR"
        else -> "STATE_NONE"
    }

    companion object {
        const val SWITCH_GRACE_PERIOD_MS: Long = 15_000L
        private const val WAKE_CONTROLLER_TTL_MS: Long = 6_000L
        private const val AUDIO_TRUTH_WINDOW_MS: Long = 3_500L

        /**
         * Pure controller selection policy with active-playing promotion and 15-second switch grace:
         * 1. Any non-grace-blocked controller in STATE_PLAYING or STATE_BUFFERING wins immediately.
         * 2. Otherwise prefer [preferredPackage] if present.
         * 3. Otherwise choose the most recently updated active controller.
         */
        fun selectPrimaryPackage(
            candidates: List<SessionSelectionCandidate>,
            preferredPackage: String?,
            switchedAwayPackage: String?,
            switchedAwayTimestampMs: Long,
            nowMs: Long,
        ): String? {
            if (candidates.isEmpty()) return null
            val graceActive = !switchedAwayPackage.isNullOrBlank() &&
                (nowMs - switchedAwayTimestampMs) in 0L until SWITCH_GRACE_PERIOD_MS

            // 1. Actively playing / buffering controller outside 15s switch grace window
            val activePlaying = candidates
                .filter { cand ->
                    cand.isPlayingOrBuffering &&
                        !(graceActive && cand.packageName.equals(switchedAwayPackage, ignoreCase = true))
                }
                .maxByOrNull { it.lastUpdatedMs }
            if (activePlaying != null) {
                return activePlaying.packageName
            }

            // 2. Preferred source package if present
            if (!preferredPackage.isNullOrBlank()) {
                candidates.firstOrNull { it.packageName.equals(preferredPackage, ignoreCase = true) }
                    ?.let { return it.packageName }
            }

            // 3. Most recently updated active controller
            return candidates.maxByOrNull { it.lastUpdatedMs }?.packageName
        }

        /**
         * Computes live playback position extrapolated from lastPositionUpdateTime and clamped to durationMs.
         */
        fun computeLivePositionMs(
            basePositionMs: Long,
            lastPositionUpdateTimeMs: Long,
            playbackSpeed: Float,
            isPlaying: Boolean,
            durationMs: Long,
            nowElapsedRealtimeMs: Long,
        ): Long {
            val safeBase = basePositionMs.coerceAtLeast(0L)
            val raw = if (isPlaying && lastPositionUpdateTimeMs > 0L) {
                val elapsed = (nowElapsedRealtimeMs - lastPositionUpdateTimeMs).coerceAtLeast(0L)
                val safeSpeed = if (playbackSpeed > 0f) playbackSpeed else 1f
                safeBase + (elapsed * safeSpeed).toLong()
            } else {
                safeBase
            }
            return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw.coerceAtLeast(0L)
        }

        /**
         * Pure helper guaranteeing idle sessions preserve the last played track metadata and source
         * while setting isPlaying = false and hasActiveSession = false.
         */
        fun retainLastKnownWhenIdle(lastKnown: MediaTrackState, nowEpochMs: Long): MediaTrackState {
            return lastKnown.copy(
                isPlaying = false,
                hasActiveSession = false,
                updatedAtEpochMs = nowEpochMs,
            )
        }
    }
}
