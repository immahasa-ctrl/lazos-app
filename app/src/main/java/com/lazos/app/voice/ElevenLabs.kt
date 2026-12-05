package com.lazos.app.voice

import com.lazos.core.AiVoice
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

/** Cliente mínimo de la API de ElevenLabs (voces de IA realistas, con la clave de la persona usuaria). */
object ElevenLabs {
    private const val BASE = "https://api.elevenlabs.io/v1"
    private val json = Json { ignoreUnknownKeys = true }

    class Error(message: String) : Exception(message)

    /** Voces disponibles en la cuenta (las prediseñadas y las que la persona haya añadido). */
    fun listVoices(key: String): List<AiVoice> {
        val text = String(request("GET", "$BASE/voices", key, null), Charsets.UTF_8)
        return json.parseToJsonElement(text).jsonObject["voices"]?.jsonArray.orEmpty().mapNotNull { v ->
            val o = v.jsonObject
            val id = o["voice_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            AiVoice(
                id = id,
                name = o["name"]?.jsonPrimitive?.contentOrNull ?: "Voz",
                gender = (o["labels"] as? kotlinx.serialization.json.JsonObject)
                    ?.get("gender")?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }
    }

    /** Convierte texto en audio MP3. */
    fun synthesize(key: String, voiceId: String, model: String, text: String): ByteArray {
        val body = buildJsonObject {
            put("text", text)
            put("model_id", model)
            put("language_code", "es")
        }
        return request("POST", "$BASE/text-to-speech/$voiceId?output_format=mp3_44100_128", key, body.toString())
    }

    private fun request(method: String, url: String, key: String, body: String?): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("xi-api-key", key)
            setRequestProperty("Accept", if (body != null) "audio/mpeg" else "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        try {
            body?.let { b -> conn.outputStream.use { it.write(b.toByteArray(Charsets.UTF_8)) } }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw Error(
                    when {
                        code == 401 -> "La clave de ElevenLabs no es válida."
                        code == 402 || err.contains("quota", true) -> "Se han acabado los caracteres de tu plan de ElevenLabs."
                        code == 429 -> "ElevenLabs está ocupado. Prueba en un momento."
                        else -> "Error de ElevenLabs ($code)."
                    }
                )
            }
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }
}
