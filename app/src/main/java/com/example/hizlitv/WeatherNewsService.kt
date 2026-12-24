package com.example.hizlitv

import android.text.Html
import android.util.Xml
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class CityOption(
    val name: String,
    val lat: Double,
    val lon: Double
)

data class WeatherInfo(
    val cityName: String,
    val currentTemp: Int,
    val currentDesc: String,
    val weatherCode: Int,
    val windKmh: Int,
    val tomorrowMax: Int,
    val tomorrowMin: Int,
    val tomorrowDesc: String
)

object WeatherNewsService {

    val CITIES = listOf(
        CityOption("Narlıdere", 38.393, 26.999),
        CityOption("İzmir", 38.42, 27.14),
        CityOption("İstanbul", 41.01, 28.97),
        CityOption("Ankara", 39.93, 32.85),
        CityOption("Bursa", 40.18, 29.06),
        CityOption("Antalya", 36.89, 30.71),
        CityOption("Adana", 37.00, 35.32),
        CityOption("Konya", 37.87, 32.48),
        CityOption("Trabzon", 41.00, 39.72)
    )

    fun fetchWeather(city: CityOption): WeatherInfo? {
        var conn: HttpURLConnection? = null
        return try {
            // Exact ECMWF IFS model used by Windy.com for the user's coordinates
            val urlStr =
                "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
                    "&current=temperature_2m,weather_code,wind_speed_10m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                    "&models=ecmwf_ifs025&timezone=auto&forecast_days=2"
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val curTemp = Math.round(current.getDouble("temperature_2m")).toInt()
            val curCode = current.getInt("weather_code")
            val windKmh = Math.round(current.optDouble("wind_speed_10m", 0.0)).toInt()

            val daily = root.getJSONObject("daily")
            val maxArr = daily.getJSONArray("temperature_2m_max")
            val minArr = daily.getJSONArray("temperature_2m_min")
            val codeArr = daily.getJSONArray("weather_code")
            val idx = if (maxArr.length() > 1) 1 else 0

            WeatherInfo(
                cityName = city.name,
                currentTemp = curTemp,
                currentDesc = wmoToTurkish(curCode),
                weatherCode = curCode,
                windKmh = windKmh,
                tomorrowMax = Math.round(maxArr.getDouble(idx)).toInt(),
                tomorrowMin = Math.round(minArr.getDouble(idx)).toInt(),
                tomorrowDesc = wmoToTurkish(codeArr.getInt(idx))
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun fetchSozcuHeadlines(): List<String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("https://www.sozcu.com.tr/feeds-son-dakika").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 8.0; TV) AppleWebKit/537.36")
            }
            if (conn.responseCode != 200) return emptyList()
            conn.inputStream.use { parseRssTitles(it) }
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseRssTitles(stream: InputStream): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")
        var inItem = false
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && result.size < 10) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name
                    if (name.equals("item", ignoreCase = true)) {
                        inItem = true
                    } else if (inItem && name.equals("title", ignoreCase = true)) {
                        val raw = parser.nextText().trim()
                        val decoded = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString().trim()
                        if (decoded.isNotEmpty()) result.add(decoded)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true)) {
                        inItem = false
                    }
                }
            }
            eventType = parser.next()
        }
        return result
    }

    private fun wmoToTurkish(code: Int): String = when (code) {
        0 -> "Açık"
        1 -> "Az Bulutlu"
        2 -> "Parçalı Bulutlu"
        3 -> "Bulutlu"
        45, 48 -> "Sisli"
        51, 53, 55, 56, 57 -> "Çiseleyen"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Yağmurlu"
        71, 73, 75, 77, 85, 86 -> "Karlı"
        95, 96, 99 -> "Fırtına"
        else -> "Bulutlu"
    }
}
