package com.lazos.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.lazos.core.VoiceSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import java.util.UUID

/**
 * Voz gratuita usando los motores del propio móvil:
 *  - Texto a voz (TextToSpeech de Android): cada personaje tiene su tono y velocidad.
 *  - Reconocimiento de voz (SpeechRecognizer de Android) para hablar en la videollamada.
 * No usa servicios de pago.
 */
class VoiceManager(private val context: Context) {

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking

    /** Nivel de "boca abierta" aproximado (0..1) mientras se habla, para animar el avatar. */
    private val _mouth = MutableStateFlow(0f)
    val mouth: StateFlow<Float> = _mouth

    private var ready = false
    private var initFinished = false
    private var onDone: (() -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())
    /** Frase pedida antes de que el motor de voz terminara de arrancar. */
    private var pending: Triple<String, VoiceSettings, (() -> Unit)?>? = null

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        main.post {
            ready = status == TextToSpeech.SUCCESS
            initFinished = true
            pending?.let { (t, v, cb) -> pending = null; speak(t, v, cb) }
        }
    }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { _speaking.value = true }
            override fun onDone(utteranceId: String?) { finish() }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { finish() }
            override fun onError(utteranceId: String?, errorCode: Int) { finish() }
            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                // Abre la boca en cada palabra para que el avatar "hable".
                _mouth.value = if (_mouth.value > 0.5f) 0.35f else 0.9f
            }
        })
    }

    /** Se llama desde el hilo del motor de voz: el aviso se pasa al hilo principal. */
    private fun finish() {
        _speaking.value = false
        _mouth.value = 0f
        val cb = onDone
        onDone = null
        if (cb != null) main.post(cb)
    }

    fun speak(text: String, voice: VoiceSettings, onFinished: (() -> Unit)? = null) {
        val clean = cleanForSpeech(text)
        if (!initFinished) {
            pending = Triple(text, voice, onFinished); return
        }
        if (!ready || clean.isBlank()) {
            onFinished?.invoke(); return
        }
        tts.language = Locale.forLanguageTag(voice.languageTag)
        voice.voiceName?.let { name -> tts.voices?.firstOrNull { it.name == name }?.let { tts.voice = it } }
        tts.setPitch(voice.pitch)
        tts.setSpeechRate(voice.rate)
        onDone = onFinished
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, Bundle(), UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        pending = null
        onDone = null
        tts.stop()
        _speaking.value = false
        _mouth.value = 0f
    }

    /** Lista de voces en español instaladas en el móvil (para el creador de personajes). */
    fun spanishVoices(): List<String> = runCatching {
        tts.voices.orEmpty().filter { it.locale.language == "es" && !it.isNetworkConnectionRequired }
            .map { it.name }.sorted()
    }.getOrDefault(emptyList())

    // ---------- Reconocimiento de voz ----------

    private var recognizer: SpeechRecognizer? = null

    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening

    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial

    fun recognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    /** Escucha una frase. Llama a [onResult] con el texto reconocido (vacío si no se entendió nada). */
    fun listen(onResult: (String) -> Unit) {
        if (!recognitionAvailable()) { onResult(""); return }
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        _partial.value = ""
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _listening.value = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { _listening.value = false }
            override fun onError(error: Int) {
                _listening.value = false
                onResult("")
            }
            override fun onResults(results: Bundle?) {
                _listening.value = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                onResult(text)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                _partial.value = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        r.startListening(intent)
    }

    fun stopListening() {
        recognizer?.cancel()
        _listening.value = false
    }

    fun release() {
        recognizer?.destroy()
        recognizer = null
        tts.stop()
        tts.shutdown()
    }

    companion object {
        /** Quita acotaciones (*sonríe*) y emojis antes de leer en voz alta. */
        fun cleanForSpeech(text: String): String =
            text.replace(Regex("""\*[^*]*\*"""), " ")
                .replace(Regex("""[\p{So}\p{Cn}]"""), "")
                .replace(Regex("""\s+"""), " ")
                .trim()
    }
}
