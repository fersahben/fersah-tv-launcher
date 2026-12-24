package com.example.hizlitv

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AmbilightStatus(
    val available: Boolean,
    val powerOn: Boolean,
    val styleName: String,
    val menuSetting: String
) {
    fun displayLabel(): String {
        if (!available) return "Algılanmadı"
        if (!powerOn || styleName == "OFF") return "Kapalı"
        val styleTr = when (styleName) {
            "FOLLOW_VIDEO" -> "Video Takibi"
            "FOLLOW_AUDIO" -> "Ses Takibi"
            "FOLLOW_COLOR" -> "Sabit Renk"
            "LOUNGE" -> "Lounge Işığı"
            else -> styleName
        }
        val subTr = when (menuSetting) {
            "NATURAL" -> "Doğal"
            "STANDARD" -> "Standart"
            "VIVID" -> "Canlı"
            "GAME" -> "Oyun"
            "IMMERSIVE" -> "Sürükleyici"
            "RELAX" -> "Rahat"
            "ENERGY_ADAPTIVE_BRIGHTNESS" -> "Parlaklık"
            "ENERGY_ADAPTIVE_COLORS" -> "Renkler"
            "PARTY" -> "Parti"
            "VU_METER" -> "Ritim"
            "DEEP_WATER" -> "Mavi Vatan"
            "HOT_LAVA" -> "Kızıl Lav"
            "FRESH_NATURE" -> "Doğa Yeşili"
            "ISF" -> "Sıcak Beyaz"
            else -> menuSetting
        }
        return if (subTr.isNotBlank()) "$styleTr • $subTr" else styleTr
    }
}

object AmbilightService {

    private const val BASE = "http://127.0.0.1:1925/6/ambilight"

    fun fetchStatus(): AmbilightStatus {
        val powerJson = getJson("$BASE/power")
            ?: return AmbilightStatus(false, false, "OFF", "")
        val powerOn = powerJson.optString("power", "Off").equals("On", ignoreCase = true)
        val cfgJson = getJson("$BASE/currentconfiguration")
        val style = cfgJson?.optString("styleName", "OFF") ?: "OFF"
        val setting = cfgJson?.optString("menuSetting", "") ?: ""
        return AmbilightStatus(
            available = true,
            powerOn = powerOn && style != "OFF",
            styleName = style,
            menuSetting = setting
        )
    }

    fun setPower(on: Boolean): Boolean {
        val body = JSONObject().put("power", if (on) "On" else "Off").toString()
        val ok = postJson("$BASE/power", body)
        if (!on) {
            postJson("$BASE/currentconfiguration", JSONObject().put("styleName", "OFF").put("isExpert", false).toString())
        }
        return ok
    }

    fun setStyle(styleName: String, menuSetting: String? = null): Boolean {
        if (styleName != "OFF") {
            postJson("$BASE/power", JSONObject().put("power", "On").toString())
        }
        val obj = JSONObject().apply {
            put("styleName", styleName)
            put("isExpert", false)
            if (!menuSetting.isNullOrBlank()) {
                put("menuSetting", menuSetting)
            }
        }
        return postJson("$BASE/currentconfiguration", obj.toString())
    }

    private fun getJson(urlStr: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1500
                readTimeout = 1500
                requestMethod = "GET"
            }
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun postJson(urlStr: String, body: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1500
                readTimeout = 1500
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }
}
