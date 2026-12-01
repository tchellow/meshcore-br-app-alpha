package io.github.thatsfguy.meshcore.android.ui.screens

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

internal data class WeatherForecast(
    val temperatureCelsius: Double,
    val weatherCode: Int,
    val minimumCelsius: Double?,
    val maximumCelsius: Double?,
    val precipitationChancePercent: Int?,
    val windSpeedKmh: Double?,
)

/** Fetches a compact current + today forecast using only the node's coordinates. */
internal object WeatherForecastApi {
    private const val CACHE_DURATION_MS = 30L * 60L * 1000L

    private data class Cache(
        val latitudeCell: Int,
        val longitudeCell: Int,
        val fetchedAtMillis: Long,
        val forecast: WeatherForecast,
    )

    @Volatile
    private var cache: Cache? = null

    suspend fun fetch(
        latitude: Double,
        longitude: Double,
        forceRefresh: Boolean = false,
    ): WeatherForecast = withContext(Dispatchers.IO) {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)

        // Forecast grids are much coarser than this; a 0.01° cell also
        // avoids sending needlessly precise node coordinates to the API.
        val latitudeCell = (latitude * 100.0).roundToInt()
        val longitudeCell = (longitude * 100.0).roundToInt()
        val now = System.currentTimeMillis()
        cache?.takeIf {
            !forceRefresh &&
                it.latitudeCell == latitudeCell &&
                it.longitudeCell == longitudeCell &&
                now - it.fetchedAtMillis < CACHE_DURATION_MS
        }?.let { return@withContext it.forecast }

        val roundedLatitude = latitudeCell / 100.0
        val roundedLongitude = longitudeCell / 100.0
        val query = String.format(
            Locale.US,
            "latitude=%.2f&longitude=%.2f" +
                "&current=temperature_2m,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&temperature_unit=celsius&wind_speed_unit=kmh&timezone=auto&forecast_days=1",
            roundedLatitude,
            roundedLongitude,
        )
        val connection = (URL("https://api.open-meteo.com/v1/forecast?$query")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("Accept", "application/json")
        }

        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("Weather service returned HTTP $responseCode")
            }
            val json = connection.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(json)
            val current = root.getJSONObject("current")
            val daily = root.getJSONObject("daily")
            val temperature = current.getDouble("temperature_2m")
                .takeIf { it.isFinite() }
                ?: throw IOException("Weather response has no current temperature")
            val weatherCode = current.optInt("weather_code", -1)
                .takeIf { it >= 0 }
                ?: throw IOException("Weather response has no condition code")

            fun firstDailyNumber(key: String): Double? {
                val values = daily.optJSONArray(key) ?: return null
                if (values.length() == 0 || values.isNull(0)) return null
                return values.optDouble(0, Double.NaN).takeIf { it.isFinite() }
            }

            val forecast = WeatherForecast(
                temperatureCelsius = temperature,
                weatherCode = weatherCode,
                minimumCelsius = firstDailyNumber("temperature_2m_min"),
                maximumCelsius = firstDailyNumber("temperature_2m_max"),
                precipitationChancePercent = firstDailyNumber("precipitation_probability_max")
                    ?.roundToInt()?.coerceIn(0, 100),
                windSpeedKmh = current.optDouble("wind_speed_10m", Double.NaN)
                    .takeIf { it.isFinite() },
            )
            cache = Cache(latitudeCell, longitudeCell, now, forecast)
            forecast
        } finally {
            connection.disconnect()
        }
    }
}

internal fun weatherDescription(code: Int): String = when (code) {
    0 -> "Céu limpo"
    1 -> "Predominantemente limpo"
    2 -> "Parcialmente nublado"
    3 -> "Nublado"
    45, 48 -> "Neblina"
    51, 53, 55 -> "Garoa"
    56, 57 -> "Garoa congelante"
    61 -> "Chuva fraca"
    63 -> "Chuva moderada"
    65 -> "Chuva forte"
    66, 67 -> "Chuva congelante"
    71, 73, 75, 77 -> "Neve"
    80 -> "Pancadas fracas"
    81 -> "Pancadas moderadas"
    82 -> "Pancadas fortes"
    85, 86 -> "Pancadas de neve"
    95, 96, 99 -> "Trovoadas"
    else -> "Condição não identificada"
}

internal fun weatherEmoji(code: Int): String = when (code) {
    0 -> "☀️"
    1, 2 -> "🌤️"
    3 -> "☁️"
    45, 48 -> "🌫️"
    in 51..67, in 80..82 -> "🌧️"
    in 71..77, 85, 86 -> "🌨️"
    in 95..99 -> "⛈️"
    else -> "🌡️"
}
