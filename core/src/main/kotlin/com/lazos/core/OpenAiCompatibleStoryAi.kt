package com.lazos.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

/**
 * Motor gratuito: cualquier servidor con API de chat estilo "OpenAI" (/chat/completions).
 * Sirve para opciones sin coste:
 *  - Ollama o LM Studio en tu propio ordenador (100 % gratis y privado).
 *  - Proveedores con plan gratuito (p. ej. Google Gemini o Groq) con tu propia clave gratuita.
 */
class OpenAiCompatibleStoryAi(
    private val baseUrl: String,
    private val apiKey: String?,
    private val model: String,
    override val displayName: String = "IA gratuita ($model)",
) : StoryAi {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun reply(request: TurnRequest): AiReply = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("model", model)
            put("temperature", 0.9)
            put("max_tokens", 400)
            put("messages", buildJsonArray {
                add(msg("system", request.systemPrompt + "\n\n" + ReplyParser.JSON_INSTRUCTIONS))
                request.history.filter { it.role != Role.SISTEMA }.takeLast(MAX_HISTORY).forEach {
                    add(msg(if (it.role == Role.USUARIO) "user" else "assistant", it.text))
                }
                add(msg("user", request.userText))
            })
        }

        ReplyParser.parse(post(body))
    }

    override suspend fun characterFromPhoto(jpeg: ByteArray, photoPath: String?): PhotoCharacter.Draft =
        withContext(Dispatchers.IO) {
            val dataUrl = "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(jpeg)
            val body = buildJsonObject {
                put("model", model)
                put("max_tokens", 1500)
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", buildJsonArray {
                            add(buildJsonObject { put("type", "text"); put("text", PhotoCharacter.PROMPT) })
                            add(buildJsonObject {
                                put("type", "image_url")
                                put("image_url", buildJsonObject { put("url", dataUrl) })
                            })
                        })
                    })
                })
            }
            val raw = try {
                post(body)
            } catch (e: StoryAiException) {
                throw StoryAiException(e.message + " Puede que este modelo no acepte fotos: prueba con Google Gemini.", e)
            }
            PhotoCharacter.parse(raw, photoPath)
        }

    /**
     * Envía la petición. Si el servicio gratuito pide esperar (402/429 con Retry-After, p. ej. el
     * límite de 1 mensaje cada 30 s de la IA sin clave), espera y lo reintenta solo una vez.
     */
    private fun post(body: JsonObject): String {
        repeat(2) { attempt ->
            try {
                return postOnce(body)
            } catch (e: RetryLater) {
                if (attempt == 1 || e.seconds > MAX_WAIT_SECONDS) {
                    throw StoryAiException("La IA gratuita está ocupada. Espera unos segundos y vuelve a enviar.", e)
                }
                Thread.sleep(e.seconds * 1000L)
            }
        }
        throw StoryAiException("La IA gratuita está ocupada. Espera unos segundos y vuelve a enviar.")
    }

    private class RetryLater(val seconds: Long) : Exception()

    private fun postOnce(body: JsonObject): String {
        val url = URL(baseUrl.trimEnd('/') + "/chat/completions")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (!apiKey.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code == 402 || code == 429) {
                val wait = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull() ?: DEFAULT_WAIT_SECONDS
                throw RetryLater(wait.coerceIn(1, 120))
            }
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            when {
                code == 401 || code == 403 -> throw StoryAiException("La clave de API no es válida.")
                code == 429 -> throw StoryAiException("Has superado el límite gratuito. Espera un poco.")
                code !in 200..299 -> throw StoryAiException("Error del servicio de IA ($code).")
            }
            return json.parseToJsonElement(text).jsonObject["choices"]?.jsonArray
                ?.firstOrNull()?.jsonObject?.get("message")?.jsonObject?.get("content")
                ?.jsonPrimitive?.contentOrNull
                ?: throw StoryAiException("Respuesta vacía de la IA.")
        } catch (e: StoryAiException) {
            throw e
        } catch (e: RetryLater) {
            throw e
        } catch (e: Exception) {
            throw StoryAiException("No se pudo conectar con la IA ($baseUrl). Revisa la conexión.", e)
        } finally {
            conn.disconnect()
        }
    }

    private fun msg(role: String, content: String): JsonObject = buildJsonObject {
        put("role", role)
        put("content", content)
    }

    companion object {
        private const val MAX_HISTORY = 30
        private const val MAX_WAIT_SECONDS = 45L
        private const val DEFAULT_WAIT_SECONDS = 30L
    }
}

/** Proveedores gratuitos preconfigurados (la persona usuaria solo elige y, si hace falta, pega su clave gratuita). */
enum class FreeProvider(
    val title: String,
    val baseUrl: String,
    val defaultModel: String,
    val needsKey: Boolean,
    val help: String,
) {
    SIN_CLAVE(
        "IA gratis sin clave (Pollinations)",
        "https://text.pollinations.ai/v1",
        "openai",
        false,
        "Funciona al instante, sin registrarte ni pegar ninguna clave. Es un servicio gratuito y comunitario: " +
            "permite 1 mensaje cada 30 segundos aprox. (la app espera sola si hace falta) y no puede ver fotos. " +
            "Para respuestas más rápidas y crear personajes desde fotos, usa Google Gemini (también gratis).",
    ),
    GEMINI(
        "Google Gemini (plan gratuito)",
        "https://generativelanguage.googleapis.com/v1beta/openai",
        "gemini-2.5-flash",
        true,
        "Clave gratis en 2 minutos:\n" +
            "1. Abre aistudio.google.com/apikey en el navegador del móvil.\n" +
            "2. Entra con tu cuenta de Google (Gmail).\n" +
            "3. Acepta las condiciones y pulsa «Create API key» (Crear clave de API).\n" +
            "4. Pulsa el icono de copiar junto a la clave (empieza por «AIza…»).\n" +
            "5. Vuelve aquí y pégala en «Clave gratuita».\n" +
            "No pide tarjeta ni cobra nada mientras no actives la facturación.",
    ),
    GROQ(
        "Groq (plan gratuito)",
        "https://api.groq.com/openai/v1",
        "llama-3.3-70b-versatile",
        true,
        "Crea una clave gratuita en console.groq.com.",
    ),
    OLLAMA(
        "Ollama en tu ordenador (gratis y privado)",
        "http://192.168.1.10:11434/v1",
        "llama3.2",
        false,
        "Instala Ollama en tu PC, ejecuta «ollama pull llama3.2» y pon la IP de tu PC en la misma wifi.",
    ),
}
