package com.techlauncher.tv

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Weather(
    val city: String,
    val temp: Int,
    val code: Int,
    val hourly: List<Pair<String, Int>>,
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
                    "&current=temperature_2m,weather_code&hourly=temperature_2m&forecast_hours=6&timezone=auto"
            )
        )
        val cur = f.getJSONObject("current")
        val hourly = f.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        val temps = hourly.getJSONArray("temperature_2m")
        val list = (0 until times.length()).map { i ->
            times.getString(i).substring(11, 13) + "h" to Math.round(temps.getDouble(i)).toInt()
        }
        Weather(name, Math.round(cur.getDouble("temperature_2m")).toInt(), cur.getInt("weather_code"), list)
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
