package com.raindroid.app.data.repo

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class WeatherRepositoryTest {

    private class FakeHttpClient(
        private val responder: (String) -> HttpResponseData,
    ) : WeatherHttpClient {
        override suspend fun get(url: String): HttpResponseData = responder(url)
    }

    private val validPayload = """
        {
          "current": {
            "temperature_2m": 18.4,
            "weather_code": 2,
            "is_day": 1
          },
          "daily": {
            "time": ["2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05"],
            "weather_code": [2, 61, 0, 3, 95],
            "temperature_2m_max": [20.5, 16.0, 22.1, 18.0, 15.2],
            "temperature_2m_min": [12.0, 10.2, 11.4, 9.8, 8.1]
          }
        }
    """.trimIndent()

    @Test
    fun parsesCurrentAndFiveDayForecastAndServesFromCacheWithin30Min() = runTest {
        var callCount = 0
        var lastUrl = ""
        var nowMs = 100_000L
        val repo = WeatherRepository(
            preferencesRepository = null,
            httpClient = FakeHttpClient { url ->
                callCount++
                lastUrl = url
                HttpResponseData(200, validPayload)
            },
            clockMs = { nowMs },
        )

        val first = repo.getWeather("San Francisco, CA", 37.77, -122.41)
        assertTrue(first is WeatherResult.Success)
        assertTrue(lastUrl.contains("forecast_days=5"))
        val snap = (first as WeatherResult.Success).snapshot
        assertEquals("Partly Cloudy", snap.conditionLabel)
        assertEquals(5, snap.daily.size)
        assertEquals("2026-12-02", snap.daily[1].dateIso)
        assertEquals("2026-12-05", snap.daily[4].dateIso)
        assertEquals("18°C", snap.currentTempFormatted(useCelsius = true))
        assertEquals("65°F", snap.currentTempFormatted(useCelsius = false))
        assertEquals(1, callCount)

        // Second request within 30 minutes returns cached result without network hit
        nowMs += 10 * 60_000L
        val cached = repo.getWeather("San Francisco, CA", 37.77, -122.41)
        assertTrue(cached is WeatherResult.Success && cached.fromCache)
        assertEquals(1, callCount)
    }

    @Test
    fun surfacesTypedRateLimitAndNetworkCauseErrorsWithCachedFallback() = runTest {
        var mode = 0
        var nowMs = 1_000L
        val repo = WeatherRepository(
            preferencesRepository = null,
            httpClient = FakeHttpClient {
                when (mode) {
                    0 -> HttpResponseData(200, validPayload)
                    1 -> HttpResponseData(429, "Too Many Requests")
                    2 -> throw IOException("outer", IOException("DNS resolution timeout"))
                    else -> HttpResponseData(200, "{broken json")
                }
            },
            clockMs = { nowMs },
        )

        assertTrue(repo.getWeather("Seattle", 47.6, -122.3) is WeatherResult.Success)

        mode = 1
        nowMs += WeatherRepository.CACHE_TTL_MS + 1000L
        val rateLimited = repo.getWeather("Seattle", 47.6, -122.3, forceRefresh = true)
        assertTrue(rateLimited is WeatherResult.Error)
        assertTrue((rateLimited as WeatherResult.Error).reason.contains("429"))
        assertNotNull(rateLimited.cachedFallback)

        mode = 2
        val ioFailure = repo.getWeather("Seattle", 47.6, -122.3, forceRefresh = true)
        assertTrue(ioFailure is WeatherResult.Error)
        assertTrue((ioFailure as WeatherResult.Error).reason.contains("DNS resolution timeout"))

        mode = 3
        val parseFailure = repo.getWeather("Seattle", 47.6, -122.3, forceRefresh = true)
        assertTrue(parseFailure is WeatherResult.Error)
        assertTrue((parseFailure as WeatherResult.Error).reason.contains("parse failure"))
    }
}
