package com.raindroid.app.ui.popup

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

private data class WidgetAppGroup(val packageName: String, val appLabel: String, val appIcon: Bitmap?, val widgets: List<WidgetProviderEntry>)
private data class WidgetProviderEntry(val info: AppWidgetProviderInfo, val label: String, val sizeBadge: String, val description: String?)

@Composable
fun ThirdPartyWidgetPickerDialog(container: AppContainer, onDismiss: () -> Unit, onSelectProvider: (AppWidgetProviderInfo) -> Unit) {
    val context = LocalContext.current
    var groups by remember { mutableStateOf<List<WidgetAppGroup>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(Unit) {
        groups = withContext(Dispatchers.IO) {
            loadGroupedProviders(context, container.thirdPartyWidgetHostManager.listInstalledProviders())
        }
        loading = false
    }

    val trimmedQuery = searchQuery.trim()
    val filteredGroups = remember(groups, trimmedQuery) {
        if (trimmedQuery.isEmpty()) groups
        else groups.mapNotNull { g ->
            val matched = if (g.appLabel.contains(trimmedQuery, ignoreCase = true)) g.widgets
            else g.widgets.filter { it.label.contains(trimmedQuery, ignoreCase = true) }
            if (matched.isEmpty()) null else g.copy(widgets = matched)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Add 3rd-Party Widget", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
                OutlinedTextField(searchQuery, { searchQuery = it }, placeholder = { Text("Search apps or widgets") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                when {
                    loading -> Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    filteredGroups.isEmpty() -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        Text(if (trimmedQuery.isEmpty()) "No 3rd-party widgets found on this device." else "No matching widgets found.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredGroups, key = { it.packageName }) { group ->
                            val isExpanded = trimmedQuery.isNotEmpty() || group.packageName in expandedPackages
                            WidgetAppGroupCard(
                                group = group, expanded = isExpanded,
                                onToggleExpand = { expandedPackages = if (group.packageName in expandedPackages) expandedPackages - group.packageName else expandedPackages + group.packageName },
                                onSelectProvider = onSelectProvider,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetAppGroupCard(
    group: WidgetAppGroup,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectProvider: (AppWidgetProviderInfo) -> Unit,
) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleExpand).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (group.appIcon != null && !group.appIcon.isRecycled) {
                    Image(bitmap = group.appIcon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)))
                } else {
                    Icon(painter = painterResource(RainDroidIcons.Folder), contentDescription = null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(group.appLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                    Text("${group.widgets.size}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (expanded) "▲" else "▼", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    group.widgets.forEach { entry -> WidgetProviderPreviewCard(entry = entry, onClick = { onSelectProvider(entry.info) }) }
                }
            }
        }
    }
}

@Composable
private fun WidgetProviderPreviewCard(entry: WidgetProviderEntry, onClick: () -> Unit) {
    val context = LocalContext.current
    val hasPreviewLayout = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && entry.info.previewLayout != 0
    val previewBitmap by produceState<Bitmap?>(initialValue = null, entry.info.provider, hasPreviewLayout) {
        if (!hasPreviewLayout) value = withContext(Dispatchers.IO) { loadPreviewOrIconBitmap(context, entry.info) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(entry.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                Text(entry.sizeBadge, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp, max = 148.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && entry.info.previewLayout != 0) {
                val layoutId = entry.info.previewLayout
                val pkg = entry.info.provider.packageName
                AndroidView(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp, max = 132.dp),
                    factory = { ctx ->
                        NonInteractiveFrameLayout(ctx).apply {
                            runCatching { RemoteViews(pkg, layoutId).apply(ctx, this) }.getOrNull()?.let { inflated ->
                                addView(inflated, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                            }
                        }
                    },
                )
            } else if (previewBitmap != null && !previewBitmap!!.isRecycled) {
                Image(bitmap = previewBitmap!!.asImageBitmap(), contentDescription = entry.label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp, max = 128.dp))
            } else {
                Text(entry.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!entry.description.isNullOrBlank()) {
            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private class NonInteractiveFrameLayout(context: Context) : FrameLayout(context) {
    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = true
}

private fun loadGroupedProviders(context: Context, providers: List<AppWidgetProviderInfo>): List<WidgetAppGroup> {
    val pm = context.packageManager
    return providers.groupBy { it.provider.packageName }.map { (pkg, list) ->
        val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
        val appLabel = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }?.takeIf { it.isNotBlank() } ?: pkg
        val appIcon = appInfo?.let { runCatching { pm.getApplicationIcon(it).toSafeBitmap(72) }.getOrNull() }
        val entries = list.map { info ->
            val label = runCatching { info.loadLabel(pm) }.getOrNull()?.takeIf { it.isNotBlank() } ?: info.provider.shortClassName.substringAfterLast('.')
            val desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) runCatching { info.loadDescription(context)?.toString()?.trim() }.getOrNull() else null
            WidgetProviderEntry(info = info, label = label, sizeBadge = computeSizeBadge(info), description = desc)
        }.sortedBy { it.label.lowercase() }
        WidgetAppGroup(packageName = pkg, appLabel = appLabel, appIcon = appIcon, widgets = entries)
    }.sortedBy { it.appLabel.lowercase() }
}

private fun computeSizeBadge(info: AppWidgetProviderInfo): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
        return "${info.targetCellWidth}×${info.targetCellHeight}"
    }
    val cols = ceil((info.minWidth + 30) / 70.0).toInt().coerceAtLeast(1)
    val rows = ceil((info.minHeight + 30) / 70.0).toInt().coerceAtLeast(1)
    return "${cols}×${rows}"
}

private fun loadPreviewOrIconBitmap(context: Context, info: AppWidgetProviderInfo): Bitmap? {
    val dpi = context.resources.displayMetrics.densityDpi
    return runCatching { info.loadPreviewImage(context, dpi) }.getOrNull()?.toSafeBitmap(320)
        ?: runCatching { info.loadIcon(context, dpi) }.getOrNull()?.toSafeBitmap(96)
}

private fun Drawable.toSafeBitmap(maxEdgePx: Int): Bitmap? = runCatching {
    val rawW = intrinsicWidth.takeIf { it > 0 } ?: maxEdgePx
    val rawH = intrinsicHeight.takeIf { it > 0 } ?: maxEdgePx
    val scale = minOf(1f, maxEdgePx.toFloat() / maxOf(rawW, rawH).toFloat())
    toBitmap(width = (rawW * scale).toInt().coerceAtLeast(1), height = (rawH * scale).toInt().coerceAtLeast(1), config = Bitmap.Config.ARGB_8888)
}.getOrNull()
