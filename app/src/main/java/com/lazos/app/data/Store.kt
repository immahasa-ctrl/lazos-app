package com.lazos.app.data

import android.content.Context
import com.lazos.core.Character
import com.lazos.core.ChatMessage
import com.lazos.core.FreeProvider
import com.lazos.core.Relationship
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Calendar

const val SETTINGS_VERSION = 2

@Serializable
enum class VoiceEngine { MOVIL, ELEVENLABS }

@Serializable
enum class EngineType { SIN_CONEXION, GRATUITA, CLAUDE }

@Serializable
data class Settings(
    val userName: String = "",
    val birthYear: Int = 0,
    val engine: EngineType = EngineType.GRATUITA,
    val freeProvider: FreeProvider = FreeProvider.SIN_CLAVE,
    val freeBaseUrl: String = FreeProvider.SIN_CLAVE.baseUrl,
    val freeModel: String = FreeProvider.SIN_CLAVE.defaultModel,
    /** Versión de los ajustes, para actualizar los de versiones anteriores de la app. */
    val version: Int = 1,
    val freeApiKey: String = "",
    val claudeApiKey: String = "",
    val claudeModel: String = "claude-opus-5-5",
    val autoSpeak: Boolean = true,
    /** Voz: la del móvil (gratis) o voces de IA realistas de ElevenLabs (de pago, con clave propia). */
    val voiceEngine: VoiceEngine = VoiceEngine.MOVIL,
    val elevenKey: String = "",
    val elevenModel: String = "eleven_flash_v2_5",
    val elevenVoices: List<com.lazos.core.AiVoice> = emptyList(),
) {
    val onboarded: Boolean get() = userName.isNotBlank() && birthYear > 0
    val userAge: Int get() = if (birthYear <= 0) 0 else Calendar.getInstance().get(Calendar.YEAR) - birthYear
}

/** Guarda todo en archivos JSON privados de la app (sin servidores, sin cuentas). */
class Store(context: Context) {
    private val dir = File(context.filesDir, "lazos").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    private fun file(name: String) = File(dir, name)

    private fun <T> read(name: String, serializer: kotlinx.serialization.KSerializer<T>, default: T): T =
        runCatching { json.decodeFromString(serializer, file(name).readText()) }.getOrDefault(default)

    private fun <T> write(name: String, serializer: kotlinx.serialization.KSerializer<T>, value: T) {
        val tmp = file("$name.tmp")
        tmp.writeText(json.encodeToString(serializer, value))
        tmp.renameTo(file(name))
    }

    fun loadSettings(): Settings {
        val s = read("settings.json", Settings.serializer(), Settings())
        // Versiones anteriores empezaban en "sin conexión": pasa a la IA gratuita sin clave.
        if (s.version < 2) {
            val upgraded = if (s.engine == EngineType.SIN_CONEXION ||
                (s.engine == EngineType.GRATUITA && s.freeProvider.needsKey && s.freeApiKey.isBlank())
            ) s.copy(
                engine = EngineType.GRATUITA, freeProvider = FreeProvider.SIN_CLAVE,
                freeBaseUrl = FreeProvider.SIN_CLAVE.baseUrl, freeModel = FreeProvider.SIN_CLAVE.defaultModel,
            ) else s
            return upgraded.copy(version = SETTINGS_VERSION).also { saveSettings(it) }
        }
        return s
    }
    fun saveSettings(s: Settings) = write("settings.json", Settings.serializer(), s)

    private val charactersSer = ListSerializer(Character.serializer())
    fun loadCustomCharacters(): List<Character> = read("characters.json", charactersSer, emptyList())
    fun saveCustomCharacters(list: List<Character>) = write("characters.json", charactersSer, list)

    private val relSer = MapSerializer(String.serializer(), Relationship.serializer())
    fun loadRelationships(): Map<String, Relationship> = read("relationships.json", relSer, emptyMap())
    fun saveRelationships(map: Map<String, Relationship>) = write("relationships.json", relSer, map)

    private val msgSer = ListSerializer(ChatMessage.serializer())
    fun loadChat(characterId: String): List<ChatMessage> = read("chat_$characterId.json", msgSer, emptyList())
    fun saveChat(characterId: String, list: List<ChatMessage>) =
        write("chat_$characterId.json", msgSer, list.takeLast(500))

    fun deleteChat(characterId: String) {
        file("chat_$characterId.json").delete()
    }
}
