package com.lazos.app

import android.app.Application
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
    data object Ajustes : Screen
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
        navigate(if (s is Screen.Llamada) Screen.Chat(s.characterId) else Screen.Inicio)
    }

    // ---------- Ajustes ----------

    fun updateSettings(transform: (Settings) -> Settings) {
        val new = transform(_state.value.settings)
        store.saveSettings(new)
        _state.update { it.copy(settings = new) }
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
            val botMsg = ChatMessage(Role.PERSONAJE, reply.text, reply.emotion, delta)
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
                voice.speak(reply.text, c.voice) { onSpoken?.invoke() }
            } else {
                onSpoken?.invoke()
            }
        }
    }

    fun speakMessage(characterId: String, msg: ChatMessage) {
        val c = character(characterId) ?: return
        voice.speak(msg.text, c.voice)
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

    override fun onCleared() {
        voice.release()
        super.onCleared()
    }
}
