package com.raindroid.app.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarDateMapperTest {

    @Test
    fun allDayUtcEventDoesNotShiftBackwardInNegativeTimezoneOffset() {
        // 2026-12-10 00:00:00 UTC to 2026-12-13 00:00:00 UTC (3-day all-day event: Dec 10, 11, 12)
        val startUtc = LocalDate.of(2026, 12, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val endUtc = LocalDate.of(2026, 12, 13).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val laZone = ZoneId.of("America/Los_Angeles")

        val (startDate, endDateInclusive) = CalendarDateMapper.resolveEventDates(
            startEpochMs = startUtc,
            endEpochMs = endUtc,
            allDay = true,
            localZone = laZone,
        )
        assertEquals(LocalDate.of(2026, 12, 10), startDate)
        assertEquals(LocalDate.of(2026, 12, 12), endDateInclusive)

        val item = CalendarEventItem(
            eventId = 1L,
            calendarId = "1",
            title = "Conference",
            startEpochMs = startUtc,
            endEpochMs = endUtc,
            allDay = true,
            colorArgb = 0xFF38BDF8.toInt(),
            startDate = startDate,
            endDateInclusive = endDateInclusive,
        )
        assertFalse(CalendarDateMapper.occursOnDate(item, LocalDate.of(2026, 12, 9)))
        assertTrue(CalendarDateMapper.occursOnDate(item, LocalDate.of(2026, 12, 10)))
        assertTrue(CalendarDateMapper.occursOnDate(item, LocalDate.of(2026, 12, 12)))
        assertFalse(CalendarDateMapper.occursOnDate(item, LocalDate.of(2026, 12, 13)))

        val monthMap = CalendarDateMapper.expandMonthDaysWithEvents(listOf(item), YearMonth.of(2026, 12))
        assertEquals(3, monthMap.size)
    }

    @Test
    fun timedEventUsesLocalTimezone() {
        val zone = ZoneId.of("America/New_York")
        val startMs = LocalDate.of(2026, 12, 1).atTime(22, 0).atZone(zone).toInstant().toEpochMilli()
        val endMs = LocalDate.of(2026, 12, 1).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()

        val (startDate, endDate) = CalendarDateMapper.resolveEventDates(startMs, endMs, allDay = false, localZone = zone)
        assertEquals(LocalDate.of(2026, 12, 1), startDate)
        assertEquals(LocalDate.of(2026, 12, 1), endDate)
    }
}
