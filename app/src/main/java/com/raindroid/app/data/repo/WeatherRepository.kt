package com.raindroid.app.data.repo

import com.raindroid.app.data.prefs.AppPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Serializable
data class DailyForecastDay(
    val dateIso: String,
    val weatherCode: Int,
    val maxTempC: Double,
    val minTempC: Double,
)

@Serializable
data class WeatherSnapshot(
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val currentTempC: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val conditionLabel: String,
    val daily: List<DailyForecastDay> = emptyList(),
    val fetchedAtEpochMs: Long,
) {
    fun formatTemp(tempC: Double, useCelsius: Boolean): String {
        val value = if (useCelsius) tempC else (tempC * 9.0 / 5.0 + 32.0)
        val unit = if (useCelsius) "°C" else "°F"
        return "${kotlin.math.round(value).toInt()}$unit"
    }

    fun currentTempFormatted(useCelsius: Boolean): String = formatTemp(currentTempC, useCelsius)
}

@Serializable
data class GeocodingSuggestion(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
) {
    val displayLabel: String
        get() = listOf(name, region, country).filter { it.isNotBlank() }.distinct().joinToString(", ")
}

sealed interface WeatherResult {
    data class Success(val snapshot: WeatherSnapshot, val fromCache: Boolean = false) : WeatherResult
    data class Error(val reason: String, val cachedFallback: WeatherSnapshot? = null) : WeatherResult
}

data class HttpResponseData(
    val statusCode: Int,
    val body: String,
)

interface WeatherHttpClient {
    suspend fun get(url: String): HttpResponseData
}

class UrlConnectionWeatherHttpClient : WeatherHttpClient {
    override suspend fun get(url: String): HttpResponseData = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "RainDroid/0.1.0")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            HttpResponseData(statusCode = code, body = body)
        } finally {
            connection.disconnect()
        }
    }
}

@Serializable
private data class OpenMeteoResponse(
    val current: OpenMeteoCurrent? = null,
    val daily: OpenMeteoDaily? = null,
)

@Serializable
private data class OpenMeteoCurrent(
    @SerialName("temperature_2m") val temperature2m: Double,
    @SerialName("weather_code") val weatherCode: Int,
    @SerialName("is_day") val isDay: Int = 1,
)

@Serializable
private data class OpenMeteoDaily(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("temperature_2m_max") val temperatureMax: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val temperatureMin: List<Double> = emptyList(),
)

@Serializable
private data class OpenMeteoGeocodeResponse(
    val results: List<OpenMeteoGeocodeItem> = emptyList(),
)

@Serializable
private data class OpenMeteoGeocodeItem(
    val name: String = "",
    val admin1: String = "",
    val country: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
)

/**
 * Open-Meteo current + 3-day daily weather repository with 30-minute caching and typed error handling.
 * Never swallows network or parse errors; unwraps cause diagnostics cleanly into WeatherResult.Error.
 */
class WeatherRepository(
    private val preferencesRepository: AppPreferencesRepository?,
    private val httpClient: WeatherHttpClient = UrlConnectionWeatherHttpClient(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    private var memoryCache: WeatherSnapshot? = null

    suspend fun getWeather(
        locationLabel: String,
        latitude: Double,
        longitude: Double,
        forceRefresh: Boolean = false,
    ): WeatherResult {
        val now = clockMs()
        val cached = loadCachedSnapshot()
        val isCacheFresh = !forceRefresh &&
            cached != null &&
            (now - cached.fetchedAtEpochMs) < CACHE_TTL_MS &&
            kotlin.math.abs(cached.latitude - latitude) < 0.02 &&
            kotlin.math.abs(cached.longitude - longitude) < 0.02

        if (cached != null && isCacheFresh) {
            return WeatherResult.Success(snapshot = cached, fromCache = true)
        }

        val url = buildForecastUrl(latitude, longitude)
        val response = try {
            httpClient.get(url)
        } catch (err: IOException) {
            val detail = unwrapErrorMessage(err)
            val reason = "Network error while fetching weather: $detail"
            recordError(reason)
            return WeatherResult.Error(reason = reason, cachedFallback = cached)
        } catch (err: Exception) {
            val detail = unwrapErrorMessage(err)
            val reason = "Unexpected weather request failure: $detail"
            recordError(reason)
            return WeatherResult.Error(reason = reason, cachedFallback = cached)
        }

        if (response.statusCode == 429) {
            val reason = "Weather API rate limited (HTTP 429). Please retry shortly."
            recordError(reason)
            return WeatherResult.Error(reason = reason, cachedFallback = cached)
        }
        if (response.statusCode !in 200..299) {
            val reason = "Weather service returned HTTP ${response.statusCode}"
            recordError(reason)
            return WeatherResult.Error(reason = reason, cachedFallback = cached)
        }

        return try {
            val parsed = parseForecastPayload(
                rawBody = response.body,
                locationLabel = locationLabel,
                latitude = latitude,
                longitude = longitude,
                nowEpochMs = now,
            )
            memoryCache = parsed
            persistSuccess(parsed)
            WeatherResult.Success(snapshot = parsed, fromCache = false)
        } catch (err: Exception) {
            val reason = "Weather response parse failure: ${unwrapErrorMessage(err)}"
            recordError(reason)
            WeatherResult.Error(reason = reason, cachedFallback = cached)
        }
    }

    suspend fun searchLocations(query: String): Result<List<GeocodingSuggestion>> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return Result.success(emptyList())
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
        return try {
            val response = httpClient.get(url)
            if (response.statusCode !in 200..299) {
                Result.failure(IllegalStateException("Geocoding service returned HTTP ${response.statusCode}"))
            } else {
                val decoded = json.decodeFromString<OpenMeteoGeocodeResponse>(response.body)
                val suggestions = decoded.results.map { item ->
                    GeocodingSuggestion(
                        name = item.name,
                        region = item.admin1,
                        country = item.country,
                        latitude = item.latitude,
                        longitude = item.longitude,
                    )
                }
                Result.success(suggestions)
            }
        } catch (err: Exception) {
            Result.failure(IllegalStateException(unwrapErrorMessage(err), err))
        }
    }

    suspend fun loadCachedSnapshot(): WeatherSnapshot? {
        memoryCache?.let { return it }
        val raw = preferencesRepository?.snapshot()?.weatherCachedJson.orEmpty()
        if (raw.isBlank()) return null
        return try {
            val decoded = json.decodeFromString<WeatherSnapshot>(raw)
            memoryCache = decoded
            decoded
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseForecastPayload(
        rawBody: String,
        locationLabel: String,
        latitude: Double,
        longitude: Double,
        nowEpochMs: Long,
    ): WeatherSnapshot {
        val dto = json.decodeFromString<OpenMeteoResponse>(rawBody)
        val current = dto.current ?: throw IllegalArgumentException("Missing 'current' weather block")
        val dailyDto = dto.daily
        val dailyList = if (dailyDto != null) {
            val daysCount = minOf(
                dailyDto.time.size,
                dailyDto.weatherCode.size,
                dailyDto.temperatureMax.size,
                dailyDto.temperatureMin.size,
            )
            (0 until daysCount).map { idx ->
                DailyForecastDay(
                    dateIso = dailyDto.time[idx],
                    weatherCode = dailyDto.weatherCode[idx],
                    maxTempC = dailyDto.temperatureMax[idx],
                    minTempC = dailyDto.temperatureMin[idx],
                )
            }
        } else {
            emptyList()
        }
        return WeatherSnapshot(
            locationLabel = locationLabel,
            latitude = latitude,
            longitude = longitude,
            currentTempC = current.temperature2m,
            weatherCode = current.weatherCode,
            isDay = current.isDay == 1,
            conditionLabel = wmoConditionLabel(current.weatherCode),
            daily = dailyList,
            fetchedAtEpochMs = nowEpochMs,
        )
    }

    private suspend fun persistSuccess(snapshot: WeatherSnapshot) {
        val encoded = json.encodeToString(snapshot)
        preferencesRepository?.update { prefs ->
            prefs.copy(
                weatherCachedJson = encoded,
                weatherLastSyncEpochMs = snapshot.fetchedAtEpochMs,
                weatherLastError = "",
            )
        }
    }

    private suspend fun recordError(reason: String) {
        preferencesRepository?.update { prefs ->
            prefs.copy(weatherLastError = reason)
        }
    }

    private fun unwrapErrorMessage(err: Throwable): String {
        val root = err.cause ?: err
        return root.message?.takeIf { it.isNotBlank() } ?: root.javaClass.simpleName
    }

    companion object {
        const val CACHE_TTL_MS: Long = 30L * 60L * 1000L

        fun buildForecastUrl(latitude: Double, longitude: Double): String {
            return "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,weather_code,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&forecast_days=5&timezone=auto"
        }

        fun wmoConditionLabel(code: Int): String = when (code) {
            0 -> "Clear"
            1 -> "Mostly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog"
            51, 53, 55, 56, 57 -> "Drizzle"
            61, 63, 65, 66, 67 -> "Rain"
            71, 73, 75, 77 -> "Snow"
            80, 81, 82 -> "Showers"
            85, 86 -> "Snow Showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Cloudy"
        }
    }
}
