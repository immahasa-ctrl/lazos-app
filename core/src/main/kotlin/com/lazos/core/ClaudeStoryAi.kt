package com.lazos.core

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.errors.RateLimitException
import com.anthropic.models.messages.Base64ImageSource
import com.anthropic.models.messages.ContentBlockParam
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Motor opcional con Claude (API de Anthropic). Requiere la clave de API de la propia persona
 * usuaria; no es gratuito, así que la app usa por defecto los motores gratuitos.
 */
class ClaudeStoryAi(
    apiKey: String,
    private val model: String = DEFAULT_MODEL,
) : StoryAi {

    override val displayName = "Claude ($model)"

    private val client: AnthropicClient = AnthropicOkHttpClient.builder().apiKey(apiKey).build()

    override suspend fun reply(request: TurnRequest): AiReply = withContext(Dispatchers.IO) {
        val builder = MessageCreateParams.builder()
            .model(model)
            .maxTokens(4000L)
            .system(request.systemPrompt)
            .outputConfig(
                OutputConfig.builder()
                    // Charla breve: poco esfuerzo = respuestas rápidas y baratas.
                    .effort(OutputConfig.Effort.LOW)
                    .format(JsonOutputFormat.builder().schema(replySchema()).build())
                    .build()
            )

        val history = request.history.filter { it.role != Role.SISTEMA }.takeLast(MAX_HISTORY)
        // La conversación debe empezar con un mensaje de la persona usuaria.
        if (history.firstOrNull()?.role == Role.PERSONAJE) builder.addUserMessage("(Empieza la conversación)")
        for (m in history) {
            when (m.role) {
                Role.USUARIO -> builder.addUserMessage(m.text)
                Role.PERSONAJE -> builder.addAssistantMessage(m.text)
                Role.SISTEMA -> Unit
            }
        }
        builder.addUserMessage(request.userText)

        val response = try {
            client.messages().create(builder.build())
        } catch (e: UnauthorizedException) {
            throw StoryAiException("La clave de API de Claude no es válida.", e)
        } catch (e: RateLimitException) {
            throw StoryAiException("Demasiadas peticiones. Espera un momento.", e)
        } catch (e: AnthropicServiceException) {
            throw StoryAiException("Error del servicio de IA (${e.statusCode()}).", e)
        } catch (e: Exception) {
            throw StoryAiException("No se pudo conectar con la IA. Revisa tu conexión.", e)
        }

        if (response.stopReason().orElse(null) == StopReason.REFUSAL) {
            return@withContext AiReply(
                text = "Prefiero que hablemos de otra cosa. ¿Qué tal tu día?",
                emotion = Emotion.PENSATIVA,
            )
        }

        val raw = response.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("")
        ReplyParser.parse(raw)
    }

    override suspend fun characterFromPhoto(jpeg: ByteArray, photoPath: String?): PhotoCharacter.Draft =
        withContext(Dispatchers.IO) {
            val image = Base64ImageSource.builder()
                .data(java.util.Base64.getEncoder().encodeToString(jpeg))
                .mediaType(Base64ImageSource.MediaType.IMAGE_JPEG)
                .build()
            val params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(8000L)
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .addUserMessageOfContentBlockParams(
                    listOf(ContentBlockParam.ofImage(image), ContentBlockParam.ofText(PhotoCharacter.PROMPT))
                )
                .build()
            val response = try {
                client.messages().create(params)
            } catch (e: UnauthorizedException) {
                throw StoryAiException("La clave de API de Claude no es válida.", e)
            } catch (e: AnthropicServiceException) {
                throw StoryAiException("Error del servicio de IA (${e.statusCode()}).", e)
            } catch (e: Exception) {
                throw StoryAiException("No se pudo conectar con la IA. Revisa tu conexión.", e)
            }
            if (response.stopReason().orElse(null) == StopReason.REFUSAL) {
                return@withContext PhotoCharacter.Draft(null, "Esta foto no se puede usar para crear un personaje.")
            }
            PhotoCharacter.parse(response.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString(""), photoPath)
        }

    /** Prueba rápida de la clave. Devuelve null si funciona o el motivo del error. */
    suspend fun testKey(): String? = withContext(Dispatchers.IO) {
        try {
            client.messages().create(
                MessageCreateParams.builder()
                    .model(model)
                    .maxTokens(1000L)
                    .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                    .addUserMessage("Responde solo: OK")
                    .build()
            )
            null
        } catch (e: UnauthorizedException) {
            "La clave no es válida. Cópiala otra vez."
        } catch (e: com.anthropic.errors.PermissionDeniedException) {
            "La clave no tiene permiso para este modelo."
        } catch (e: com.anthropic.errors.BadRequestException) {
            if (e.message.orEmpty().contains("credit", ignoreCase = true)) "No tienes saldo: añade crédito en «Billing»."
            else "Petición rechazada: ${e.message}"
        } catch (e: AnthropicServiceException) {
            "Error del servicio (${e.statusCode()})."
        } catch (e: Exception) {
            "No se pudo conectar. Revisa tu conexión."
        }
    }

    private fun replySchema(): JsonOutputFormat.Schema =
        JsonOutputFormat.Schema.builder()
            .putAdditionalProperty("type", JsonValue.from("object"))
            .putAdditionalProperty(
                "properties", JsonValue.from(
                    mapOf(
                        "text" to mapOf("type" to "string"),
                        "emotion" to mapOf("type" to "string", "enum" to Emotion.entries.map { it.name }),
                        "affinityDelta" to mapOf("type" to "integer"),
                        "memory" to mapOf("type" to "string"),
                        "choices" to mapOf("type" to "array", "items" to mapOf("type" to "string")),
                    )
                )
            )
            .putAdditionalProperty("required", JsonValue.from(listOf("text", "emotion", "affinityDelta", "memory", "choices")))
            .putAdditionalProperty("additionalProperties", JsonValue.from(false))
            .build()

    companion object {
        const val DEFAULT_MODEL = "claude-opus-5-5"
        private const val MAX_HISTORY = 30
    }
}
