package com.raindroid.app.ui.popup

import com.raindroid.app.data.repo.CalendarDateMapper
import com.raindroid.app.data.repo.CalendarEventItem
import com.raindroid.app.data.repo.DailyForecastDay
import com.raindroid.app.data.repo.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class CardDetailPopupStateTest {

    @Test
    fun stopwatchStateTransitionsHandleStartTickLapPauseAndReset() {
        val initial = StopwatchState()
        assertFalse(initial.isRunning)
        assertEquals(0L, initial.elapsedMs)
        // Ticking while paused does not advance
        assertEquals(0L, initial.tick(500L).elapsedMs)
        // Lap at 0ms is ignored
        assertTrue(initial.lap().lapsMs.isEmpty())

        val running = initial.start().tick(1_250L)
        assertTrue(running.isRunning)
        assertEquals(1_250L, running.elapsedMs)
        assertEquals("00:01.2", CardDetailPopupFormatter.formatElapsedMs(running.elapsedMs))

        val lapped = running.lap().tick(2_000L).lap()
        assertEquals(listOf(3_250L, 1_250L), lapped.lapsMs)

        val paused = lapped.pause().tick(9_000L)
        assertFalse(paused.isRunning)
        assertEquals(3_250L, paused.elapsedMs)

        val reset = paused.reset()
        assertFalse(reset.isRunning)
        assertEquals(0L, reset.elapsedMs)
        assertTrue(reset.lapsMs.isEmpty())
    }

    @Test
    fun quickTimerStateTransitionsHandlePresetsCountdownClampingAndReset() {
        val initial = QuickTimerState()
        assertEquals(5, initial.presetMinutes)
        assertEquals(300, initial.remainingSeconds)

        val fifteenMin = initial.selectPreset(15)
        assertEquals(15, fifteenMin.presetMinutes)
        assertEquals(900, fifteenMin.remainingSeconds)
        assertFalse(fifteenMin.isRunning)
        assertEquals("15:00", CardDetailPopupFormatter.formatTimerSeconds(fifteenMin.remainingSeconds))

        val ticked = fifteenMin.start().tick(899)
        assertTrue(ticked.isRunning)
        assertEquals(1, ticked.remainingSeconds)
        assertEquals("00:01", CardDetailPopupFormatter.formatTimerSeconds(ticked.remainingSeconds))

        val finished = ticked.tick(5)
        assertEquals(0, finished.remainingSeconds)
        assertFalse(finished.isRunning)
        assertEquals("00:00", CardDetailPopupFormatter.formatTimerSeconds(finished.remainingSeconds))

        val reset = finished.reset()
        assertEquals(900, reset.remainingSeconds)
        assertFalse(reset.isRunning)
    }

    @Test
    fun formatsFiveDayForecastRowsInCelsiusAndFahrenheit() {
        val snapshot = WeatherSnapshot(
            locationLabel = "Seattle, WA",
            latitude = 47.6,
            longitude = -122.3,
            currentTempC = 14.0,
            weatherCode = 2,
            isDay = true,
            conditionLabel = "Partly Cloudy",
            daily = listOf(
                DailyForecastDay("2026-12-07", 0, 10.0, 4.0),
                DailyForecastDay("2026-12-08", 61, 8.0, 3.0),
                DailyForecastDay("2026-12-09", 2, 11.0, 5.0),
                DailyForecastDay("2026-12-10", 3, 9.0, 4.0),
                DailyForecastDay("2026-12-11", 95, 7.0, 2.0),
            ),
            fetchedAtEpochMs = 1_700_000_000L,
        )

        val celsiusRows = snapshot.daily.map {
            CardDetailPopupFormatter.formatForecastDay(it, snapshot, useCelsius = true, locale = Locale.US)
        }
        assertEquals(5, celsiusRows.size)
        assertEquals("Clear", celsiusRows[0].conditionLabel)
        assertEquals("10°C / 4°C", celsiusRows[0].highLowLabel)
        assertEquals("Rain", celsiusRows[1].conditionLabel)
        assertEquals("Thunderstorm", celsiusRows[4].conditionLabel)

        val fahrenheitRow = CardDetailPopupFormatter.formatForecastDay(
            snapshot.daily[0],
            snapshot,
            useCelsius = false,
            locale = Locale.US,
        )
        assertEquals("50°F / 39°F", fahrenheitRow.highLowLabel)
    }

    @Test
    fun buildsMonthCalendarGridAndMapsDayEvents() {
        val month = YearMonth.of(2026, 12) // Dec 1, 2026 is a Tuesday (2 leading blanks Sun/Mon)
        val eventDate = LocalDate.of(2026, 12, 15)
        val event = CalendarEventItem(
            eventId = 1L,
            calendarId = "1",
            title = "Design Review",
            startEpochMs = 0L,
            endEpochMs = 0L,
            allDay = true,
            colorArgb = 0xFF38BDF8.toInt(),
            startDate = eventDate,
            endDateInclusive = eventDate,
        )
        val eventsByDay = CalendarDateMapper.expandMonthDaysWithEvents(listOf(event), month)
        val cells = CardDetailPopupFormatter.buildMonthCalendarCells(month, eventsByDay)

        assertEquals(0, cells.size % 7)
        assertNull(cells[0].date)
        assertNull(cells[1].date)
        assertEquals(LocalDate.of(2026, 12, 1), cells[2].date)
        val dec15 = cells.first { it.date == eventDate }
        assertEquals("15", dec15.dayNumberLabel)
        assertEquals(1, dec15.eventCount)
        assertEquals(0, cells.first { it.date == LocalDate.of(2026, 12, 16) }.eventCount)
    }
}
