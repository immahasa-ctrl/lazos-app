package com.lazos.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Petición de un turno de conversación. */
data class TurnRequest(
    val character: Character,
    val relationship: Relationship,
    val userName: String,
    val romanceAllowed: Boolean,
    val mode: ConversationMode,
    /** Historial reciente (sin incluir el mensaje nuevo). */
    val history: List<ChatMessage>,
    val userText: String,
) {
    val systemPrompt: String
        get() = PromptBuilder.systemPrompt(character, relationship, userName, romanceAllowed, mode)
}

/** Motor de IA que genera las respuestas de los personajes. */
interface StoryAi {
    val displayName: String
    suspend fun reply(request: TurnRequest): AiReply

    /** Analiza una foto (JPEG) y propone un personaje ficticio inspirado en ella. */
    suspend fun characterFromPhoto(jpeg: ByteArray, photoPath: String?): PhotoCharacter.Draft =
        throw StoryAiException("Este motor de IA no puede ver fotos. Elige «IA gratuita › Google Gemini» o Claude en Ajustes.")
}

class StoryAiException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Utilidades para convertir la respuesta JSON del modelo en [AiReply]. */
object ReplyParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Instrucción de formato para proveedores sin salida estructurada garantizada. */
    const val JSON_INSTRUCTIONS =
        "Responde ÚNICAMENTE con un objeto JSON válido, sin texto antes ni después, con esta forma exacta: " +
            "{\"text\": \"tu respuesta\", \"emotion\": \"NEUTRAL|ALEGRE|TIMIDA|ENAMORADA|TRISTE|ENFADADA|SORPRENDIDA|PENSATIVA\", " +
            "\"affinityDelta\": 0, \"memory\": \"\", \"choices\": [\"opción 1\", \"opción 2\", \"opción 3\"]}"

    /** Convierte el texto devuelto en un [AiReply]; si no es JSON, usa el texto tal cual. */
    fun parse(raw: String): AiReply {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            runCatching {
                val obj = json.parseToJsonElement(trimmed.substring(start, end + 1)) as JsonObject
                val text = obj["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    return AiReply(
                        text = text,
                        emotion = obj["emotion"]?.jsonPrimitive?.contentOrNull.toEmotion(),
                        affinityDelta = obj["affinityDelta"]?.jsonPrimitive?.intOrNull ?: 0,
                        memory = obj["memory"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                        choices = (obj["choices"] as? JsonArray)
                            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.takeIf { c -> c.isNotEmpty() } }
                            ?.take(3).orEmpty(),
                    )
                }
            }
        }
        return AiReply(text = trimmed.ifEmpty { "…" })
    }

    private fun String?.toEmotion(): Emotion =
        this?.let { name -> Emotion.entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } }
            ?: Emotion.NEUTRAL
}
