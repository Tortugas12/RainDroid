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
import com.raindroid.app.widget.MediaTransportActionCallback
import com.raindroid.app.widget.OpenMediaHubActionCallback
import com.raindroid.app.widget.TileHeightTier
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetActionKeys

@Composable
fun MediaGlanceTile(
    appearance: ResolvedCardAppearance,
    track: MediaTrackState,
    artworkBitmap: Bitmap?,
    blurredBackdropBitmap: Bitmap?,
    appWidgetId: Int,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    modifier: GlanceModifier = GlanceModifier,
) {
    val openMediaHubAction = actionRunCallback<OpenMediaHubActionCallback>(
        actionParametersOf(WidgetActionKeys.APP_WIDGET_ID to appWidgetId),
    )
    val playPauseAction = actionRunCallback<MediaTransportActionCallback>(
        actionParametersOf(WidgetActionKeys.MEDIA_COMMAND to MediaTransportCommand.PLAY_PAUSE.name),
    )
    val statusText = if (track.isPlaying) "Playing" else "Paused"
    val sourcePillText = "${track.source.displayName.take(12)} · $statusText"
    val hasBackdrop = blurredBackdropBitmap != null && !blurredBackdropBitmap.isRecycled

    val artSize = when (sizeClass.heightTier) {
        TileHeightTier.COMPACT -> 34.dp
        TileHeightTier.STANDARD -> 48.dp
        TileHeightTier.TALL -> 54.dp
    }
    val titleSp = when (sizeClass.heightTier) {
        TileHeightTier.COMPACT -> 13f
        TileHeightTier.STANDARD -> 14.5f
        TileHeightTier.TALL -> 16f
    } * appearance.textScale.multiplier
    val artistSp = (if (sizeClass.isTallHeight) 12f else 11f) * appearance.textScale.multiplier
    val btnSize = if (sizeClass.isCompactHeight) 32.dp else 42.dp
    val cornerR = if (sizeClass.isCompactHeight) 16.dp else 21.dp
    val btnIconSize = if (sizeClass.isCompactHeight) 16.dp else 20.dp
    val btnInk = if (androidx.core.graphics.ColorUtils.calculateLuminance(appearance.accentArgb) > 0.45) {
        0xFF0F172A.toInt()
    } else {
        0xFFF8FAFC.toInt()
    }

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
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(openMediaHubAction),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (artworkBitmap != null && !artworkBitmap.isRecycled) {
                        Image(
                            provider = ImageProvider(artworkBitmap),
                            contentDescription = track.album.ifBlank { track.title },
                            modifier = GlanceModifier
                                .size(artSize)
                                .cornerRadius(11.dp),
                        )
                        Spacer(modifier = GlanceModifier.width(10.dp))
                    } else if (appearance.showIcons) {
                        Box(
                            modifier = GlanceModifier
                                .size(if (sizeClass.isCompactHeight) 32.dp else 40.dp)
                                .cornerRadius(11.dp)
                                .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.18f))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                provider = ImageProvider(RainDroidIcons.Play),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                                modifier = GlanceModifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(10.dp))
                    }

                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = track.title.ifBlank { "Ready to Play" },
                            maxLines = 1,
                            style = TextStyle(
                                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                                fontSize = titleSp.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                        if (!sizeClass.isCompactHeight) {
                            Text(
                                text = track.artist.ifBlank { track.source.displayName },
                                maxLines = 1,
                                style = TextStyle(
                                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                    fontSize = artistSp.sp,
                                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                            Spacer(modifier = GlanceModifier.height(4.dp))
                            Text(
                                text = sourcePillText,
                                maxLines = 1,
                                modifier = GlanceModifier
                                    .cornerRadius(9.dp)
                                    .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.24f)))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                style = TextStyle(
                                    color = appearance.accentArgb.toGlanceColorProvider(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.width(10.dp))
                Box(
                    modifier = GlanceModifier
                        .size(btnSize)
                        .cornerRadius(cornerR)
                        .background(Color(appearance.accentArgb))
                        .clickable(playPauseAction),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(if (track.isPlaying) RainDroidIcons.Pause else RainDroidIcons.Play),
                        contentDescription = if (track.isPlaying) "Pause" else "Play",
                        colorFilter = ColorFilter.tint(btnInk.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(btnIconSize),
                    )
                }
            }
        }
    }

    if (hasBackdrop) {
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
