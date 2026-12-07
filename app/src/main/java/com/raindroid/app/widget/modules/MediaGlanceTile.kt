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
import com.raindroid.app.widget.OpenMediaHubActionCallback
import com.raindroid.app.widget.WidgetActionKeys

@Composable
fun MediaGlanceTile(
    appearance: ResolvedCardAppearance,
    track: MediaTrackState,
    artworkBitmap: Bitmap?,
    blurredBackdropBitmap: Bitmap?,
    appWidgetId: Int,
    modifier: GlanceModifier = GlanceModifier,
) {
    val openMediaHubAction = actionRunCallback<OpenMediaHubActionCallback>(
        actionParametersOf(WidgetActionKeys.APP_WIDGET_ID to appWidgetId),
    )
    val statusText = if (track.isPlaying) "Playing" else "Paused"
    val sourcePillText = "${track.source.displayName.take(12)} · $statusText"
    val hasBackdrop = blurredBackdropBitmap != null && !blurredBackdropBitmap.isRecycled

    val contentBlock: @Composable (GlanceModifier) -> Unit = { containerMod ->
        RainGlanceTileContainer(
            appearance = if (hasBackdrop) {
                appearance.copy(backgroundArgb = ColorMath.withAlpha(appearance.backgroundArgb, 0.35f))
            } else {
                appearance
            },
            defaultTitle = track.source.displayName,
            iconRes = RainDroidIcons.Play,
            modifier = containerMod.clickable(openMediaHubAction),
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
                            .size(42.dp)
                            .cornerRadius(10.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                } else if (appearance.showIcons) {
                    Box(
                        modifier = GlanceModifier
                            .size(36.dp)
                            .cornerRadius(10.dp)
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
                    Spacer(modifier = GlanceModifier.width(8.dp))
                }

                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = track.title.ifBlank { "Ready to Play" },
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
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(
                        text = sourcePillText,
                        maxLines = 1,
                        modifier = GlanceModifier
                            .cornerRadius(8.dp)
                            .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.20f)))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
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
