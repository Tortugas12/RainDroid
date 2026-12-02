package com.raindroid.app.widget.modules

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.media.MediaTrackState
import com.raindroid.app.media.MediaTransportCommand
import com.raindroid.app.media.SleepTimerState
import com.raindroid.app.widget.CycleSleepTimerActionCallback
import com.raindroid.app.widget.MediaTransportActionCallback
import com.raindroid.app.widget.OpenActiveMediaAppActionCallback
import com.raindroid.app.widget.OpenMediaHubActionCallback
import com.raindroid.app.widget.VolumeStepActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import java.util.Locale

@Composable
fun MediaGlanceTile(
    appearance: ResolvedCardAppearance,
    track: MediaTrackState,
    artworkBitmap: Bitmap?,
    blurredBackdropBitmap: Bitmap?,
    sleepTimer: SleepTimerState,
    enableShuffle: Boolean,
    enableLike: Boolean,
    appWidgetId: Int,
    isWideOrTall: Boolean,
    modifier: GlanceModifier = GlanceModifier,
) {
    val replayIcon = if (track.skipSeconds >= 30) RainDroidIcons.Replay30 else RainDroidIcons.Replay15
    val forwardIcon = if (track.skipSeconds >= 30) RainDroidIcons.Forward30 else RainDroidIcons.Forward15
    val artSizeDp = if (isWideOrTall) 52.dp else 40.dp
    val openMediaHubAction = actionRunCallback<OpenMediaHubActionCallback>(
        actionParametersOf(WidgetActionKeys.APP_WIDGET_ID to appWidgetId),
    )

    val hasBackdrop = blurredBackdropBitmap != null && !blurredBackdropBitmap.isRecycled && isWideOrTall
    val contentBlock: @Composable (GlanceModifier) -> Unit = { containerMod ->
        RainGlanceTileContainer(
            appearance = if (hasBackdrop) {
                appearance.copy(backgroundArgb = ColorMath.withAlpha(appearance.backgroundArgb, 0.35f))
            } else {
                appearance
            },
            defaultTitle = track.source.displayName,
            iconRes = RainDroidIcons.Play,
            modifier = containerMod,
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Tapping Artwork + Title/Artist launches the active/last-played media app
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionRunCallback<OpenActiveMediaAppActionCallback>()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (artworkBitmap != null && !artworkBitmap.isRecycled) {
                        Image(
                            provider = ImageProvider(artworkBitmap),
                            contentDescription = track.album.ifBlank { track.title },
                            modifier = GlanceModifier
                                .size(artSizeDp)
                                .cornerRadius(10.dp),
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                    }
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = track.title.ifBlank { "Ready to Play" },
                            maxLines = 1,
                            style = TextStyle(
                                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                                fontSize = ((if (isWideOrTall) 14f else 13f) * appearance.textScale.multiplier).sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                        Text(
                            text = track.artist.ifBlank { track.source.displayName },
                            maxLines = 1,
                            style = TextStyle(
                                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                fontSize = (11f * appearance.textScale.multiplier).sp,
                                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.width(6.dp))

                // Source Pill -> Opens Floating Media Hub & Source Picker Popup
                Text(
                    text = track.source.displayName.take(10),
                    maxLines = 1,
                    modifier = GlanceModifier
                        .cornerRadius(10.dp)
                        .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.22f)))
                        .clickable(openMediaHubAction)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = TextStyle(
                        color = appearance.accentArgb.toGlanceColorProvider(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            if (track.durationMs > 0L) {
                Spacer(modifier = GlanceModifier.height(6.dp))
                LinearProgressIndicator(
                    progress = track.progressFraction,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = appearance.accentArgb.toGlanceColorProvider(),
                    backgroundColor = ColorMath.withAlpha(appearance.onSurfaceArgb, 0.16f).toGlanceColorProvider(),
                )
                if (isWideOrTall) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        Text(
                            text = formatGlanceMs(track.positionMs),
                            style = TextStyle(
                                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                fontSize = 9.sp,
                            ),
                        )
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        Text(
                            text = formatGlanceMs(track.durationMs),
                            style = TextStyle(
                                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                fontSize = 9.sp,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (enableShuffle && track.supportsShuffle) {
                    MediaIconButton(
                        iconRes = RainDroidIcons.Shuffle,
                        tintArgb = if (track.shuffleEnabled) appearance.accentArgb else appearance.mutedTextArgb,
                        command = MediaTransportCommand.TOGGLE_SHUFFLE,
                        contentDescription = "Shuffle",
                    )
                }
                MediaIconButton(
                    iconRes = if (track.supportsSkipSeconds) replayIcon else RainDroidIcons.SkipPrev,
                    tintArgb = appearance.onSurfaceArgb,
                    command = if (track.supportsSkipSeconds) MediaTransportCommand.SKIP_BACKWARD else MediaTransportCommand.PREVIOUS,
                    contentDescription = "Previous",
                )
                MediaIconButton(
                    iconRes = if (track.isPlaying) RainDroidIcons.Pause else RainDroidIcons.Play,
                    tintArgb = appearance.accentArgb,
                    command = MediaTransportCommand.PLAY_PAUSE,
                    contentDescription = if (track.isPlaying) "Pause" else "Play",
                    sizeDp = if (isWideOrTall) 26 else 24,
                )
                MediaIconButton(
                    iconRes = if (track.supportsSkipSeconds) forwardIcon else RainDroidIcons.SkipNext,
                    tintArgb = appearance.onSurfaceArgb,
                    command = if (track.supportsSkipSeconds) MediaTransportCommand.SKIP_FORWARD else MediaTransportCommand.NEXT,
                    contentDescription = "Next",
                )
                if (enableLike && track.supportsLike) {
                    MediaIconButton(
                        iconRes = if (track.isLiked) RainDroidIcons.HeartFilled else RainDroidIcons.HeartOutline,
                        tintArgb = if (track.isLiked) appearance.accentArgb else appearance.mutedTextArgb,
                        command = MediaTransportCommand.TOGGLE_LIKE,
                        contentDescription = "Like",
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isWideOrTall) {
                        Image(
                            provider = ImageProvider(RainDroidIcons.VolumeDown),
                            contentDescription = "Volume Down",
                            colorFilter = ColorFilter.tint(appearance.mutedTextArgb.toGlanceColorProvider()),
                            modifier = GlanceModifier
                                .size(22.dp)
                                .clickable(
                                    actionRunCallback<VolumeStepActionCallback>(
                                        actionParametersOf(WidgetActionKeys.VOLUME_DIRECTION to -1),
                                    ),
                                )
                                .padding(3.dp),
                        )
                        Image(
                            provider = ImageProvider(RainDroidIcons.VolumeUp),
                            contentDescription = "Volume Up",
                            colorFilter = ColorFilter.tint(appearance.mutedTextArgb.toGlanceColorProvider()),
                            modifier = GlanceModifier
                                .size(22.dp)
                                .clickable(
                                    actionRunCallback<VolumeStepActionCallback>(
                                        actionParametersOf(WidgetActionKeys.VOLUME_DIRECTION to 1),
                                    ),
                                )
                                .padding(3.dp),
                        )
                        MediaIconButton(
                            iconRes = RainDroidIcons.AudioOutput,
                            tintArgb = appearance.mutedTextArgb,
                            command = MediaTransportCommand.OPEN_AUDIO_OUTPUT,
                            contentDescription = "Audio Output",
                            sizeDp = 18,
                        )
                    }

                    Image(
                        provider = ImageProvider(RainDroidIcons.SleepTimer),
                        contentDescription = "Sleep Timer",
                        colorFilter = ColorFilter.tint(
                            (if (sleepTimer.isActive) appearance.accentArgb else appearance.mutedTextArgb).toGlanceColorProvider(),
                        ),
                        modifier = GlanceModifier
                            .size(22.dp)
                            .clickable(actionRunCallback<CycleSleepTimerActionCallback>())
                            .padding(3.dp),
                    )
                    val remaining = sleepTimer.remainingMinutes(System.currentTimeMillis())
                    if (remaining > 0) {
                        Text(
                            text = "${remaining}m",
                            style = TextStyle(
                                color = appearance.accentArgb.toGlanceColorProvider(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }

    if (hasBackdrop && blurredBackdropBitmap != null) {
        Box(modifier = modifier) {
            Image(
                provider = ImageProvider(blurredBackdropBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(appearance.cornerRadiusDp.dp),
            )
            contentBlock(GlanceModifier.fillMaxSize())
        }
    } else {
        contentBlock(modifier)
    }
}

@Composable
private fun MediaIconButton(
    iconRes: Int,
    tintArgb: Int,
    command: MediaTransportCommand,
    contentDescription: String,
    sizeDp: Int = 24,
) {
    Image(
        provider = ImageProvider(iconRes),
        contentDescription = contentDescription,
        colorFilter = ColorFilter.tint(tintArgb.toGlanceColorProvider()),
        modifier = GlanceModifier
            .size((sizeDp + 6).dp)
            .clickable(
                actionRunCallback<MediaTransportActionCallback>(
                    actionParametersOf(WidgetActionKeys.MEDIA_COMMAND to command.name),
                ),
            )
            .padding(3.dp),
    )
}

private fun formatGlanceMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
