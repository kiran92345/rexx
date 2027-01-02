package com.rexx.agent.feature.commands

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class WeatherResult(
    val placeName: String,
    val temperatureC: Double,
    val symbolCode: String,
    val attribution: String = "Weather data by MET Norway (CC BY 4.0)"
)

/**
 * Uses MET Norway Locationforecast 2.0 (keyless, global incl. India, CC BY 4.0,
 * commercial use allowed with identifying User-Agent + attribution).
 */
@Singleton
class MetNorwayWeatherClient @Inject constructor() {

    private val json = Json { ignoreUnknownKeys = true }

    private val indianCityCoords = mapOf(
        "hyderabad" to (17.3850 to 78.4867),
        "హైదరాబాద్" to (17.3850 to 78.4867),
        "bengaluru" to (12.9716 to 77.5946),
        "bangalore" to (12.9716 to 77.5946),
        "chennai" to (13.0827 to 80.2707),
        "mumbai" to (19.0760 to 72.8777),
        "delhi" to (28.6139 to 77.2090),
        "new delhi" to (28.6139 to 77.2090),
        "kolkata" to (22.5726 to 88.3639),
        "pune" to (18.5204 to 73.8567),
        "visakhapatnam" to (17.6868 to 83.2185),
        "vizag" to (17.6868 to 83.2185),
        "vijayawada" to (16.5062 to 80.6480),
        "kochi" to (9.9312 to 76.2673),
        "thiruvananthapuram" to (8.5241 to 76.9366),
        "coimbatore" to (11.0168 to 76.9558),
        "madurai" to (9.9252 to 78.1198),
        "jaipur" to (26.9124 to 75.7873),
        "ahmedabad" to (23.0225 to 72.5714)
    )

    suspend fun fetchByCity(city: String, fallbackLatLon: Pair<Double, Double>? = null): Result<WeatherResult> =
        withContext(Dispatchers.IO) {
            val cleanCity = city.trim().ifBlank { "Hyderabad" }
            val coords = indianCityCoords[cleanCity.lowercase()] ?: fallbackLatLon
                ?: return@withContext Result.failure(
                    IllegalArgumentException("City \"$cleanCity\" not in offline coordinate list. Enable location or choose a major city in Settings.")
                )
            fetchByCoords(cleanCity, coords.first, coords.second)
        }

    suspend fun fetchByCoords(placeName: String, lat: Double, lon: Double): Result<WeatherResult> =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val latStr = String.format(java.util.Locale.US, "%.4f", lat)
                val lonStr = String.format(java.util.Locale.US, "%.4f", lon)
                val url = URL(
                    "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=$latStr&lon=$lonStr"
                )
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    // MET Norway terms REQUIRE a unique identifying User-Agent.
                    setRequestProperty("User-Agent", "RexxVoiceAssistant/1.0 (https://github.com/kiran92345/rexx)")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(RuntimeException("Weather service returned HTTP $code"))
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = json.parseToJsonElement(body).jsonObject
                val firstSeries = root["properties"]!!.jsonObject["timeseries"]!!.jsonArray[0].jsonObject
                val data = firstSeries["data"]!!.jsonObject
                val temp = data["instant"]!!.jsonObject["details"]!!.jsonObject["air_temperature"]!!.jsonPrimitive.doubleOrNull
                    ?: return@withContext Result.failure(RuntimeException("Missing temperature value"))
                val symbol = data["next_1_hours"]?.jsonObject?.get("summary")?.jsonObject?.get("symbol_code")?.jsonPrimitive?.content
                    ?: data["next_6_hours"]?.jsonObject?.get("summary")?.jsonObject?.get("symbol_code")?.jsonPrimitive?.content
                    ?: "clear"
                Result.success(
                    WeatherResult(
                        placeName = placeName,
                        temperatureC = temp,
                        symbolCode = symbol.replace("_", " ")
                    )
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }
}
