package com.raindroid.app.widget.modules

import android.content.Context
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
import com.raindroid.app.widget.MediaTransportActionCallback
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetDirectIntents

@Composable
fun MediaGlanceTile(
    appearance: ResolvedCardAppearance,
    track: MediaTrackState,
    artworkBitmap: Bitmap?,
    blurredBackdropBitmap: Bitmap?,
    appWidgetId: Int,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val openMediaHubAction = WidgetDirectIntents.openMediaHub(appContext, appWidgetId)
    val playPauseAction = actionRunCallback<MediaTransportActionCallback>(
        actionParametersOf(WidgetActionKeys.MEDIA_COMMAND to MediaTransportCommand.PLAY_PAUSE.name),
    )
    val prevAction = actionRunCallback<MediaTransportActionCallback>(
        actionParametersOf(WidgetActionKeys.MEDIA_COMMAND to MediaTransportCommand.PREVIOUS.name),
    )
    val nextAction = actionRunCallback<MediaTransportActionCallback>(
        actionParametersOf(WidgetActionKeys.MEDIA_COMMAND to MediaTransportCommand.NEXT.name),
    )
    val statusText = if (track.isPlaying) "Playing" else "Paused"
    val sourcePillText = "${track.source.displayName.take(12)} · $statusText"
    val hasBackdrop = blurredBackdropBitmap != null && !blurredBackdropBitmap.isRecycled
    val progressFraction = if (track.durationMs > 0L) {
        (track.positionMs.toFloat() / track.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val titleSp = (14f * metrics.scaleFactor).coerceIn(12f, 16f) * appearance.textScale.multiplier
    val artistSp = (11f * metrics.scaleFactor).coerceIn(10f, 12.5f) * appearance.textScale.multiplier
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
            when {
                metrics.isSquareOrTall -> {
                    val sqArtSize = if (metrics.innerHeightDp >= 130f) 56.dp else 48.dp
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(openMediaHubAction),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        MediaArtworkThumb(
                            artworkBitmap = artworkBitmap,
                            showIcons = appearance.showIcons,
                            accentArgb = appearance.accentArgb,
                            contentDescription = track.album.ifBlank { track.title },
                            sizeDp = sqArtSize,
                        )
                    }
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .clickable(openMediaHubAction),
                        ) {
                            Text(
                                text = track.title.ifBlank { "Ready to Play" },
                                maxLines = 1,
                                style = TextStyle(
                                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                                    fontSize = (13.5f * appearance.textScale.multiplier).sp,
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
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        MediaPlayPauseButton(
                            isPlaying = track.isPlaying,
                            accentArgb = appearance.accentArgb,
                            btnInk = btnInk,
                            sizeDp = 38.dp,
                            iconSizeDp = 18.dp,
                            onClick = playPauseAction,
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = progressFraction,
                        modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                        color = appearance.accentArgb.toGlanceColorProvider(),
                        backgroundColor = ColorMath.withAlpha(appearance.onSurfaceArgb, 0.16f).toGlanceColorProvider(),
                    )
                }

                metrics.isWideCard && !metrics.isUltraCompactHeight -> {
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
                            MediaArtworkThumb(
                                artworkBitmap = artworkBitmap,
                                showIcons = appearance.showIcons,
                                accentArgb = appearance.accentArgb,
                                contentDescription = track.album.ifBlank { track.title },
                                sizeDp = 48.dp,
                            )
                            Spacer(modifier = GlanceModifier.width(10.dp))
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
                                Text(
                                    text = track.artist.ifBlank { track.source.displayName },
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                        fontSize = artistSp.sp,
                                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                    ),
                                )
                                Spacer(modifier = GlanceModifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = sourcePillText,
                                        maxLines = 1,
                                        modifier = GlanceModifier
                                            .cornerRadius(9.dp)
                                            .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.24f)))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                        style = TextStyle(
                                            color = appearance.accentArgb.toGlanceColorProvider(),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                        ),
                                    )
                                }
                                Spacer(modifier = GlanceModifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = progressFraction,
                                    modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                                    color = appearance.accentArgb.toGlanceColorProvider(),
                                    backgroundColor = ColorMath.withAlpha(appearance.onSurfaceArgb, 0.16f).toGlanceColorProvider(),
                                )
                            }
                        }

                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Box(
                            modifier = GlanceModifier
                                .size(32.dp)
                                .cornerRadius(16.dp)
                                .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.10f)))
                                .clickable(prevAction),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                provider = ImageProvider(RainDroidIcons.SkipPrev),
                                contentDescription = "Previous",
                                colorFilter = ColorFilter.tint(appearance.onSurfaceArgb.toGlanceColorProvider()),
                                modifier = GlanceModifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        MediaPlayPauseButton(
                            isPlaying = track.isPlaying,
                            accentArgb = appearance.accentArgb,
                            btnInk = btnInk,
                            sizeDp = 40.dp,
                            iconSizeDp = 20.dp,
                            onClick = playPauseAction,
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .size(32.dp)
                                .cornerRadius(16.dp)
                                .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.10f)))
                                .clickable(nextAction),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                provider = ImageProvider(RainDroidIcons.SkipNext),
                                contentDescription = "Next",
                                colorFilter = ColorFilter.tint(appearance.onSurfaceArgb.toGlanceColorProvider()),
                                modifier = GlanceModifier.size(16.dp),
                            )
                        }
                    }
                }

                else -> {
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
                            MediaArtworkThumb(
                                artworkBitmap = artworkBitmap,
                                showIcons = appearance.showIcons,
                                accentArgb = appearance.accentArgb,
                                contentDescription = track.album.ifBlank { track.title },
                                sizeDp = 32.dp,
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Text(
                                text = track.title.ifBlank { "Ready to Play" },
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight(),
                                style = TextStyle(
                                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                                    fontSize = (13f * appearance.textScale.multiplier).sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        MediaPlayPauseButton(
                            isPlaying = track.isPlaying,
                            accentArgb = appearance.accentArgb,
                            btnInk = btnInk,
                            sizeDp = 32.dp,
                            iconSizeDp = 16.dp,
                            onClick = playPauseAction,
                        )
                    }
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

@Composable
private fun MediaArtworkThumb(
    artworkBitmap: Bitmap?,
    showIcons: Boolean,
    accentArgb: Int,
    contentDescription: String,
    sizeDp: androidx.compose.ui.unit.Dp,
) {
    if (artworkBitmap != null && !artworkBitmap.isRecycled) {
        Image(
            provider = ImageProvider(artworkBitmap),
            contentDescription = contentDescription,
            modifier = GlanceModifier
                .size(sizeDp)
                .cornerRadius(12.dp),
        )
    } else if (showIcons) {
        Box(
            modifier = GlanceModifier
                .size(sizeDp)
                .cornerRadius(12.dp)
                .background(Color(ColorMath.withAlpha(accentArgb, 0.18f))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(RainDroidIcons.Play),
                contentDescription = null,
                colorFilter = ColorFilter.tint(accentArgb.toGlanceColorProvider()),
                modifier = GlanceModifier.size((sizeDp.value * 0.45f).dp),
            )
        }
    }
}

@Composable
private fun MediaPlayPauseButton(
    isPlaying: Boolean,
    accentArgb: Int,
    btnInk: Int,
    sizeDp: androidx.compose.ui.unit.Dp,
    iconSizeDp: androidx.compose.ui.unit.Dp,
    onClick: androidx.glance.action.Action,
) {
    Box(
        modifier = GlanceModifier
            .size(sizeDp)
            .cornerRadius(sizeDp / 2)
            .background(Color(accentArgb))
            .clickable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(if (isPlaying) RainDroidIcons.Pause else RainDroidIcons.Play),
            contentDescription = if (isPlaying) "Pause" else "Play",
            colorFilter = ColorFilter.tint(btnInk.toGlanceColorProvider()),
            modifier = GlanceModifier.size(iconSizeDp),
        )
    }
}
