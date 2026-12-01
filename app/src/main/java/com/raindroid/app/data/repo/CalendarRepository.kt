package com.raindroid.app.data.repo

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

data class CalendarAccountInfo(
    val id: String,
    val displayName: String,
    val accountName: String,
    val colorArgb: Int,
)

data class CalendarEventItem(
    val eventId: Long,
    val calendarId: String,
    val title: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val allDay: Boolean,
    val colorArgb: Int,
    val location: String = "",
    val startDate: LocalDate,
    val endDateInclusive: LocalDate,
)

/**
 * Pure date mapper handling Android CalendarProvider UTC all-day spans cleanly without timezone off-by-one shifts.
 */
object CalendarDateMapper {
    fun resolveEventDates(
        startEpochMs: Long,
        endEpochMs: Long,
        allDay: Boolean,
        localZone: ZoneId = ZoneId.systemDefault(),
    ): Pair<LocalDate, LocalDate> {
        return if (allDay) {
            val startDate = Instant.ofEpochMilli(startEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
            val rawEndDate = Instant.ofEpochMilli(endEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
            // Android CalendarContract all-day events use exclusive midnight UTC end timestamps
            val inclusiveEnd = if (rawEndDate.isAfter(startDate)) rawEndDate.minusDays(1) else startDate
            startDate to inclusiveEnd
        } else {
            val startDate = Instant.ofEpochMilli(startEpochMs).atZone(localZone).toLocalDate()
            val safeEnd = endEpochMs.coerceAtLeast(startEpochMs)
            val endDate = Instant.ofEpochMilli(safeEnd).atZone(localZone).toLocalDate()
            startDate to endDate
        }
    }

    fun occursOnDate(event: CalendarEventItem, date: LocalDate): Boolean {
        return !date.isBefore(event.startDate) && !date.isAfter(event.endDateInclusive)
    }

    fun expandMonthDaysWithEvents(
        events: List<CalendarEventItem>,
        month: YearMonth,
    ): Map<LocalDate, List<CalendarEventItem>> {
        val map = LinkedHashMap<LocalDate, MutableList<CalendarEventItem>>()
        val firstDay = month.atDay(1)
        val lastDay = month.atEndOfMonth()
        events.forEach { event ->
            var cursor = if (event.startDate.isBefore(firstDay)) firstDay else event.startDate
            val end = if (event.endDateInclusive.isAfter(lastDay)) lastDay else event.endDateInclusive
            while (!cursor.isAfter(end)) {
                map.getOrPut(cursor) { mutableListOf() }.add(event)
                cursor = cursor.plusDays(1)
            }
        }
        return map
    }
}

class CalendarRepository(
    private val context: Context,
) {
    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun getAvailableCalendars(): List<CalendarAccountInfo> {
        if (!hasCalendarPermission()) return emptyList()
        val results = mutableListOf<CalendarAccountInfo>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
        )
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val acctIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
                while (cursor.moveToNext()) {
                    results += CalendarAccountInfo(
                        id = cursor.getLong(idIdx).toString(),
                        displayName = cursor.getString(nameIdx).orEmpty().ifBlank { "Calendar" },
                        accountName = cursor.getString(acctIdx).orEmpty(),
                        colorArgb = cursor.getInt(colorIdx),
                    )
                }
            }
        }
        return results
    }

    fun queryAgenda(
        visibleCalendarIds: Set<String> = emptySet(),
        daysAhead: Int = 7,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<CalendarEventItem> {
        val today = LocalDate.now(zone)
        val startMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = today.plusDays(daysAhead.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        return queryRange(startMs, endMs, visibleCalendarIds, zone)
    }

    fun queryMonth(
        month: YearMonth,
        visibleCalendarIds: Set<String> = emptySet(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<CalendarEventItem> {
        val startMs = month.atDay(1).minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = month.atEndOfMonth().plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        return queryRange(startMs, endMs, visibleCalendarIds, zone)
    }

    private fun queryRange(
        startMs: Long,
        endMs: Long,
        visibleCalendarIds: Set<String>,
        zone: ZoneId,
    ): List<CalendarEventItem> {
        if (!hasCalendarPermission()) return emptyList()
        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, startMs)
        ContentUris.appendId(uriBuilder, endMs)
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.EVENT_LOCATION,
        )
        val events = mutableListOf<CalendarEventItem>()
        runCatching {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DISPLAY_COLOR)
                val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)

                while (cursor.moveToNext()) {
                    val calId = cursor.getLong(calIdIdx).toString()
                    if (visibleCalendarIds.isNotEmpty() && calId !in visibleCalendarIds) continue
                    val begin = cursor.getLong(beginIdx)
                    val end = cursor.getLong(endIdx)
                    val allDay = cursor.getInt(allDayIdx) == 1
                    val (startDate, endDateInclusive) = CalendarDateMapper.resolveEventDates(
                        startEpochMs = begin,
                        endEpochMs = end,
                        allDay = allDay,
                        localZone = zone,
                    )
                    events += CalendarEventItem(
                        eventId = cursor.getLong(eventIdIdx),
                        calendarId = calId,
                        title = cursor.getString(titleIdx).orEmpty().ifBlank { "(No title)" },
                        startEpochMs = begin,
                        endEpochMs = end,
                        allDay = allDay,
                        colorArgb = cursor.getInt(colorIdx),
                        location = cursor.getString(locIdx).orEmpty(),
                        startDate = startDate,
                        endDateInclusive = endDateInclusive,
                    )
                }
            }
        }
        return events
    }
}
