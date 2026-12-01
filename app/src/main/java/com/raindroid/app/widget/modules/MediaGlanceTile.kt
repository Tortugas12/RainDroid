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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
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
import com.raindroid.app.widget.SwitchMediaSourceActionCallback
import com.raindroid.app.widget.WidgetActionKeys

@Composable
fun MediaGlanceTile(
    appearance: ResolvedCardAppearance,
    track: MediaTrackState,
    artworkBitmap: Bitmap?,
    sleepTimer: SleepTimerState,
    enableShuffle: Boolean,
    enableLike: Boolean,
    modifier: GlanceModifier = GlanceModifier,
) {
    val replayIcon = if (track.skipSeconds >= 30) RainDroidIcons.Replay30 else RainDroidIcons.Replay15
    val forwardIcon = if (track.skipSeconds >= 30) RainDroidIcons.Forward30 else RainDroidIcons.Forward15

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = track.source.displayName,
        iconRes = RainDroidIcons.Play,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (artworkBitmap != null && !artworkBitmap.isRecycled) {
                Image(
                    provider = ImageProvider(artworkBitmap),
                    contentDescription = track.album.ifBlank { track.title },
                    modifier = GlanceModifier
                        .size(40.dp)
                        .cornerRadius(8.dp),
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = track.title.ifBlank { "Tap Play or switch source" },
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = (13f * appearance.textScale.multiplier).sp,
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
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(8.dp)
                    .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.2f)))
                    .clickable(actionRunCallback<SwitchMediaSourceActionCallback>())
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text(
                    text = track.source.displayName.take(8),
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.accentArgb.toGlanceColorProvider(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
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
                sizeDp = 24,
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
            Row(
                modifier = GlanceModifier
                    .clickable(actionRunCallback<CycleSleepTimerActionCallback>())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(RainDroidIcons.SleepTimer),
                    contentDescription = "Sleep Timer",
                    colorFilter = ColorFilter.tint(
                        (if (sleepTimer.isActive) appearance.accentArgb else appearance.mutedTextArgb).toGlanceColorProvider(),
                    ),
                    modifier = GlanceModifier.size(16.dp),
                )
                val remaining = sleepTimer.remainingMinutes(System.currentTimeMillis())
                if (remaining > 0) {
                    Spacer(modifier = GlanceModifier.width(3.dp))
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

@Composable
private fun MediaIconButton(
    iconRes: Int,
    tintArgb: Int,
    command: MediaTransportCommand,
    contentDescription: String,
    sizeDp: Int = 20,
) {
    Box(
        modifier = GlanceModifier
            .clickable(
                actionRunCallback<MediaTransportActionCallback>(
                    actionParametersOf(WidgetActionKeys.MEDIA_COMMAND to command.name),
                ),
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(tintArgb.toGlanceColorProvider()),
            modifier = GlanceModifier.size(sizeDp.dp),
        )
    }
}
