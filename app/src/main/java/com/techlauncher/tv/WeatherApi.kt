package com.techlauncher.tv

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

data class HourForecast(val hour: String, val temp: Int, val code: Int, val rain: Int)
data class DayForecast(val date: LocalDate, val code: Int, val max: Int, val min: Int, val rain: Int)

data class Weather(
    val city: String,
    val temp: Int,
    val code: Int,
    val hourly: List<Pair<String, Int>>,
    val feels: Int = temp,
    val humidity: Int = 0,
    val wind: Int = 0,
    val hours: List<HourForecast> = emptyList(),
    val days: List<DayForecast> = emptyList(),
    /** nascer e pôr do sol de hoje, em minutos desde a meia-noite */
    val sunriseMin: Int = 360,
    val sunsetMin: Int = 1080,
)

/** Clima grátis da Open-Meteo (sem chave de API). */
object WeatherApi {
    fun fetch(city: String): Weather? = try {
        val q = URLEncoder.encode(city, "UTF-8")
        val geo = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=pt&format=json"))
        val place = geo.getJSONArray("results").getJSONObject(0)
        val lat = place.getDouble("latitude")
        val lon = place.getDouble("longitude")
        val name = place.getString("name")
        val f = JSONObject(
            get(
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code" +
                    "&hourly=temperature_2m,weather_code,precipitation_probability&forecast_hours=12" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset" +
                    "&forecast_days=7&timezone=auto"
            )
        )
        val cur = f.getJSONObject("current")
        val h = f.getJSONObject("hourly")
        val hTimes = h.getJSONArray("time")
        val hTemps = h.getJSONArray("temperature_2m")
        val hCodes = h.optJSONArray("weather_code")
        val hRain = h.optJSONArray("precipitation_probability")
        val hours = (0 until hTimes.length()).map { i ->
            HourForecast(
                hTimes.getString(i).substring(11, 13) + "h",
                Math.round(hTemps.getDouble(i)).toInt(),
                hCodes?.optInt(i) ?: 0,
                hRain?.optInt(i) ?: 0,
            )
        }
        val d = f.getJSONObject("daily")
        val dTimes = d.getJSONArray("time")
        val days = (0 until dTimes.length()).map { i ->
            DayForecast(
                LocalDate.parse(dTimes.getString(i)),
                d.getJSONArray("weather_code").optInt(i),
                Math.round(d.getJSONArray("temperature_2m_max").getDouble(i)).toInt(),
                Math.round(d.getJSONArray("temperature_2m_min").getDouble(i)).toInt(),
                d.optJSONArray("precipitation_probability_max")?.optInt(i) ?: 0,
            )
        }
        fun minutes(iso: String): Int = try {
            val t = iso.substringAfter('T')
            t.substring(0, 2).toInt() * 60 + t.substring(3, 5).toInt()
        } catch (e: Exception) {
            -1
        }
        val sunrise = minutes(d.getJSONArray("sunrise").optString(0)).takeIf { it >= 0 } ?: 360
        val sunset = minutes(d.getJSONArray("sunset").optString(0)).takeIf { it >= 0 } ?: 1080
        Weather(
            city = name,
            temp = Math.round(cur.getDouble("temperature_2m")).toInt(),
            code = cur.getInt("weather_code"),
            hourly = hours.map { it.hour to it.temp },
            feels = Math.round(cur.optDouble("apparent_temperature", cur.getDouble("temperature_2m"))).toInt(),
            humidity = cur.optInt("relative_humidity_2m"),
            wind = Math.round(cur.optDouble("wind_speed_10m", 0.0)).toInt(),
            hours = hours,
            days = days,
            sunriseMin = sunrise,
            sunsetMin = sunset,
        )
    } catch (e: Exception) {
        null
    }

    fun describe(code: Int): String = when (code) {
        0 -> "Céu limpo"
        1, 2 -> "Parcialmente nublado"
        3 -> "Nublado"
        45, 48 -> "Neblina"
        in 51..57 -> "Garoa"
        in 61..67, in 80..82 -> "Chuva"
        in 71..77, 85, 86 -> "Neve"
        in 95..99 -> "Tempestade"
        else -> "—"
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        return try {
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
