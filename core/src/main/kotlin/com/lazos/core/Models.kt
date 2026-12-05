package com.lazos.core

import kotlinx.serialization.Serializable
import java.util.UUID

/** Emociones que el personaje puede mostrar (se usan en el avatar y en la voz). */
@Serializable
enum class Emotion { NEUTRAL, ALEGRE, TIMIDA, ENAMORADA, TRISTE, ENFADADA, SORPRENDIDA, PENSATIVA }

/** Apariencia del avatar dibujado (se usa en el chat y en la videollamada). Colores en ARGB. */
@Serializable
data class Appearance(
    val skinColor: Long = 0xFFF2C9A5,
    val hairColor: Long = 0xFF3B2A20,
    val eyeColor: Long = 0xFF5B3A29,
    val outfitColor: Long = 0xFF7C4DFF,
    val backgroundColor: Long = 0xFFFFE0EC,
    val hairStyle: HairStyle = HairStyle.CORTO,
    val accessory: Accessory = Accessory.NINGUNO,
)

@Serializable
enum class HairStyle { CORTO, LARGO, COLETA, RIZADO, RAPADO }

@Serializable
enum class Accessory { NINGUNO, GAFAS, FLOR, GORRO, PENDIENTES }

/** Voz del personaje: tono y velocidad del motor de texto a voz. */
@Serializable
data class VoiceSettings(
    val pitch: Float = 1.0f,
    val rate: Float = 1.0f,
    val languageTag: String = "es-ES",
    /** Nombre de voz concreta del sistema (opcional). */
    val voiceName: String? = null,
    /** Voz de IA (ElevenLabs) elegida para el personaje. Si es null se asigna una automáticamente. */
    val aiVoiceId: String? = null,
)

/** Voz de IA disponible en la cuenta de ElevenLabs de la persona usuaria. */
@Serializable
data class AiVoice(val id: String, val name: String, val gender: String = "")

@Serializable
data class Character(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    /** Edad del personaje. Las relaciones románticas solo se permiten con personajes adultos (18+). */
    val age: Int,
    val gender: String,
    val tagline: String,
    val personality: String,
    val backstory: String,
    val scenario: String,
    val greeting: String,
    val speakingStyle: String = "",
    val likes: List<String> = emptyList(),
    val dislikes: List<String> = emptyList(),
    val appearance: Appearance = Appearance(),
    val voice: VoiceSettings = VoiceSettings(),
    val romanceEnabled: Boolean = true,
    val isPreset: Boolean = false,
    /** Foto propia del personaje (ruta privada en el móvil). Si existe, se muestra en lugar del avatar dibujado. */
    val photoPath: String? = null,
    /** Categorías para filtrar en la pantalla de inicio (Romance, Aventura, Misterio…). */
    val tags: List<String> = emptyList(),
)

@Serializable
enum class Role { USUARIO, PERSONAJE, SISTEMA }

@Serializable
data class ChatMessage(
    val role: Role,
    val text: String,
    val emotion: Emotion = Emotion.NEUTRAL,
    val affinityDelta: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    /** Opciones de respuesta sugeridas (historias con decisiones). */
    val choices: List<String> = emptyList(),
)

/** Estado de la relación entre la persona usuaria y un personaje. */
@Serializable
data class Relationship(
    val characterId: String,
    val points: Int = 0,
    val messagesExchanged: Int = 0,
    val callsMade: Int = 0,
    val memories: List<String> = emptyList(),
    val lastInteraction: Long = 0,
    val giftsGiven: Int = 0,
    /** Regalos dados hoy (máximo diario, para que el vínculo no se "compre"). */
    val giftsToday: Int = 0,
    val giftDay: Long = 0,
) {
    val level: AffinityLevel get() = AffinityLevel.forPoints(points)
}

/** Modo de conversación: el chat permite narración; la llamada exige frases cortas habladas. */
enum class ConversationMode { CHAT, LLAMADA }

/** Respuesta estructurada que devuelve la IA en cada turno. */
@Serializable
data class AiReply(
    val text: String,
    val emotion: Emotion = Emotion.NEUTRAL,
    /** Cambio de afinidad propuesto por la IA para este turno (se limita en [AffinityEngine]). */
    val affinityDelta: Int = 0,
    /** Dato importante que el personaje debe recordar (opcional). */
    val memory: String? = null,
    /** 2-3 respuestas que la persona puede elegir para seguir la historia. */
    val choices: List<String> = emptyList(),
)
