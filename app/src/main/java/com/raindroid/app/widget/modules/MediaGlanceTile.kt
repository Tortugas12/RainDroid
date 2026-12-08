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
    tileId: String = "",
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val openMediaHubAction = WidgetDirectIntents.openMediaHub(appContext, appWidgetId, tileId)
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

    val effectiveAppearance = if (hasBackdrop) {
        appearance.copy(
            backgroundArgb = ColorMath.withAlpha(appearance.backgroundArgb, 0.08f),
            onSurfaceArgb = 0xFFF8FAFC.toInt(),
            mutedTextArgb = 0xFFD1D5DB.toInt(),
        )
    } else {
        appearance
    }

    val titleSp = (14f * metrics.scaleFactor).coerceIn(12f, 16f) * effectiveAppearance.textScale.multiplier
    val artistSp = (11f * metrics.scaleFactor).coerceIn(10f, 12.5f) * effectiveAppearance.textScale.multiplier
    val btnInk = if (androidx.core.graphics.ColorUtils.calculateLuminance(effectiveAppearance.accentArgb) > 0.45) {
        0xFF0F172A.toInt()
    } else {
        0xFFF8FAFC.toInt()
    }

    val contentBlock: @Composable (GlanceModifier) -> Unit = { containerMod ->
        RainGlanceTileContainer(
            appearance = effectiveAppearance,
            defaultTitle = track.source.displayName,
            iconRes = RainDroidIcons.Play,
            modifier = containerMod,
        ) {
            when {
                metrics.isSquareOrTall -> {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(openMediaHubAction),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!hasBackdrop) {
                            MediaArtworkThumb(
                                artworkBitmap = artworkBitmap,
                                showIcons = effectiveAppearance.showIcons,
                                accentArgb = effectiveAppearance.accentArgb,
                                contentDescription = track.album.ifBlank { track.title },
                                sizeDp = 52.dp,
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                        }
                        Text(
                            text = sourcePillText,
                            maxLines = 1,
                            modifier = GlanceModifier
                                .cornerRadius(9.dp)
                                .background(Color(ColorMath.withAlpha(effectiveAppearance.accentArgb, 0.24f)))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            style = TextStyle(
                                color = effectiveAppearance.accentArgb.toGlanceColorProvider(),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                    }
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(openMediaHubAction),
                    ) {
                        Text(
                            text = track.title.ifBlank { "Ready to Play" },
                            maxLines = 1,
                            style = TextStyle(
                                color = effectiveAppearance.onSurfaceArgb.toGlanceColorProvider(),
                                fontSize = (13.5f * effectiveAppearance.textScale.multiplier).sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                        Text(
                            text = track.artist.ifBlank { track.source.displayName },
                            maxLines = 1,
                            style = TextStyle(
                                color = effectiveAppearance.mutedTextArgb.toGlanceColorProvider(),
                                fontSize = (11f * effectiveAppearance.textScale.multiplier).sp,
                                fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MediaTransportSkipButton(
                            iconRes = RainDroidIcons.SkipPrev,
                            contentDescription = "Previous",
                            sizeDp = 32.dp,
                            iconSizeDp = 16.dp,
                            inkArgb = effectiveAppearance.onSurfaceArgb,
                            onClick = prevAction,
                        )
                        Spacer(modifier = GlanceModifier.width(10.dp))
                        MediaPlayPauseButton(
                            isPlaying = track.isPlaying,
                            accentArgb = effectiveAppearance.accentArgb,
                            btnInk = btnInk,
                            sizeDp = 40.dp,
                            iconSizeDp = 20.dp,
                            onClick = playPauseAction,
                        )
                        Spacer(modifier = GlanceModifier.width(10.dp))
                        MediaTransportSkipButton(
                            iconRes = RainDroidIcons.SkipNext,
                            contentDescription = "Next",
                            sizeDp = 32.dp,
                            iconSizeDp = 16.dp,
                            inkArgb = effectiveAppearance.onSurfaceArgb,
                            onClick = nextAction,
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = progressFraction,
                        modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                        color = effectiveAppearance.accentArgb.toGlanceColorProvider(),
                        backgroundColor = ColorMath.withAlpha(effectiveAppearance.onSurfaceArgb, 0.18f).toGlanceColorProvider(),
                    )
                }

                metrics.isWideCard && metrics.isTallHeight -> {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(openMediaHubAction),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MediaArtworkThumb(
                            artworkBitmap = artworkBitmap,
                            showIcons = effectiveAppearance.showIcons,
                            accentArgb = effectiveAppearance.accentArgb,
                            contentDescription = track.album.ifBlank { track.title },
                            sizeDp = 68.dp,
                        )
                        Spacer(modifier = GlanceModifier.width(10.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = track.title.ifBlank { "Ready to Play" },
                                maxLines = 1,
                                style = TextStyle(
                                    color = effectiveAppearance.onSurfaceArgb.toGlanceColorProvider(),
                                    fontSize = titleSp.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                            Text(
                                text = track.artist.ifBlank { track.source.displayName },
                                maxLines = 1,
                                style = TextStyle(
                                    color = effectiveAppearance.mutedTextArgb.toGlanceColorProvider(),
                                    fontSize = artistSp.sp,
                                    fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                            Spacer(modifier = GlanceModifier.height(4.dp))
                            Text(
                                text = sourcePillText,
                                maxLines = 1,
                                modifier = GlanceModifier
                                    .cornerRadius(9.dp)
                                    .background(Color(ColorMath.withAlpha(effectiveAppearance.accentArgb, 0.24f)))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                style = TextStyle(
                                    color = effectiveAppearance.accentArgb.toGlanceColorProvider(),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                        }
                    }
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    LinearProgressIndicator(
                        progress = progressFraction,
                        modifier = GlanceModifier.fillMaxWidth().height(3.5.dp),
                        color = effectiveAppearance.accentArgb.toGlanceColorProvider(),
                        backgroundColor = ColorMath.withAlpha(effectiveAppearance.onSurfaceArgb, 0.18f).toGlanceColorProvider(),
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MediaTransportSkipButton(
                            iconRes = RainDroidIcons.SkipPrev,
                            contentDescription = "Previous",
                            sizeDp = 36.dp,
                            iconSizeDp = 18.dp,
                            inkArgb = effectiveAppearance.onSurfaceArgb,
                            onClick = prevAction,
                        )
                        Spacer(modifier = GlanceModifier.width(12.dp))
                        MediaPlayPauseButton(
                            isPlaying = track.isPlaying,
                            accentArgb = effectiveAppearance.accentArgb,
                            btnInk = btnInk,
                            sizeDp = 44.dp,
                            iconSizeDp = 22.dp,
                            onClick = playPauseAction,
                        )
                        Spacer(modifier = GlanceModifier.width(12.dp))
                        MediaTransportSkipButton(
                            iconRes = RainDroidIcons.SkipNext,
                            contentDescription = "Next",
                            sizeDp = 36.dp,
                            iconSizeDp = 18.dp,
                            inkArgb = effectiveAppearance.onSurfaceArgb,
                            onClick = nextAction,
                        )
                    }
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
                                showIcons = effectiveAppearance.showIcons,
                                accentArgb = effectiveAppearance.accentArgb,
                                contentDescription = track.album.ifBlank { track.title },
                                sizeDp = 48.dp,
                            )
                            Spacer(modifier = GlanceModifier.width(10.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = track.title.ifBlank { "Ready to Play" },
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = effectiveAppearance.onSurfaceArgb.toGlanceColorProvider(),
                                        fontSize = titleSp.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                                    ),
                                )
                                Text(
                                    text = track.artist.ifBlank { track.source.displayName },
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = effectiveAppearance.mutedTextArgb.toGlanceColorProvider(),
                                        fontSize = artistSp.sp,
                                        fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                                    ),
                                )
                                Spacer(modifier = GlanceModifier.height(3.dp))
                                Text(
                                    text = sourcePillText,
                                    maxLines = 1,
                                    modifier = GlanceModifier
                                        .cornerRadius(9.dp)
                                        .background(Color(ColorMath.withAlpha(effectiveAppearance.accentArgb, 0.24f)))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = TextStyle(
                                        color = effectiveAppearance.accentArgb.toGlanceColorProvider(),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                                    ),
                                )
                            }
                        }

                        Spacer(modifier = GlanceModifier.width(8.dp))
                        MediaTransportSkipButton(
                            iconRes = RainDroidIcons.SkipPrev,
                            contentDescription = "Previous",
                            sizeDp = 32.dp,
                            iconSizeDp = 16.dp,
                            inkArgb = effectiveAppearance.onSurfaceArgb,
                            onClick = prevAction,
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        MediaPlayPauseButton(
                            isPlaying = track.isPlaying,
                            accentArgb = effectiveAppearance.accentArgb,
                            btnInk = btnInk,
                            sizeDp = 40.dp,
                            iconSizeDp = 20.dp,
                            onClick = playPauseAction,
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        MediaTransportSkipButton(
                            iconRes = RainDroidIcons.SkipNext,
                            contentDescription = "Next",
                            sizeDp = 32.dp,
                            iconSizeDp = 16.dp,
                            inkArgb = effectiveAppearance.onSurfaceArgb,
                            onClick = nextAction,
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = progressFraction,
                        modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                        color = effectiveAppearance.accentArgb.toGlanceColorProvider(),
                        backgroundColor = ColorMath.withAlpha(effectiveAppearance.onSurfaceArgb, 0.18f).toGlanceColorProvider(),
                    )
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
                                showIcons = effectiveAppearance.showIcons,
                                accentArgb = effectiveAppearance.accentArgb,
                                contentDescription = track.album.ifBlank { track.title },
                                sizeDp = 34.dp,
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = track.title.ifBlank { "Ready to Play" },
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = effectiveAppearance.onSurfaceArgb.toGlanceColorProvider(),
                                        fontSize = (13f * effectiveAppearance.textScale.multiplier).sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                                    ),
                                )
                                Text(
                                    text = track.artist.ifBlank { track.source.displayName },
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = effectiveAppearance.mutedTextArgb.toGlanceColorProvider(),
                                        fontSize = (10.5f * effectiveAppearance.textScale.multiplier).sp,
                                        fontFamily = effectiveAppearance.fontFamily.toGlanceFontFamily(),
                                    ),
                                )
                            }
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        MediaPlayPauseButton(
                            isPlaying = track.isPlaying,
                            accentArgb = effectiveAppearance.accentArgb,
                            btnInk = btnInk,
                            sizeDp = 34.dp,
                            iconSizeDp = 16.dp,
                            onClick = playPauseAction,
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = progressFraction,
                        modifier = GlanceModifier.fillMaxWidth().height(2.5.dp),
                        color = effectiveAppearance.accentArgb.toGlanceColorProvider(),
                        backgroundColor = ColorMath.withAlpha(effectiveAppearance.onSurfaceArgb, 0.18f).toGlanceColorProvider(),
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
private fun MediaTransportSkipButton(
    iconRes: Int,
    contentDescription: String,
    sizeDp: androidx.compose.ui.unit.Dp,
    iconSizeDp: androidx.compose.ui.unit.Dp,
    inkArgb: Int,
    onClick: androidx.glance.action.Action,
) {
    Box(
        modifier = GlanceModifier
            .size(sizeDp)
            .cornerRadius(sizeDp / 2)
            .background(Color(ColorMath.withAlpha(inkArgb, 0.12f)))
            .clickable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(inkArgb.toGlanceColorProvider()),
            modifier = GlanceModifier.size(iconSizeDp),
        )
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
