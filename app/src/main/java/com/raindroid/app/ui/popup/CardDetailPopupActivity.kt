package com.raindroid.app.ui.popup

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.RainDroidTheme
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.data.db.ChecklistItem
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.CalendarDateMapper
import com.raindroid.app.data.repo.CalendarEventItem
import com.raindroid.app.data.repo.DailyForecastDay
import com.raindroid.app.data.repo.NotificationFilterEngine
import com.raindroid.app.data.repo.WeatherResult
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.MainActivity
import com.raindroid.app.ui.canvas.WidgetCanvasActivity
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.TileConfigCodec
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

data class StopwatchState(
    val elapsedMs: Long = 0L,
    val isRunning: Boolean = false,
    val lapsMs: List<Long> = emptyList(),
) {
    fun start(): StopwatchState = copy(isRunning = true)

    fun pause(): StopwatchState = copy(isRunning = false)

    fun tick(deltaMs: Long): StopwatchState =
        if (isRunning && deltaMs > 0L) copy(elapsedMs = elapsedMs + deltaMs) else this

    fun lap(): StopwatchState =
        if (elapsedMs > 0L) copy(lapsMs = listOf(elapsedMs) + lapsMs) else this

    fun reset(): StopwatchState = StopwatchState()
}

data class QuickTimerState(
    val presetMinutes: Int = 5,
    val remainingSeconds: Int = 5 * 60,
    val isRunning: Boolean = false,
) {
    fun selectPreset(minutes: Int): QuickTimerState {
        val safe = minutes.coerceIn(1, 180)
        return QuickTimerState(presetMinutes = safe, remainingSeconds = safe * 60, isRunning = false)
    }

    fun start(): QuickTimerState =
        if (remainingSeconds > 0) copy(isRunning = true) else this

    fun pause(): QuickTimerState = copy(isRunning = false)

    fun tick(seconds: Int = 1): QuickTimerState {
        if (!isRunning || seconds <= 0) return this
        val next = (remainingSeconds - seconds).coerceAtLeast(0)
        return copy(remainingSeconds = next, isRunning = next > 0)
    }

    fun reset(): QuickTimerState = copy(remainingSeconds = presetMinutes * 60, isRunning = false)
}

data class FormattedForecastRow(
    val dayLabel: String,
    val conditionLabel: String,
    val highLowLabel: String,
    val weatherCode: Int,
)

data class MonthCalendarCell(
    val date: LocalDate?,
    val dayNumberLabel: String,
    val eventCount: Int,
)

object CardDetailPopupFormatter {
    fun formatElapsedMs(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val tenths = (safe % 1000L) / 100L
        return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }

    fun formatTimerSeconds(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatForecastDay(
        day: DailyForecastDay,
        snapshot: WeatherSnapshot,
        useCelsius: Boolean,
        locale: Locale = Locale.US,
    ): FormattedForecastRow {
        val dayLabel = runCatching {
            LocalDate.parse(day.dateIso).format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
        }.getOrDefault(day.dateIso)
        val high = snapshot.formatTemp(day.maxTempC, useCelsius)
        val low = snapshot.formatTemp(day.minTempC, useCelsius)
        val cond = com.raindroid.app.data.repo.WeatherRepository.wmoConditionLabel(day.weatherCode)
        return FormattedForecastRow(
            dayLabel = dayLabel,
            conditionLabel = cond,
            highLowLabel = "$high / $low",
            weatherCode = day.weatherCode,
        )
    }

    fun buildMonthCalendarCells(
        month: YearMonth,
        eventsByDay: Map<LocalDate, List<CalendarEventItem>>,
    ): List<MonthCalendarCell> {
        val firstDay = month.atDay(1)
        // Sunday = 0 .. Saturday = 6
        val leadingEmpty = firstDay.dayOfWeek.value % 7
        val daysInMonth = month.lengthOfMonth()
        val cells = ArrayList<MonthCalendarCell>(42)
        repeat(leadingEmpty) {
            cells += MonthCalendarCell(date = null, dayNumberLabel = "", eventCount = 0)
        }
        for (day in 1..daysInMonth) {
            val date = month.atDay(day)
            cells += MonthCalendarCell(
                date = date,
                dayNumberLabel = day.toString(),
                eventCount = eventsByDay[date]?.size ?: 0,
            )
        }
        while (cells.size % 7 != 0) {
            cells += MonthCalendarCell(date = null, dayNumberLabel = "", eventCount = 0)
        }
        return cells
    }
}

/**
 * Unified translucent Glance-to-Popup HUD host for Clock, Analog Clock, Calendar, Weather,
 * Telemetry, Battery Detail, Notes, Notifications, Countdown, and Custom Banner tiles.
 */
class CardDetailPopupActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val moduleName = intent.getStringExtra(EXTRA_MODULE_TYPE) ?: WidgetModuleType.CLOCK.name
        val moduleType = runCatching { WidgetModuleType.valueOf(moduleName) }
            .getOrDefault(WidgetModuleType.CLOCK)
        val appWidgetId = intent.getIntExtra(EXTRA_APP_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val tileId = intent.getStringExtra(EXTRA_TILE_ID).orEmpty()
        val anchorX = intent.sourceBounds?.centerX()
        val anchorY = intent.sourceBounds?.centerY()
        val container = (application as RainDroidApplication).container

        setContent {
            var tokens by remember { mutableStateOf<ThemeTokens?>(null) }
            var matchedTile by remember { mutableStateOf<GridTileSpec?>(null) }

            LaunchedEffect(appWidgetId, tileId) {
                val cfg = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    container.widgetConfigRepository.getExistingConfig(appWidgetId)
                } else {
                    null
                }
                matchedTile = cfg?.canvasSpec?.tiles?.firstOrNull { it.id == tileId }
                tokens = cfg?.themeTokens ?: run {
                    val prefs = container.preferencesRepository.snapshot()
                    BuiltInSkinPacks.resolveTokens(
                        presetId = prefs.themePresetId,
                        isSystemDark = true,
                        customTokens = prefs.customThemeTokens,
                    )
                }
            }

            RainDroidTheme(tokens = tokens) {
                CardDetailPopupOverlay(
                    moduleType = moduleType,
                    appWidgetId = appWidgetId,
                    matchedTile = matchedTile,
                    container = container,
                    anchorX = anchorX,
                    anchorY = anchorY,
                    onDismiss = { finish() },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_MODULE_TYPE = "extra_module_type"
        private const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"
        private const val EXTRA_TILE_ID = "extra_tile_id"

        fun createIntent(
            context: Context,
            moduleTypeName: String,
            appWidgetId: Int,
            tileId: String = "",
        ): Intent = Intent(context, CardDetailPopupActivity::class.java).apply {
            putExtra(EXTRA_MODULE_TYPE, moduleTypeName)
            putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
            putExtra(EXTRA_TILE_ID, tileId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}

@Composable
private fun CardDetailPopupOverlay(
    moduleType: WidgetModuleType,
    appWidgetId: Int,
    matchedTile: GridTileSpec?,
    container: AppContainer,
    anchorX: Int?,
    anchorY: Int?,
    onDismiss: () -> Unit,
) {
    val (headerTitle, headerIcon) = when (moduleType) {
        WidgetModuleType.CLOCK, WidgetModuleType.ANALOG_CLOCK -> "Clock & Timers" to RainDroidIcons.Clock
        WidgetModuleType.CALENDAR -> "Calendar" to RainDroidIcons.Calendar
        WidgetModuleType.WEATHER -> "Weather & 5-Day Forecast" to RainDroidIcons.WeatherPartly
        WidgetModuleType.TELEMETRY -> "System Telemetry" to RainDroidIcons.Ram
        WidgetModuleType.BATTERY_DETAIL -> "Battery & Power" to RainDroidIcons.Battery
        WidgetModuleType.NOTES -> "Notes & Checklists" to RainDroidIcons.Note
        WidgetModuleType.NOTIFICATIONS -> "Notifications" to RainDroidIcons.Notifications
        WidgetModuleType.COUNTDOWN -> "Countdown" to RainDroidIcons.Calendar
        WidgetModuleType.CUSTOM_BANNER -> "Custom Banner" to RainDroidIcons.SkinPack
        else -> moduleType.label to RainDroidIcons.Widgets
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
            .background(Color.Black.copy(alpha = 0.34f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            ),
    ) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.roundToPx() }
        val containerH = with(density) { maxHeight.roundToPx() }
        val popupWidthPx = with(density) { (maxWidth.coerceAtMost(440.dp) - 24.dp).coerceAtLeast(280.dp).roundToPx() }
        val estHeightPx = (containerH * 0.72f).toInt()
        val marginPx = with(density) { 16.dp.roundToPx() }

        val placement = AnchorPositionMath.calculateAnchoredPopupOffset(
            containerWidthPx = containerW,
            containerHeightPx = containerH,
            popupWidthPx = popupWidthPx,
            popupHeightPx = estHeightPx,
            anchorCenterXPx = anchorX,
            anchorCenterYPx = anchorY,
            marginPx = marginPx,
        )

        Surface(
            modifier = Modifier
                .offset { IntOffset(placement.offsetX, placement.offsetY) }
                .width(with(density) { popupWidthPx.toDp() })
                .heightIn(max = with(density) { placement.maxHeightPx.toDp() })
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            shadowElevation = 20.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(headerIcon),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Close),
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                when (moduleType) {
                    WidgetModuleType.CLOCK, WidgetModuleType.ANALOG_CLOCK ->
                        ClockDetailPanel(container = container, onDismiss = onDismiss)
                    WidgetModuleType.CALENDAR ->
                        CalendarDetailPanel(container = container, onDismiss = onDismiss)
                    WidgetModuleType.WEATHER ->
                        WeatherDetailPanel(container = container)
                    WidgetModuleType.TELEMETRY, WidgetModuleType.BATTERY_DETAIL ->
                        TelemetryDetailPanel(container = container, onDismiss = onDismiss)
                    WidgetModuleType.NOTES ->
                        NotesDetailPanel(container = container, matchedTile = matchedTile, onDismiss = onDismiss)
                    WidgetModuleType.NOTIFICATIONS ->
                        NotificationsDetailPanel(container = container, onDismiss = onDismiss)
                    WidgetModuleType.COUNTDOWN, WidgetModuleType.CUSTOM_BANNER ->
                        BannerCountdownDetailPanel(
                            moduleType = moduleType,
                            appWidgetId = appWidgetId,
                            matchedTile = matchedTile,
                            onDismiss = onDismiss,
                        )
                    else ->
                        BannerCountdownDetailPanel(
                            moduleType = moduleType,
                            appWidgetId = appWidgetId,
                            matchedTile = matchedTile,
                            onDismiss = onDismiss,
                        )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClockDetailPanel(
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var stopwatch by remember { mutableStateOf(StopwatchState()) }
    var quickTimer by remember { mutableStateOf(QuickTimerState()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            now = LocalDateTime.now()
            if (quickTimer.isRunning) {
                quickTimer = quickTimer.tick(1)
            }
        }
    }

    LaunchedEffect(stopwatch.isRunning) {
        if (!stopwatch.isRunning) return@LaunchedEffect
        var lastTickMs = System.currentTimeMillis()
        while (stopwatch.isRunning) {
            delay(100L)
            val currentMs = System.currentTimeMillis()
            val delta = (currentMs - lastTickMs).coerceAtLeast(0L)
            lastTickMs = currentMs
            stopwatch = stopwatch.tick(delta)
        }
    }

    RainCard(surfaceStyle = SurfaceStyle.FROSTED_GLASS, contentPadding = 14.dp) {
        val locale = LocalLocale.current.platformLocale
        val timeFmt = if (prefs.use24HourClock) "HH:mm:ss" else "h:mm:ss a"
        Text(
            text = now.format(DateTimeFormatter.ofPattern(timeFmt, locale)),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", locale)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    // Stopwatch
    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
        Text(
            text = "Stopwatch",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = CardDetailPopupFormatter.formatElapsedMs(stopwatch.elapsedMs),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { stopwatch = if (stopwatch.isRunning) stopwatch.pause() else stopwatch.start() },
            ) {
                Text(text = if (stopwatch.isRunning) "Pause" else "Start")
            }
            OutlinedButton(
                onClick = { stopwatch = stopwatch.lap() },
                enabled = stopwatch.elapsedMs > 0L,
            ) {
                Text(text = "Lap")
            }
            TextButton(
                onClick = { stopwatch = stopwatch.reset() },
                enabled = stopwatch.elapsedMs > 0L || stopwatch.lapsMs.isNotEmpty(),
            ) {
                Text(text = "Reset")
            }
        }
        if (stopwatch.lapsMs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            stopwatch.lapsMs.take(4).forEachIndexed { idx, lapMs ->
                val lapNumber = stopwatch.lapsMs.size - idx
                Text(
                    text = "Lap $lapNumber · ${CardDetailPopupFormatter.formatElapsedMs(lapMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // Quick Timer
    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
        Text(
            text = "Quick Timer",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = CardDetailPopupFormatter.formatTimerSeconds(quickTimer.remainingSeconds),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(5, 15, 25, 45).forEach { mins ->
                FilterChip(
                    selected = quickTimer.presetMinutes == mins,
                    onClick = { quickTimer = quickTimer.selectPreset(mins) },
                    label = { Text(text = "${mins}m") },
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { quickTimer = if (quickTimer.isRunning) quickTimer.pause() else quickTimer.start() },
            ) {
                Text(text = if (quickTimer.isRunning) "Pause" else "Start")
            }
            TextButton(onClick = { quickTimer = quickTimer.reset() }) {
                Text(text = "Reset")
            }
        }
    }

    OutlinedButton(
        onClick = {
            openSystemClockApp(context)
            onDismiss()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = "Open Clock")
    }
}

@Composable
private fun CalendarDetailPanel(
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    var hasPermission by remember { mutableStateOf(container.calendarRepository.hasCalendarPermission()) }
    var activeMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var monthEvents by remember { mutableStateOf<List<CalendarEventItem>>(emptyList()) }
    var loadingMonth by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted || container.calendarRepository.hasCalendarPermission()
    }

    LaunchedEffect(hasPermission, activeMonth, prefs.visibleCalendarIds) {
        if (!hasPermission) {
            monthEvents = emptyList()
            return@LaunchedEffect
        }
        loadingMonth = true
        monthEvents = withContext(Dispatchers.IO) {
            container.calendarRepository.queryMonth(activeMonth, prefs.visibleCalendarIds)
        }
        loadingMonth = false
    }

    if (!hasPermission) {
        RainEmptyState(
            iconRes = RainDroidIcons.Calendar,
            title = "Calendar permission required",
            message = "Grant calendar access to browse your monthly events and agenda.",
            primaryActionLabel = "Grant Calendar Access",
            onPrimaryAction = { permLauncher.launch(Manifest.permission.READ_CALENDAR) },
        )
    } else {
        val eventsByDay = remember(monthEvents, activeMonth) {
            CalendarDateMapper.expandMonthDaysWithEvents(monthEvents, activeMonth)
        }
        val cells = remember(activeMonth, eventsByDay) {
            CardDetailPopupFormatter.buildMonthCalendarCells(activeMonth, eventsByDay)
        }
        val today = LocalDate.now()

        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { activeMonth = activeMonth.minusMonths(1) }) {
                    Text(text = "<")
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val monthLocale = LocalLocale.current.platformLocale
                    Text(
                        text = activeMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", monthLocale)),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (loadingMonth) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    }
                }
                TextButton(onClick = { activeMonth = activeMonth.plusMonths(1) }) {
                    Text(text = ">")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dayName ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    week.forEach { cell ->
                        if (cell.date == null) {
                            Spacer(modifier = Modifier.weight(1f).height(34.dp))
                        } else {
                            val isSelected = cell.date == selectedDate
                            val isToday = cell.date == today
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                            isToday -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                            else -> Color.Transparent
                                        },
                                    )
                                    .clickable { selectedDate = cell.date },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = cell.dayNumberLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (cell.eventCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val dayEvents = eventsByDay[selectedDate].orEmpty()
        val locale = LocalLocale.current.platformLocale
        val timeFmt = DateTimeFormatter.ofPattern(if (prefs.use24HourClock) "HH:mm" else "h:mm a", locale)
        val dayFmt = DateTimeFormatter.ofPattern("EEE, MMM d", locale)
        RainCard(surfaceStyle = SurfaceStyle.FROSTED_GLASS, contentPadding = 12.dp) {
            Text(
                text = selectedDate.format(dayFmt),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (dayEvents.isEmpty()) {
                Text(
                    text = "No events on ${selectedDate.format(dayFmt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                dayEvents.forEachIndexed { idx, event ->
                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    val timeText = if (event.allDay) {
                        "All day"
                    } else {
                        Instant.ofEpochMilli(event.startEpochMs)
                            .atZone(ZoneId.systemDefault())
                            .format(timeFmt)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(68.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (event.location.isNotBlank()) {
                                Text(
                                    text = event.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    OutlinedButton(
        onClick = {
            openSystemCalendarApp(context, container)
            onDismiss()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = "Open Calendar")
    }
}

@Composable
private fun WeatherDetailPanel(
    container: AppContainer,
) {
    val scope = rememberCoroutineScope()
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    var snapshot by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        snapshot = container.weatherRepository.loadCachedSnapshot()
        if (prefs.weatherLastError.isNotBlank()) {
            errorMessage = prefs.weatherLastError
        }
    }

    fun triggerRefresh() {
        scope.launch {
            isLoading = true
            errorMessage = null
            when (
                val res = container.weatherRepository.getWeather(
                    locationLabel = prefs.weatherLocationLabel,
                    latitude = prefs.weatherLatitude,
                    longitude = prefs.weatherLongitude,
                    forceRefresh = true,
                )
            ) {
                is WeatherResult.Success -> {
                    snapshot = res.snapshot
                    container.widgetSyncCoordinator.requestRefresh("weather_popup_refresh", debounceMs = 0L)
                }
                is WeatherResult.Error -> {
                    errorMessage = res.reason
                    if (res.cachedFallback != null) {
                        snapshot = res.cachedFallback
                    }
                }
            }
            isLoading = false
        }
    }

    if (!errorMessage.isNullOrBlank()) {
        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 10.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    painter = painterResource(RainDroidIcons.Warning),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    val current = snapshot
    if (current == null) {
        RainEmptyState(
            iconRes = RainDroidIcons.WeatherPartly,
            title = "No forecast cached yet",
            message = "Fetch current conditions and 5-day forecast for ${prefs.weatherLocationLabel}.",
            primaryActionLabel = if (isLoading) "Refreshing..." else "Refresh Forecast",
            onPrimaryAction = { if (!isLoading) triggerRefresh() },
        )
    } else {
        RainCard(surfaceStyle = SurfaceStyle.FROSTED_GLASS, contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        painter = painterResource(RainDroidIcons.forWmoWeatherCode(current.weatherCode, current.isDay)),
                        contentDescription = current.conditionLabel,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Column {
                        Text(
                            text = current.currentTempFormatted(prefs.weatherUseCelsius),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${current.conditionLabel} · ${current.locationLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = { if (!isLoading) triggerRefresh() },
                    enabled = !isLoading,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(text = "Refresh")
                    }
                }
            }
        }

        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
            Text(
                text = "5-Day Forecast",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            current.daily.take(5).forEachIndexed { idx, day ->
                if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                val formatted = CardDetailPopupFormatter.formatForecastDay(
                    day = day,
                    snapshot = current,
                    useCelsius = prefs.weatherUseCelsius,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(RainDroidIcons.forWmoWeatherCode(formatted.weatherCode, true)),
                        contentDescription = formatted.conditionLabel,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatted.dayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatted.conditionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = formatted.highLowLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryDetailPanel(
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val telemetry = remember { container.deviceTelemetryRepository.readSnapshot() }

    RainCard(surfaceStyle = SurfaceStyle.FROSTED_GLASS, contentPadding = 14.dp) {
        TelemetryMeterRow(
            iconRes = RainDroidIcons.Battery,
            label = if (telemetry.isCharging) "Battery (Charging · ${telemetry.networkLabel})" else "Battery (${telemetry.networkLabel})",
            valueText = "${telemetry.batteryPercent}%",
            fraction = telemetry.batteryPercent / 100f,
        )
        Spacer(modifier = Modifier.height(10.dp))
        TelemetryMeterRow(
            iconRes = RainDroidIcons.Ram,
            label = "Memory (RAM)",
            valueText = String.format(Locale.US, "%.1f / %.1f GB (%d%%)", telemetry.ramUsedGb, telemetry.ramTotalGb, telemetry.ramUsedPercent),
            fraction = telemetry.ramUsedPercent / 100f,
        )
        Spacer(modifier = Modifier.height(10.dp))
        TelemetryMeterRow(
            iconRes = RainDroidIcons.Storage,
            label = "Storage Free",
            valueText = String.format(Locale.US, "%.1f / %.1f GB (%d%% used)", telemetry.storageFreeGb, telemetry.storageTotalGb, telemetry.storageUsedPercent),
            fraction = telemetry.storageUsedPercent / 100f,
        )
    }

    OutlinedButton(
        onClick = {
            val primary = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val fallback = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching { context.startActivity(primary); true }.getOrDefault(false)
            if (!ok) {
                runCatching { context.startActivity(fallback) }
            }
            onDismiss()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = "Battery Settings")
    }
}

@Composable
private fun TelemetryMeterRow(
    iconRes: Int,
    label: String,
    valueText: String,
    fraction: Float,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(text = valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotesDetailPanel(
    container: AppContainer,
    matchedTile: GridTileSpec?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allNotes by container.notesRepository.notesFlow.collectAsState(initial = emptyList())
    val pinnedNotes = remember(allNotes, matchedTile) {
        val pinned = allNotes.filter { it.isPinned }
        val filtered = if (matchedTile != null && matchedTile.noteIds.isNotEmpty()) {
            pinned.filter { it.id in matchedTile.noteIds }
        } else {
            pinned
        }
        filtered.ifEmpty { pinned }
    }
    var selectedNoteId by remember(pinnedNotes) {
        mutableStateOf(pinnedNotes.firstOrNull()?.id)
    }
    var newNoteTitle by remember { mutableStateOf("") }
    var newItemText by remember { mutableStateOf("") }

    if (pinnedNotes.isEmpty()) {
        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
            Text(
                text = "No pinned notes",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = newNoteTitle,
                onValueChange = { newNoteTitle = it },
                label = { Text(text = "New note title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val title = newNoteTitle.trim()
                    if (title.isNotEmpty()) {
                        scope.launch {
                            container.notesRepository.upsertNote(
                                title = title,
                                checklist = emptyList(),
                                isPinned = true,
                            )
                            container.widgetSyncCoordinator.requestRefresh("popup_note_added", debounceMs = 0L)
                            newNoteTitle = ""
                        }
                    }
                },
                enabled = newNoteTitle.isNotBlank(),
            ) {
                Text(text = "Add Note")
            }
        }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pinnedNotes.forEach { note ->
                FilterChip(
                    selected = selectedNoteId == note.id,
                    onClick = { selectedNoteId = note.id },
                    label = { Text(text = note.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        val activeNote = pinnedNotes.firstOrNull { it.id == selectedNoteId } ?: pinnedNotes.first()
        val checklist = remember(activeNote.checklistJson) {
            container.notesRepository.decodeChecklist(activeNote.checklistJson)
        }

        RainCard(surfaceStyle = SurfaceStyle.FROSTED_GLASS, contentPadding = 12.dp) {
            Text(
                text = activeNote.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (activeNote.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = activeNote.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (checklist.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                checklist.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    container.notesRepository.toggleChecklistItem(activeNote.id, item.id)
                                    container.widgetSyncCoordinator.requestRefresh("popup_checklist_toggled", debounceMs = 0L)
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(
                                if (item.checked) RainDroidIcons.CheckboxOn else RainDroidIcons.CheckboxOff,
                            ),
                            contentDescription = null,
                            tint = if (item.checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newItemText,
                    onValueChange = { newItemText = it },
                    placeholder = { Text(text = "Add item...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val trimmed = newItemText.trim()
                        if (trimmed.isNotEmpty()) {
                            scope.launch {
                                val nextItems = checklist + ChecklistItem(
                                    id = "chk_${UUID.randomUUID().toString().take(8)}",
                                    text = trimmed,
                                    checked = false,
                                )
                                container.notesRepository.upsertNote(
                                    id = activeNote.id,
                                    title = activeNote.title,
                                    body = activeNote.body,
                                    checklist = nextItems,
                                    isPinned = activeNote.isPinned,
                                    sourcePackage = activeNote.sourcePackage,
                                )
                                container.widgetSyncCoordinator.requestRefresh("popup_checklist_added", debounceMs = 0L)
                                newItemText = ""
                            }
                        }
                    },
                    enabled = newItemText.isNotBlank(),
                ) {
                    Text(text = "Add")
                }
            }
        }
    }

    OutlinedButton(
        onClick = {
            context.startActivity(
                MainActivity.createOpenVaultNotesIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            onDismiss()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = "Open Vault")
    }
}

@Composable
private fun NotificationsDetailPanel(
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    val diagnostic by container.activeMediaSessionRegistry.diagnosticState.collectAsState()
    val rawNotifications by container.notificationSummaryRepository.rawNotifications.collectAsState()
    val notifications = remember(
        rawNotifications,
        prefs.privacyModeEnabled,
        prefs.notificationFilterMode,
        prefs.notificationFilterPackages,
    ) {
        NotificationFilterEngine.apply(
            rawItems = rawNotifications,
            privacyMode = prefs.privacyModeEnabled,
            filterMode = prefs.notificationFilterMode,
            filterPackages = prefs.notificationFilterPackages,
        )
    }

    if (!diagnostic.listenerConnected) {
        RainEmptyState(
            iconRes = RainDroidIcons.Notifications,
            title = "Notification Listener disconnected",
            message = "Enable RainDroid Notification Access so active alerts appear here.",
            primaryActionLabel = "Enable Notification Access",
            onPrimaryAction = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                onDismiss()
            },
        )
    } else if (notifications.isEmpty()) {
        RainEmptyState(
            iconRes = RainDroidIcons.Notifications,
            title = "All caught up",
            message = "No active notifications match your filter rules.",
        )
    } else {
        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
            val locale = LocalLocale.current.platformLocale
            notifications.forEachIndexed { idx, item ->
                if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            container.appLauncherRepository.launchApp(item.packageName)
                            onDismiss()
                        },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.appLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = Instant.ofEpochMilli(item.postTimeEpochMs)
                                .atZone(ZoneId.systemDefault())
                                .format(DateTimeFormatter.ofPattern("h:mm a", locale)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.preview.isNotBlank()) {
                        Text(
                            text = item.preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerCountdownDetailPanel(
    moduleType: WidgetModuleType,
    appWidgetId: Int,
    matchedTile: GridTileSpec?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    RainCard(surfaceStyle = SurfaceStyle.FROSTED_GLASS, contentPadding = 14.dp) {
        when (moduleType) {
            WidgetModuleType.COUNTDOWN -> {
                val cfg = TileConfigCodec.decodeCountdown(matchedTile?.customConfigJson)
                val today = LocalDate.now()
                val targetDate = runCatching { LocalDate.parse(cfg.targetDateIso) }.getOrNull() ?: today.plusDays(30)
                val daysDiff = ChronoUnit.DAYS.between(today, targetDate)
                val headline = when {
                    daysDiff > 0L -> "$daysDiff days left"
                    daysDiff == 0L -> "Today"
                    else -> "${-daysDiff} days ago"
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = cfg.eventTitle.ifBlank { "Countdown" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Target date: $targetDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                val cfg = TileConfigCodec.decodeBanner(matchedTile?.customConfigJson)
                Text(
                    text = cfg.headline.ifBlank { "RainDroid HUD" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (cfg.subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = cfg.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    Button(
        onClick = {
            context.startActivity(
                WidgetCanvasActivity.createIntent(context, appWidgetId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            onDismiss()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = "Customize Card")
    }
}

private fun openSystemClockApp(context: Context) {
    val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val launched = runCatching { context.startActivity(alarmIntent); true }.getOrDefault(false)
    if (!launched) {
        val candidates = listOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
        )
        for (pkg in candidates) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launch != null && runCatching { context.startActivity(launch); true }.getOrDefault(false)) {
                break
            }
        }
    }
}

private fun openSystemCalendarApp(context: Context, container: AppContainer) {
    val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
    ContentUris.appendId(builder, System.currentTimeMillis())
    val intent = Intent(Intent.ACTION_VIEW, builder.build()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val launched = runCatching { context.startActivity(intent); true }.getOrDefault(false)
    if (!launched) {
        container.appLauncherRepository.launchApp("com.google.android.calendar")
    }
}
