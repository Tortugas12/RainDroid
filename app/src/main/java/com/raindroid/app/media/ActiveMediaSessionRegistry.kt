package com.raindroid.app.media

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.StatusBarNotification
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CachedNotificationMediaEntry(
    val packageName: String,
    val title: String,
    val subtitle: String,
    val token: MediaSession.Token?,
    val actions: List<Notification.Action>,
    val largeIcon: Bitmap?,
)

/**
 * Dual-path active media session tracker with persistent last-played state retention:
 * 1) Primary: MediaSessionManager active MediaController list on mainHandler.
 * 2) Fallback: StatusBarNotification EXTRA_MEDIA_SESSION token + notification actions/metadata.
 * 3) Idle retention: Never wipes track metadata to blank when 0 sessions are active; retains
 *    lastKnownTrack with isPlaying = false, hasActiveSession = false so Play resumes cleanly.
 */
class ActiveMediaSessionRegistry(
    private val context: Context,
    private val adapterRegistry: MediaSourceAdapterRegistry,
    private val artworkCache: LiveMediaArtworkCache,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeControllers = LinkedHashMap<String, MediaController>()
    private val activeCallbacks = HashMap<String, MediaController.Callback>()
    private val notificationMediaCache = LinkedHashMap<String, CachedNotificationMediaEntry>()

    @Volatile
    private var listenerConnected: Boolean = false

    @Volatile
    private var preferredSourcePackage: String? = null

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
        recomputeActiveState()
    }

    fun setPreferredPackage(packageName: String?) {
        preferredSourcePackage = packageName
        recomputeActiveState()
    }

    /**
     * Returns live status of every active media package (packageName -> isPlaying) for green/amber
     * source dots in MediaHubPopupActivity.
     */
    fun getActiveSessionStates(): Map<String, Boolean> {
        val states = LinkedHashMap<String, Boolean>()
        activeControllers.forEach { (pkg, ctrl) ->
            states[pkg] = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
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
            clearCallbacks()
            activeControllers.clear()
            controllers.orEmpty().forEach { controller ->
                val pkg = controller.packageName
                if (pkg.isNullOrBlank()) return@forEach
                activeControllers[pkg] = controller
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        recomputeActiveState()
                    }

                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        recomputeActiveState()
                    }

                    override fun onSessionDestroyed() {
                        activeControllers.remove(pkg)
                        activeCallbacks.remove(pkg)
                        recomputeActiveState()
                    }
                }
                runCatching {
                    controller.registerCallback(cb, mainHandler)
                    activeCallbacks[pkg] = cb
                }
            }
            recomputeActiveState()
        }
    }

    fun syncFromNotifications(notifications: Array<StatusBarNotification>?) {
        mainHandler.post {
            notificationMediaCache.clear()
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
                notificationMediaCache[sbn.packageName] = CachedNotificationMediaEntry(
                    packageName = sbn.packageName,
                    title = title,
                    subtitle = text,
                    token = token,
                    actions = actions,
                    largeIcon = largeIcon,
                )

                if (token != null && !activeControllers.containsKey(sbn.packageName)) {
                    runCatching {
                        val fallbackController = MediaController(context, token)
                        activeControllers[sbn.packageName] = fallbackController
                    }
                }
            }
            recomputeActiveState()
        }
    }

    fun getController(packageName: String? = null): MediaController? {
        if (!packageName.isNullOrBlank()) {
            return activeControllers[packageName]
        }
        return selectPrimaryController()?.second
    }

    fun getAllControllers(): List<MediaController> = activeControllers.values.toList()

    fun getNotificationActions(packageName: String): List<Notification.Action> =
        notificationMediaCache[packageName]?.actions.orEmpty()

    fun getMediaControllerCompat(controller: MediaController): MediaControllerCompat? {
        return runCatching {
            val compatToken = MediaSessionCompat.Token.fromToken(controller.sessionToken)
            MediaControllerCompat(context, compatToken)
        }.getOrNull()
    }

    fun inspectActiveSession(): SessionDiagnosticSnapshot = _diagnosticState.value

    fun release() {
        mainHandler.post {
            clearCallbacks()
            activeControllers.clear()
            notificationMediaCache.clear()
            listenerConnected = false
            recomputeActiveState()
        }
    }

    private fun clearCallbacks() {
        activeCallbacks.forEach { (pkg, cb) ->
            runCatching { activeControllers[pkg]?.unregisterCallback(cb) }
        }
        activeCallbacks.clear()
    }

    private fun selectPrimaryController(): Pair<String, MediaController>? {
        val preferred = preferredSourcePackage
        if (!preferred.isNullOrBlank()) {
            activeControllers[preferred]?.let { return preferred to it }
        }
        activeControllers.entries.firstOrNull { (_, ctrl) ->
            ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        }?.let { return it.key to it.value }

        activeControllers.entries.firstOrNull { (_, ctrl) ->
            val st = ctrl.playbackState?.state
            st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
        }?.let { return it.key to it.value }

        return activeControllers.entries.firstOrNull()?.let { it.key to it.value }
    }

    private fun recomputeActiveState() {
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
            val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            val isPlaying = state?.state == PlaybackState.STATE_PLAYING
            val speed = (state?.playbackSpeed ?: 1f).takeIf { it > 0f } ?: 1f
            val basePos = state?.position ?: 0L
            val positionMs = if (isPlaying && state.lastPositionUpdateTime > 0L) {
                val elapsed = (android.os.SystemClock.elapsedRealtime() - state.lastPositionUpdateTime).coerceAtLeast(0L)
                (basePos + (elapsed * speed).toLong()).coerceAtLeast(0L)
            } else {
                basePos.coerceAtLeast(0L)
            }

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
                durationMs = duration.coerceAtLeast(0L),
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
            _diagnosticState.value = SessionDiagnosticSnapshot(
                listenerConnected = listenerConnected,
                activePackage = pkg,
                discoveryPath = if (notifEntry != null && activeCallbacks[pkg] == null) {
                    "Notification EXTRA_MEDIA_SESSION fallback"
                } else {
                    "MediaSessionManager active controller"
                },
                playbackStateName = playbackStateLabel(state?.state),
                trackTitle = normalized.title,
                trackArtist = normalized.artist,
                supportedActionsMask = actionsMask,
                supportsShuffle = normalized.supportsShuffle,
                supportsLike = normalized.supportsLike,
                notificationActionLabels = notifLabels,
                lastWakePipelineStep = lastWakePipelineStep,
                activeSessionPackages = activeControllers.keys.toList(),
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
