package com.lazos.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lazos.app.data.EngineType
import com.lazos.app.data.Settings
import com.lazos.app.data.Store
import com.lazos.app.voice.VoiceManager
import com.lazos.core.AffinityEngine
import com.lazos.core.AffinityLevel
import com.lazos.core.AiReply
import com.lazos.core.Character
import com.lazos.core.ChatMessage
import com.lazos.core.ClaudeStoryAi
import com.lazos.core.ConversationMode
import com.lazos.core.Emotion
import com.lazos.core.OfflineStoryAi
import com.lazos.core.OpenAiCompatibleStoryAi
import com.lazos.core.Presets
import com.lazos.core.Relationship
import com.lazos.core.Role
import com.lazos.core.Safety
import com.lazos.core.StoryAi
import com.lazos.core.StoryAiException
import com.lazos.core.TurnRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pantallas de la app. */
sealed interface Screen {
    data object Inicio : Screen
    data object Chats : Screen
    data object Ajustes : Screen
    data class Perfil(val characterId: String) : Screen
    data class Creador(val editId: String? = null) : Screen
    data class Chat(val characterId: String) : Screen
    data class Llamada(val characterId: String) : Screen
}

data class UiState(
    val settings: Settings = Settings(),
    val characters: List<Character> = Presets.characters,
    val relationships: Map<String, Relationship> = emptyMap(),
    val screen: Screen = Screen.Inicio,
    val chat: List<ChatMessage> = emptyList(),
    val thinking: Boolean = false,
    val currentEmotion: Emotion = Emotion.NEUTRAL,
    val error: String? = null,
    /** Aviso temporal, p. ej. "¡Habéis subido a Amigos!". */
    val levelUp: AffinityLevel? = null,
    /** Crear personaje desde foto: análisis en curso, resultado y error. */
    val photoBusy: Boolean = false,
    val photoDraft: Character? = null,
    val photoError: String? = null,
    /** Prueba de la clave de Claude. */
    val keyTesting: Boolean = false,
    val keyResult: String? = null,
    val voiceKeyResult: String? = null,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(app)
    val voice = VoiceManager(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        val custom = store.loadCustomCharacters()
        _state.value = UiState(
            settings = store.loadSettings(),
            characters = Presets.characters + custom,
            relationships = store.loadRelationships(),
        )
        applyVoiceSettings(_state.value.settings)
    }

    // ---------- Voz de IA ----------

    private fun applyVoiceSettings(s: Settings) {
        voice.cloud = if (s.voiceEngine == com.lazos.app.data.VoiceEngine.ELEVENLABS && s.elevenKey.isNotBlank())
            VoiceManager.CloudConfig(s.elevenKey, s.elevenModel) else null
    }

    /**
     * Voz con la que habla el personaje: si usa voces de IA y no tiene una elegida, se le asigna
     * una de la cuenta según su género (siempre la misma para el mismo personaje).
     */
    fun voiceFor(c: Character): com.lazos.core.VoiceSettings {
        val s = _state.value.settings
        if (s.voiceEngine != com.lazos.app.data.VoiceEngine.ELEVENLABS || s.elevenVoices.isEmpty()) {
            return c.voice.copy(aiVoiceId = null)
        }
        if (c.voice.aiVoiceId != null && s.elevenVoices.any { it.id == c.voice.aiVoiceId }) return c.voice
        val g = c.gender.lowercase()
        val wanted = when {
            g.startsWith("muj") || g.startsWith("fem") || g == "chica" -> "female"
            g.startsWith("hom") || g.startsWith("mas") || g == "chico" -> "male"
            else -> ""
        }
        val pool = s.elevenVoices.filter { wanted.isNotEmpty() && it.gender.equals(wanted, true) }.ifEmpty { s.elevenVoices }
        val pick = pool[Math.floorMod(c.id.hashCode(), pool.size)]
        return c.voice.copy(aiVoiceId = pick.id)
    }

    /** Comprueba la clave de ElevenLabs, descarga la lista de voces y activa las voces de IA. */
    fun testElevenKey() {
        val key = _state.value.settings.elevenKey
        _state.update { it.copy(keyTesting = true, voiceKeyResult = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { com.lazos.app.voice.ElevenLabs.listVoices(key) }
            }
            result.onSuccess { voices ->
                updateSettings { it.copy(voiceEngine = com.lazos.app.data.VoiceEngine.ELEVENLABS, elevenVoices = voices) }
                _state.update { it.copy(keyTesting = false, voiceKeyResult = "✅ ¡Funciona! ${voices.size} voces disponibles.") }
            }.onFailure { e ->
                _state.update { it.copy(keyTesting = false, voiceKeyResult = "❌ ${e.message ?: "No se pudo conectar."}") }
            }
        }
    }

    // ---------- Navegación ----------

    fun navigate(screen: Screen) {
        voice.stopSpeaking()
        voice.stopListening()
        when (screen) {
            is Screen.Chat -> openChat(screen.characterId)
            is Screen.Llamada -> openChat(screen.characterId)
            else -> Unit
        }
        _state.update { it.copy(screen = screen, error = null) }
    }

    fun back() {
        val s = _state.value.screen
        navigate(
            when (s) {
                is Screen.Llamada -> Screen.Chat(s.characterId)
                is Screen.Chat -> Screen.Perfil(s.characterId)
                else -> Screen.Inicio
            }
        )
    }

    // ---------- Ajustes ----------

    fun updateSettings(transform: (Settings) -> Settings) {
        val new = transform(_state.value.settings)
        store.saveSettings(new)
        _state.update { it.copy(settings = new) }
        applyVoiceSettings(new)
    }

    /** Comprueba la clave de Claude con una petición mínima y, si funciona, activa Claude. */
    fun testClaudeKey() {
        val s = _state.value.settings
        _state.update { it.copy(keyTesting = true, keyResult = null) }
        viewModelScope.launch {
            val error = ClaudeStoryAi(s.claudeApiKey, s.claudeModel).testKey()
            if (error == null) updateSettings { it.copy(engine = EngineType.CLAUDE) }
            _state.update { it.copy(keyTesting = false, keyResult = error?.let { e -> "❌ $e" } ?: "✅ ¡Funciona! Claude activado.") }
        }
    }

    private fun engine(s: Settings): StoryAi = when (s.engine) {
        EngineType.SIN_CONEXION -> OfflineStoryAi()
        EngineType.GRATUITA -> OpenAiCompatibleStoryAi(
            baseUrl = s.freeBaseUrl,
            apiKey = s.freeApiKey.ifBlank { null },
            model = s.freeModel,
            displayName = s.freeProvider.title,
        )
        EngineType.CLAUDE -> ClaudeStoryAi(s.claudeApiKey, s.claudeModel)
    }

    // ---------- Personajes ----------

    fun character(id: String): Character? = _state.value.characters.firstOrNull { it.id == id }

    fun relationship(id: String): Relationship = _state.value.relationships[id] ?: Relationship(id)

    fun romanceAllowed(c: Character): Boolean = Safety.romanceAllowed(_state.value.settings.userAge, c)

    /** Guarda un personaje creado o editado. Devuelve los errores de validación (vacío si todo bien). */
    fun saveCharacter(c: Character): List<String> {
        val errors = Safety.validateCharacter(c)
        if (errors.isNotEmpty()) return errors
        val custom = _state.value.characters.filter { !it.isPreset && it.id != c.id } + c.copy(isPreset = false)
        store.saveCustomCharacters(custom)
        _state.update { it.copy(characters = Presets.characters + custom) }
        return emptyList()
    }

    fun deleteCharacter(id: String) {
        val custom = _state.value.characters.filter { !it.isPreset && it.id != id }
        store.saveCustomCharacters(custom)
        store.deleteChat(id)
        character(id)?.photoPath?.let { java.io.File(it).delete() }
        val rels = _state.value.relationships - id
        store.saveRelationships(rels)
        _state.update { it.copy(characters = Presets.characters + custom, relationships = rels, screen = Screen.Inicio) }
    }

    fun resetStory(id: String) {
        store.deleteChat(id)
        val rels = _state.value.relationships - id
        store.saveRelationships(rels)
        _state.update { it.copy(relationships = rels) }
        openChat(id)
    }

    // ---------- Personaje desde foto ----------

    /**
     * Copia la foto elegida (reducida) a la memoria privada de la app y pide a la IA una ficha
     * de personaje inspirada en ella. Con el motor sin conexión solo se toman los colores de la foto.
     */
    fun createFromPhoto(uri: Uri) {
        _state.update { it.copy(photoBusy = true, photoError = null, photoDraft = null) }
        viewModelScope.launch {
            try {
                val (path, jpeg, bitmap) = withContext(Dispatchers.IO) { savePhoto(uri) }
                val s = _state.value.settings
                val noVision = s.engine == EngineType.SIN_CONEXION ||
                    (s.engine == EngineType.GRATUITA && s.freeProvider == com.lazos.core.FreeProvider.SIN_CLAVE)
                val draft = if (noVision) {
                    com.lazos.core.PhotoCharacter.Draft(offlineDraft(bitmap, path))
                } else {
                    engine(s).characterFromPhoto(jpeg, path)
                }
                bitmap.recycle()
                if (draft.character == null) {
                    java.io.File(path).delete()
                    _state.update { it.copy(photoBusy = false, photoError = draft.refusal) }
                } else {
                    val note = if (noVision)
                        "He tomado los colores de la foto y la uso como imagen. Para que la IA invente toda la ficha a partir de la foto, activa Google Gemini (gratis) en Perfil › Motor de IA."
                    else null
                    _state.update { it.copy(photoBusy = false, photoDraft = draft.character, photoError = note) }
                }
            } catch (e: StoryAiException) {
                _state.update { it.copy(photoBusy = false, photoError = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(photoBusy = false, photoError = "No se pudo leer la foto.") }
            }
        }
    }

    fun consumePhotoDraft() = _state.update { it.copy(photoDraft = null) }
    fun dismissPhotoError() = _state.update { it.copy(photoError = null) }

    private fun savePhoto(uri: Uri): Triple<String, ByteArray, Bitmap> {
        val app = getApplication<Application>()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        app.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_PHOTO) sample *= 2
        val decoded = app.contentResolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("foto no válida")
        val scale = MAX_PHOTO.toFloat() / maxOf(decoded.width, decoded.height)
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
                .also { if (it != decoded) decoded.recycle() }
        } else decoded
        val out = java.io.ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        val bytes = out.toByteArray()
        val dir = java.io.File(app.filesDir, "fotos").apply { mkdirs() }
        val file = java.io.File(dir, java.util.UUID.randomUUID().toString() + ".jpg")
        file.writeBytes(bytes)
        return Triple(file.absolutePath, bytes, bitmap)
    }

    /** Ficha básica sin IA: colores tomados de la foto (zona de la cara, el pelo y la ropa). */
    private fun offlineDraft(b: Bitmap, path: String): Character {
        fun avg(fx: Float, fy: Float): Long {
            val cx = (b.width * fx).toInt(); val cy = (b.height * fy).toInt()
            val r = maxOf(2, b.width / 40)
            var rs = 0L; var gs = 0L; var bs = 0L; var n = 0
            for (x in (cx - r)..(cx + r)) for (y in (cy - r)..(cy + r)) {
                if (x !in 0 until b.width || y !in 0 until b.height) continue
                val p = b.getPixel(x, y)
                rs += (p shr 16) and 0xFF; gs += (p shr 8) and 0xFF; bs += p and 0xFF; n++
            }
            if (n == 0) return 0xFF888888
            return 0xFF000000 or ((rs / n) shl 16) or ((gs / n) shl 8) or (bs / n)
        }
        return Character(
            name = "",
            age = 25,
            gender = "",
            tagline = "",
            personality = "",
            backstory = "",
            scenario = "",
            greeting = "",
            appearance = com.lazos.core.Appearance(
                skinColor = avg(0.5f, 0.3f),
                hairColor = avg(0.5f, 0.08f),
                outfitColor = avg(0.5f, 0.75f),
                hairStyle = com.lazos.core.HairStyle.LARGO,
            ),
            photoPath = path,
        )
    }

    // ---------- Chat ----------

    private fun openChat(id: String) {
        val c = character(id) ?: return
        var msgs = store.loadChat(id)
        if (msgs.isEmpty()) {
            msgs = listOf(ChatMessage(Role.PERSONAJE, c.greeting, Emotion.ALEGRE))
            store.saveChat(id, msgs)
        }
        _state.update { it.copy(chat = msgs, currentEmotion = msgs.last().emotion, levelUp = null) }
    }

    fun dismissLevelUp() = _state.update { it.copy(levelUp = null) }
    fun dismissError() = _state.update { it.copy(error = null) }

    /**
     * Envía un mensaje al personaje. En modo llamada, al terminar de hablar se llama a [onSpoken].
     */
    fun send(characterId: String, text: String, mode: ConversationMode, onSpoken: (() -> Unit)? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _state.value.thinking) { onSpoken?.invoke(); return }
        val c = character(characterId) ?: return
        val s = _state.value.settings
        val history = _state.value.chat
        val userMsg = ChatMessage(Role.USUARIO, trimmed)
        _state.update { it.copy(chat = it.chat + userMsg, thinking = true, error = null) }

        viewModelScope.launch {
            val rel = relationship(characterId)
            val romance = romanceAllowed(c)
            val request = TurnRequest(c, rel, s.userName.ifBlank { "tú" }, romance, mode, history, trimmed)
            val reply: AiReply = try {
                engine(s).reply(request)
            } catch (e: StoryAiException) {
                _state.update { it.copy(thinking = false, error = e.message) }
                onSpoken?.invoke()
                return@launch
            } catch (e: Exception) {
                _state.update { it.copy(thinking = false, error = "Error inesperado: ${e.message}") }
                onSpoken?.invoke()
                return@launch
            }
            val newRel = AffinityEngine.applyReply(rel, reply, romance)
            val delta = newRel.points - rel.points
            val botMsg = ChatMessage(Role.PERSONAJE, reply.text, reply.emotion, delta, choices = reply.choices)
            val newChat = _state.value.chat + botMsg
            val rels = _state.value.relationships + (characterId to newRel)
            withContext(Dispatchers.IO) {
                store.saveChat(characterId, newChat)
                store.saveRelationships(rels)
            }
            _state.update {
                it.copy(
                    chat = newChat,
                    relationships = rels,
                    thinking = false,
                    currentEmotion = reply.emotion,
                    levelUp = if (newRel.level.ordinal > rel.level.ordinal) newRel.level else it.levelUp,
                )
            }
            if (mode == ConversationMode.LLAMADA || s.autoSpeak) {
                voice.speak(reply.text, voiceFor(c)) { onSpoken?.invoke() }
            } else {
                onSpoken?.invoke()
            }
        }
    }

    /** Último mensaje de cada conversación (para la pantalla de chats). */
    fun lastMessage(characterId: String): ChatMessage? = store.loadChat(characterId).lastOrNull()

    /** Da un regalo gratuito (máximo diario) y deja que el personaje reaccione. */
    fun giveGift(characterId: String, gift: com.lazos.core.Gift) {
        val c = character(characterId) ?: return
        val rel = relationship(characterId)
        val newRel = com.lazos.core.Gifts.give(rel, gift, c, romanceAllowed(c))
        if (newRel == null) {
            _state.update { it.copy(error = "Ya has dado ${com.lazos.core.Gifts.DAILY_LIMIT} regalos hoy. ¡Vuelve mañana!") }
            return
        }
        val rels = _state.value.relationships + (characterId to newRel)
        store.saveRelationships(rels)
        _state.update {
            it.copy(
                relationships = rels,
                levelUp = if (newRel.level.ordinal > rel.level.ordinal) newRel.level else it.levelUp,
            )
        }
        val loved = if (com.lazos.core.Gifts.isLoved(gift, c)) " (¡es algo que le encanta!)" else ""
        send(characterId, "🎁 Te regalo: ${gift.name} ${gift.emoji}$loved", ConversationMode.CHAT)
    }

    fun changeScene(characterId: String, scene: com.lazos.core.Scene) {
        send(characterId, com.lazos.core.Scenes.prompt(scene), ConversationMode.CHAT)
    }

    fun speakMessage(characterId: String, msg: ChatMessage) {
        val c = character(characterId) ?: return
        voice.speak(msg.text, voiceFor(c))
    }

    fun finishCall(characterId: String) {
        val c = character(characterId) ?: return
        val rel = relationship(characterId)
        val newRel = AffinityEngine.applyCallFinished(rel, romanceAllowed(c))
        val rels = _state.value.relationships + (characterId to newRel)
        store.saveRelationships(rels)
        _state.update { it.copy(relationships = rels) }
        navigate(Screen.Chat(characterId))
    }

    companion object {
        private const val MAX_PHOTO = 768
    }

    override fun onCleared() {
        voice.release()
        super.onCleared()
    }
}
