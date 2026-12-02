package com.raindroid.app.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.FontFamilyChoice
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.core.nav.SettingsCategory
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainSectionHeader
import com.raindroid.app.core.ui.RainStatusBanner
import com.raindroid.app.core.ui.StatusSeverity
import com.raindroid.app.data.backup.BackupSerializerV2
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.prefs.NotificationFilterMode
import com.raindroid.app.data.repo.GeocodingSuggestion
import com.raindroid.app.data.repo.WeatherResult
import com.raindroid.app.di.AppContainer
import com.raindroid.app.media.AudioSource
import com.raindroid.app.ui.onboarding.PermissionChecklistDialog
import com.raindroid.app.ui.onboarding.readPermissionAudit
import com.raindroid.app.widget.WidgetPeriodicSyncWorker
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Functionally grouped 5-domain Settings screen (Section 3.3).
 * Wide screens (>= 840dp): adaptive 2-pane rail + detail.
 * Phones: category hub (no Back button) -> detail sub-screen (with Back button).
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    isWideScreen: Boolean,
    selectedCategory: SettingsCategory?,
    onSelectCategory: (SettingsCategory?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    var showPermissionsDialog by remember { mutableStateOf(false) }
    val permAudit = remember(showPermissionsDialog) { readPermissionAudit(context) }

    if (isWideScreen) {
        val activeCategory = selectedCategory ?: SettingsCategory.APPEARANCE_SKIN_STUDIO
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Root header — NO Back button
                Text(text = "Settings", style = MaterialTheme.typography.headlineSmall)
                if (permAudit.coreMissingCount > 0) {
                    RainStatusBanner(
                        severity = StatusSeverity.WARNING,
                        title = "${permAudit.coreMissingCount} permission(s) recommended",
                        detail = "Enable Media/Notification or Calendar access.",
                        actionLabel = "Checklist",
                        onAction = { showPermissionsDialog = true },
                    )
                }
                SettingsCategory.entries.forEach { cat ->
                    SettingsCategoryCard(
                        category = cat,
                        selected = activeCategory == cat,
                        onClick = { onSelectCategory(cat) },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsCategoryDetail(
                    category = activeCategory,
                    prefs = prefs,
                    container = container,
                    onOpenPermissions = { showPermissionsDialog = true },
                )
            }
        }
    } else {
        if (selectedCategory == null) {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    // Root header — NO Back button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(text = "Settings", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "Five focused domains — zero mixed clutter",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { showPermissionsDialog = true }) {
                            Text(text = if (permAudit.coreMissingCount == 0) "Permissions OK" else "Setup (${permAudit.coreMissingCount})")
                        }
                    }
                }
                items(SettingsCategory.entries, key = { it.name }) { cat ->
                    SettingsCategoryCard(
                        category = cat,
                        selected = false,
                        onClick = { onSelectCategory(cat) },
                    )
                }
            }
        } else {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Phone sub-screen header WITH Back button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onSelectCategory(null) }) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Back),
                            contentDescription = "Back to Settings",
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = selectedCategory.title, style = MaterialTheme.typography.titleMedium)
                }
                SettingsCategoryDetail(
                    category = selectedCategory,
                    prefs = prefs,
                    container = container,
                    onOpenPermissions = { showPermissionsDialog = true },
                )
            }
        }
    }

    if (showPermissionsDialog) {
        PermissionChecklistDialog(onDismiss = { showPermissionsDialog = false })
    }
}

@Composable
private fun SettingsCategoryCard(
    category: SettingsCategory,
    selected: Boolean,
    onClick: () -> Unit,
) {
    RainCard(
        modifier = Modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        accentGlow = selected,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(category.iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = category.title, style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = category.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SettingsCategoryDetail(
    category: SettingsCategory,
    prefs: AppPreferencesSnapshot,
    container: AppContainer,
    onOpenPermissions: () -> Unit,
) {
    when (category) {
        SettingsCategory.APPEARANCE_SKIN_STUDIO -> AppearanceSkinSettings(prefs, container)
        SettingsCategory.MEDIA_AUDIO -> MediaAudioSettings(prefs, container)
        SettingsCategory.CLOCK_WEATHER_CALENDAR -> ClockWeatherCalendarSettings(prefs, container)
        SettingsCategory.NOTIFICATIONS_PRIVACY -> NotificationsPrivacySettings(prefs, container)
        SettingsCategory.BACKUP_PERMISSIONS_SYSTEM -> BackupSystemSettings(prefs, container, onOpenPermissions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSkinSettings(
    prefs: AppPreferencesSnapshot,
    container: AppContainer,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    var showCustomThemeStudio by remember { mutableStateOf(false) }

    RainSectionHeader(
        title = "Theme Presets & Surface Engine",
        subtitle = "Global appearance, Wallpaper Chameleon, Custom Color Studio & Rainmeter HUD defaults",
    )

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Theme Preset", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { showCustomThemeStudio = true }) {
                Text(text = "Edit Colors")
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ThemePresetId.entries.forEach { preset ->
                FilterChip(
                    selected = prefs.themePresetId == preset,
                    onClick = {
                        if (preset == ThemePresetId.CUSTOM) {
                            showCustomThemeStudio = true
                        }
                        scope.launch {
                            container.preferencesRepository.update { it.copy(themePresetId = preset) }
                            container.widgetSyncCoordinator.requestRefresh("settings_theme_preset")
                        }
                    },
                    label = { Text(text = preset.displayName) },
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(text = "Default Container Surface", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SurfaceStyle.entries.forEach { surface ->
                FilterChip(
                    selected = prefs.globalSurfaceStyle == surface,
                    onClick = {
                        scope.launch {
                            container.preferencesRepository.update { it.copy(globalSurfaceStyle = surface) }
                        }
                    },
                    label = { Text(text = surface.displayName) },
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(text = "Typography & Meter Style", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FontFamilyChoice.entries.forEach { family ->
                FilterChip(
                    selected = prefs.customThemeTokens.fontFamily == family,
                    onClick = {
                        scope.launch {
                            container.preferencesRepository.update { cur ->
                                cur.copy(customThemeTokens = cur.customThemeTokens.copy(fontFamily = family))
                            }
                        }
                    },
                    label = { Text(text = family.displayName) },
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MeterStyle.entries.forEach { meter ->
                FilterChip(
                    selected = prefs.customThemeTokens.meterStyle == meter,
                    onClick = {
                        scope.launch {
                            container.preferencesRepository.update { cur ->
                                cur.copy(customThemeTokens = cur.customThemeTokens.copy(meterStyle = meter))
                            }
                        }
                    },
                    label = { Text(text = meter.displayName) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Surface Opacity (${(prefs.customThemeTokens.surfaceAlpha * 100).toInt()}%)",
            style = MaterialTheme.typography.bodySmall,
        )
        @Suppress("DEPRECATION")
        Slider(
            value = prefs.customThemeTokens.surfaceAlpha,
            onValueChange = { alpha ->
                scope.launch {
                    container.preferencesRepository.update { cur ->
                        cur.copy(customThemeTokens = cur.customThemeTokens.copy(surfaceAlpha = alpha))
                    }
                }
            },
            valueRange = 0f..1f,
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        val wallpaperTokens = if (prefs.themePresetId == ThemePresetId.WALLPAPER_CHAMELEON) {
                            com.raindroid.app.core.design.WallpaperChameleonExtractor.extractTokens(context, isDark)
                        } else {
                            null
                        }
                        val resolved = BuiltInSkinPacks.resolveTokens(
                            presetId = prefs.themePresetId,
                            isSystemDark = isDark,
                            customTokens = prefs.customThemeTokens,
                            wallpaperTokens = wallpaperTokens,
                        )
                        container.widgetConfigRepository.applyThemeToAllWidgets(
                            tokens = resolved,
                            surfaceStyle = prefs.globalSurfaceStyle,
                        )
                        container.widgetSyncCoordinator.requestRefresh("apply_theme_all", debounceMs = 0L)
                        Toast.makeText(context, "Applied theme to all placed widgets", Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                Text(text = "Apply Theme to All Widgets")
            }
            OutlinedButton(onClick = { showCustomThemeStudio = true }) {
                Text(text = "Color Studio")
            }
        }
    }

    if (showCustomThemeStudio) {
        val currentSeed = remember(prefs.themePresetId, prefs.customThemeTokens, isDark) {
            val wp = if (prefs.themePresetId == ThemePresetId.WALLPAPER_CHAMELEON) {
                com.raindroid.app.core.design.WallpaperChameleonExtractor.extractTokens(context, isDark)
            } else {
                null
            }
            BuiltInSkinPacks.resolveTokens(
                presetId = prefs.themePresetId,
                isSystemDark = isDark,
                customTokens = prefs.customThemeTokens,
                wallpaperTokens = wp,
            )
        }
        com.raindroid.app.ui.canvas.CustomThemeEditorDialog(
            initialTokens = currentSeed,
            onDismiss = { showCustomThemeStudio = false },
            onSave = { customTokens, presetName ->
                scope.launch {
                    container.preferencesRepository.update { cur ->
                        cur.copy(
                            themePresetId = ThemePresetId.CUSTOM,
                            customThemeTokens = customTokens,
                        )
                    }
                    if (!presetName.isNullOrBlank()) {
                        container.widgetConfigRepository.saveCustomPreset(
                            name = presetName,
                            tokens = customTokens,
                            surfaceStyle = prefs.globalSurfaceStyle,
                        )
                    }
                    container.widgetSyncCoordinator.requestRefresh("custom_theme_saved", debounceMs = 0L)
                    Toast.makeText(context, "Saved Custom Theme", Toast.LENGTH_SHORT).show()
                }
                showCustomThemeStudio = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaAudioSettings(
    prefs: AppPreferencesSnapshot,
    container: AppContainer,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val diagnostic by container.activeMediaSessionRegistry.diagnosticState.collectAsState()
    var showManageSources by remember { mutableStateOf(false) }

    val activeSessionStates = remember(diagnostic) {
        container.activeMediaSessionRegistry.getActiveSessionStates()
    }
    val managedSources = remember(
        prefs.customMediaPackages,
        prefs.pinnedMediaPackages,
        prefs.hiddenMediaPackages,
        activeSessionStates,
    ) {
        com.raindroid.app.media.InstalledMediaAppScanner.scanInstalled(
            context = context,
            customPackages = prefs.customMediaPackages,
            activePackages = activeSessionStates.keys,
            pinnedPackages = prefs.pinnedMediaPackages,
            hiddenPackages = prefs.hiddenMediaPackages,
        )
    }

    RainSectionHeader(
        title = "Media Controls & Audio Sources",
        subtitle = "Manual source manager, listener health, skip intervals, and live session diagnostics",
    )

    // Listener Health & 1-Tap Reconnect Card
    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Text(text = "Media Session Listener Health", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(6.dp))
        com.raindroid.app.ui.popup.ListenerHealthStatusRow(listenerConnected = diagnostic.listenerConnected)
    }

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Media Hub Sources (${managedSources.size})", style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = { showManageSources = true }) {
                Text(text = "Edit Sources")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "Preferred Quick-Cycle Sources", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AudioSource.entries.filter { it != AudioSource.GENERIC }.forEach { source ->
                val selected = source.name in prefs.preferredMediaSources
                FilterChip(
                    selected = selected,
                    onClick = {
                        scope.launch {
                            container.preferencesRepository.update { cur ->
                                val next = cur.preferredMediaSources.toMutableList()
                                if (selected) next.remove(source.name) else next.add(source.name)
                                cur.copy(preferredMediaSources = next.ifEmpty { listOf(AudioSource.SPOTIFY.name) })
                            }
                        }
                    },
                    label = { Text(text = source.displayName) },
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(text = "Skip Interval Override", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Per-App", 10 to "10s", 15 to "15s", 30 to "30s", 60 to "60s").forEach { (sec, label) ->
                FilterChip(
                    selected = prefs.mediaSkipIntervalSeconds == sec,
                    onClick = {
                        scope.launch {
                            container.preferencesRepository.update { it.copy(mediaSkipIntervalSeconds = sec) }
                            container.activeMediaSessionRegistry.setUserSkipOverrideSeconds(sec)
                            container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_skip_interval")
                        }
                    },
                    label = { Text(text = label) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SettingSwitchRow(
            title = "Capability-Gated Shuffle Button",
            subtitle = "Shown when active media controller exposes shuffle support",
            checked = prefs.enableMediaShuffle,
            onCheckedChange = { checked ->
                scope.launch {
                    container.preferencesRepository.update { it.copy(enableMediaShuffle = checked) }
                    container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_shuffle_toggle")
                }
            },
        )
        SettingSwitchRow(
            title = "Capability-Gated Like / Heart Button",
            subtitle = "Uses MediaControllerCompat rating or player notification heart action",
            checked = prefs.enableMediaLike,
            onCheckedChange = { checked ->
                scope.launch {
                    container.preferencesRepository.update { it.copy(enableMediaLike = checked) }
                    container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_like_toggle")
                }
            },
        )
    }

    if (showManageSources) {
        com.raindroid.app.ui.popup.MediaSourceManagerDialog(
            container = container,
            prefs = prefs,
            currentSources = managedSources,
            onDismiss = { showManageSources = false },
        )
    }

    // Active Session Inspector (Read-Only Diagnostics)
    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Active Session Inspector", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Read-only live media listener diagnostics",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = {
                    val report = diagnostic.toDebugReport()
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("RainDroid Media Diagnostics", report))
                    Toast.makeText(context, "Copied debug report", Toast.LENGTH_SHORT).show()
                },
            ) {
                Icon(
                    painter = painterResource(RainDroidIcons.Copy),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Copy Report")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = diagnostic.toDebugReport(),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ClockWeatherCalendarSettings(
    prefs: AppPreferencesSnapshot,
    container: AppContainer,
) {
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    val scope = rememberCoroutineScope()
    var cityQuery by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<GeocodingSuggestion>>(emptyList()) }
    var weatherStatusMsg by remember { mutableStateOf<String?>(null) }
    val calendars = remember { container.calendarRepository.getAvailableCalendars() }

    RainSectionHeader(
        title = "Clock, Weather & Calendar",
        subtitle = "Time formatting, Open-Meteo 3-day weather, and visible calendars",
    )

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        SettingSwitchRow(
            title = "24-Hour Clock",
            subtitle = "Applies to Clock tiles and Calendar agenda times",
            checked = prefs.use24HourClock,
            onCheckedChange = { checked ->
                scope.launch {
                    container.preferencesRepository.update { it.copy(use24HourClock = checked) }
                    container.widgetSyncCoordinator.requestRefresh("clock_24h")
                }
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("BOLD_STACKED" to "Bold HUD", "EDITORIAL_TRACKED" to "Editorial Tracked").forEach { (id, label) ->
                FilterChip(
                    selected = prefs.clockStyle == id,
                    onClick = {
                        scope.launch {
                            container.preferencesRepository.update { it.copy(clockStyle = id) }
                            container.widgetSyncCoordinator.requestRefresh("clock_style")
                        }
                    },
                    label = { Text(text = label) },
                )
            }
        }
    }

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        SettingSwitchRow(
            title = "Weather Forecast (Open-Meteo)",
            subtitle = "Location: ${prefs.weatherLocationLabel}",
            checked = prefs.weatherEnabled,
            onCheckedChange = { enabled ->
                scope.launch {
                    container.preferencesRepository.update { it.copy(weatherEnabled = enabled) }
                    container.widgetSyncCoordinator.requestRefresh("weather_toggle")
                }
            },
        )
        SettingSwitchRow(
            title = "Use Celsius (°C)",
            subtitle = if (prefs.weatherUseCelsius) "Showing °C" else "Showing °F",
            checked = prefs.weatherUseCelsius,
            onCheckedChange = { celsius ->
                scope.launch {
                    container.preferencesRepository.update { it.copy(weatherUseCelsius = celsius) }
                    container.widgetSyncCoordinator.requestRefresh("weather_units")
                }
            },
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = cityQuery,
                onValueChange = { cityQuery = it },
                placeholder = { Text(text = "Search city or postal name…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val res = container.weatherRepository.searchLocations(cityQuery)
                        res.onSuccess { suggestions = it }
                            .onFailure { weatherStatusMsg = it.message ?: "Location search failed" }
                    }
                },
            ) {
                Text(text = "Find")
            }
        }

        suggestions.forEach { item ->
            TextButton(
                onClick = {
                    scope.launch {
                        container.preferencesRepository.update {
                            it.copy(
                                weatherLocationLabel = item.displayLabel,
                                weatherLatitude = item.latitude,
                                weatherLongitude = item.longitude,
                            )
                        }
                        suggestions = emptyList()
                        cityQuery = ""
                        when (val r = container.weatherRepository.getWeather(item.displayLabel, item.latitude, item.longitude, forceRefresh = true)) {
                            is WeatherResult.Success -> {
                                weatherStatusMsg = "Synced ${r.snapshot.currentTempFormatted(prefs.weatherUseCelsius)} (${r.snapshot.conditionLabel})"
                                container.widgetSyncCoordinator.requestRefresh("weather_location_changed", debounceMs = 0L)
                            }
                            is WeatherResult.Error -> weatherStatusMsg = r.reason
                        }
                    }
                },
            ) {
                Text(text = item.displayLabel)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        val lastSyncText = if (prefs.weatherLastSyncEpochMs > 0L) {
            Instant.ofEpochMilli(prefs.weatherLastSyncEpochMs)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MMM d, HH:mm", locale))
        } else {
            "Never synced"
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Last sync: $lastSyncText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    scope.launch {
                        when (val res = container.weatherRepository.getWeather(
                            prefs.weatherLocationLabel,
                            prefs.weatherLatitude,
                            prefs.weatherLongitude,
                            forceRefresh = true,
                        )) {
                            is WeatherResult.Success -> {
                                weatherStatusMsg = "Updated ${res.snapshot.currentTempFormatted(prefs.weatherUseCelsius)}"
                                container.widgetSyncCoordinator.requestRefresh("weather_manual_refresh", debounceMs = 0L)
                            }
                            is WeatherResult.Error -> weatherStatusMsg = res.reason
                        }
                    }
                },
            ) {
                Text(text = "Refresh Now")
            }
        }

        val err = prefs.weatherLastError
        if (err.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            RainStatusBanner(
                severity = StatusSeverity.ERROR,
                title = "Weather Sync Error",
                detail = err,
            )
        } else if (!weatherStatusMsg.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            RainStatusBanner(
                severity = StatusSeverity.INFO,
                title = "Weather Sync",
                detail = weatherStatusMsg.orEmpty(),
            )
        }
    }

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Text(text = "Visible Calendar Accounts", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(6.dp))
        if (calendars.isEmpty()) {
            Text(
                text = "No calendars loaded (grant Calendar permission in Permissions Checklist).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            calendars.forEach { cal ->
                val checked = prefs.visibleCalendarIds.isEmpty() || cal.id in prefs.visibleCalendarIds
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            scope.launch {
                                container.preferencesRepository.update { cur ->
                                    val base = if (cur.visibleCalendarIds.isEmpty()) {
                                        calendars.map { it.id }.toMutableSet()
                                    } else {
                                        cur.visibleCalendarIds.toMutableSet()
                                    }
                                    if (isChecked) base.add(cal.id) else base.remove(cal.id)
                                    cur.copy(visibleCalendarIds = base)
                                }
                                container.widgetSyncCoordinator.requestRefresh("calendar_filter_changed")
                            }
                        },
                    )
                    Column {
                        Text(text = cal.displayName, style = MaterialTheme.typography.bodySmall)
                        if (cal.accountName.isNotBlank()) {
                            Text(
                                text = cal.accountName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsPrivacySettings(
    prefs: AppPreferencesSnapshot,
    container: AppContainer,
) {
    val scope = rememberCoroutineScope()
    val installedApps by container.appLauncherRepository.installedApps.collectAsState()
    var filterSearch by remember { mutableStateOf("") }
    val visibleApps = remember(installedApps, filterSearch) {
        if (filterSearch.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(filterSearch, ignoreCase = true) || it.packageName.contains(filterSearch, ignoreCase = true)
        }
    }

    RainSectionHeader(
        title = "Notifications & Privacy",
        subtitle = "Global redaction and per-app allow/block filtering",
    )

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        SettingSwitchRow(
            title = "Global Privacy Mode",
            subtitle = "Redacts notification message previews across all home-screen widgets & popups",
            checked = prefs.privacyModeEnabled,
            onCheckedChange = { enabled ->
                scope.launch {
                    container.preferencesRepository.update { it.copy(privacyModeEnabled = enabled) }
                    container.widgetSyncCoordinator.requestRefresh("privacy_mode_toggled", debounceMs = 0L)
                }
            },
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = prefs.notificationFilterMode == NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED,
                onClick = {
                    scope.launch {
                        container.preferencesRepository.update {
                            it.copy(notificationFilterMode = NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED)
                        }
                    }
                },
                label = { Text(text = "Block Selected") },
            )
            FilterChip(
                selected = prefs.notificationFilterMode == NotificationFilterMode.ONLY_ALLOWED,
                onClick = {
                    scope.launch {
                        container.preferencesRepository.update {
                            it.copy(notificationFilterMode = NotificationFilterMode.ONLY_ALLOWED)
                        }
                    }
                },
                label = { Text(text = "Allow Only Selected") },
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = filterSearch,
            onValueChange = { filterSearch = it },
            placeholder = { Text(text = "Filter apps (${installedApps.size})…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(visibleApps, key = { it.packageName }) { app ->
                val inSet = app.packageName in prefs.notificationFilterPackages
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = inSet,
                        onCheckedChange = { checked ->
                            scope.launch {
                                container.preferencesRepository.update { cur ->
                                    val next = cur.notificationFilterPackages.toMutableSet()
                                    if (checked) next.add(app.packageName) else next.remove(app.packageName)
                                    cur.copy(notificationFilterPackages = next)
                                }
                                container.widgetSyncCoordinator.requestRefresh("notif_filter_changed")
                            }
                        },
                    )
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupSystemSettings(
    prefs: AppPreferencesSnapshot,
    container: AppContainer,
    onOpenPermissions: () -> Unit,
) {
    val context = LocalContext.current
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    val scope = rememberCoroutineScope()
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val payload = BackupSerializerV2.exportFullBackup(
                    preferences = container.preferencesRepository.snapshot(),
                    widgets = container.widgetConfigRepository.getAllRaw(),
                    smartFolders = container.appLauncherRepository.getFolders(),
                    folderItems = container.appLauncherRepository.getAllItems(),
                    pinnedNotes = container.notesRepository.getAll(),
                    stylePresets = container.widgetConfigRepository.getAllPresetsRaw(),
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                statusMessage = "Exported RainDroid JSON v2 backup successfully."
            }.onFailure { err ->
                statusMessage = "Export failed: ${err.message}"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val bundle = BackupSerializerV2.importFullBackup(raw).getOrThrow()
                container.preferencesRepository.restoreFromSnapshot(bundle.preferences)
                container.database.widgetConfigDao().upsertAll(BackupSerializerV2.toWidgetEntities(bundle.widgets))
                container.database.smartFolderDao().upsertFolders(BackupSerializerV2.toSmartFolderEntities(bundle.smartFolders))
                container.database.smartFolderDao().upsertItems(BackupSerializerV2.toDeckFolderItemEntities(bundle.folderItems))
                container.database.pinnedNoteDao().upsertAll(BackupSerializerV2.toPinnedNoteEntities(bundle.pinnedNotes))
                container.database.stylePresetDao().upsertAll(BackupSerializerV2.toStylePresetEntities(bundle.stylePresets))
                container.widgetSyncCoordinator.requestRefresh("backup_restored", debounceMs = 0L)
            }.onSuccess {
                statusMessage = "Restored RainDroid backup and refreshed all widgets."
            }.onFailure { err ->
                statusMessage = "Import failed: ${err.message}"
            }
        }
    }

    RainSectionHeader(
        title = "Backup, Permissions & System",
        subtitle = "Full JSON v2 export/import, permission audit, and WorkManager sync",
    )

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Text(text = "Full Backup (JSON v2)", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Includes all widgets, skin presets, Smart Folders, shortcuts, pinned notes, and settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { exportLauncher.launch("raindroid-backup-v2.json") }) {
                Text(text = "Export JSON v2")
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                Text(text = "Import JSON v2")
            }
        }
        statusMessage?.let { msg ->
            Spacer(modifier = Modifier.height(10.dp))
            RainStatusBanner(severity = StatusSeverity.INFO, title = "Backup Status", detail = msg)
        }
    }

    var importSkinOpen by remember { mutableStateOf(false) }
    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Text(text = "RainSkin Packages (.rainskin.json)", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Share or import portable Rainmeter-inspired visual skins into your Skin Studio.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val activePack = BuiltInSkinPacks.byId(prefs.activeSkinPackId) ?: BuiltInSkinPacks.frostedGlassDeck
                    val payload = BackupSerializerV2.exportSkinPack(activePack)
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("${activePack.id}.rainskin.json", payload))
                    statusMessage = "Copied ${activePack.name} .rainskin.json to clipboard."
                },
            ) {
                Text(text = "Copy Active Skin")
            }
            OutlinedButton(onClick = { importSkinOpen = true }) {
                Text(text = "Import .rainskin")
            }
        }
    }

    if (importSkinOpen) {
        var rawSkinJson by remember { mutableStateOf("") }
        var skinError by remember { mutableStateOf<String?>(null) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { importSkinOpen = false },
            title = { Text(text = "Import .rainskin.json") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a RainDroid skin JSON package to save it into Skin Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = rawSkinJson,
                        onValueChange = {
                            rawSkinJson = it
                            skinError = null
                        },
                        minLines = 4,
                        maxLines = 8,
                        placeholder = { Text(text = "{\"format\":\"rainskin\", ...}") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    skinError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        BackupSerializerV2.importSkinPack(rawSkinJson)
                            .onSuccess { pkg ->
                                scope.launch {
                                    container.widgetConfigRepository.saveCustomPreset(
                                        name = pkg.name,
                                        tokens = pkg.themeTokens,
                                        surfaceStyle = pkg.containerSurfaceStyle,
                                        defaultCardOverride = pkg.defaultCardOverride,
                                        canvasSpec = pkg.canvasSpec,
                                    )
                                    statusMessage = "Imported skin package: ${pkg.name}"
                                    importSkinOpen = false
                                }
                            }
                            .onFailure { err ->
                                skinError = err.message ?: "Invalid skin JSON"
                            }
                    },
                ) {
                    Text(text = "Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { importSkinOpen = false }) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Text(text = "Permissions & Periodic Sync", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(6.dp))
        val lastPeriodic = if (prefs.lastPeriodicSyncEpochMs > 0L) {
            Instant.ofEpochMilli(prefs.lastPeriodicSyncEpochMs)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MMM d, HH:mm", locale))
        } else {
            "Scheduled (${prefs.periodicSyncIntervalMinutes}m interval)"
        }
        Text(
            text = "WorkManager background refresh: $lastPeriodic",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpenPermissions) {
                Text(text = "Permissions Checklist")
            }
            OutlinedButton(
                onClick = {
                    WidgetPeriodicSyncWorker.schedule(context, prefs.periodicSyncIntervalMinutes)
                    container.widgetSyncCoordinator.requestRefresh("manual_full_sync", debounceMs = 0L)
                    Toast.makeText(context, "Widgets refreshed & periodic sync active", Toast.LENGTH_SHORT).show()
                },
            ) {
                Text(text = "Force Widget Redraw")
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
