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
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.lazos.core.VoiceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import java.util.UUID

/**
 * Voz gratuita usando los motores del propio móvil:
 *  - Texto a voz (TextToSpeech de Android): cada personaje tiene su tono y velocidad.
 *  - Reconocimiento de voz (SpeechRecognizer de Android) para hablar en la videollamada.
 * Opcionalmente usa voces de IA realistas de ElevenLabs (de pago, con la clave de la persona usuaria);
 * si fallan, vuelve automáticamente a la voz del móvil.
 */
class VoiceManager(private val context: Context) {

    /** Configuración de la voz de IA. null = usar solo la voz del móvil. */
    data class CloudConfig(val key: String, val model: String)

    @Volatile var cloud: CloudConfig? = null

    /** Último error de la voz de IA (para mostrarlo en pantalla). */
    private val _cloudError = MutableStateFlow<String?>(null)
    val cloudError: StateFlow<String?> = _cloudError

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var cloudJob: Job? = null
    private var player: MediaPlayer? = null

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
            pending?.let { (t, v, cb) -> pending = null; speakDevice(t, v, cb) }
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
        val cfg = cloud
        if (cfg != null && voice.aiVoiceId != null) {
            speakCloud(text, voice, cfg, onFinished)
            return
        }
        speakDevice(text, voice, onFinished)
    }

    /** Voz de IA: descarga el audio, lo reproduce y mueve la boca mientras suena. */
    private fun speakCloud(text: String, voice: VoiceSettings, cfg: CloudConfig, onFinished: (() -> Unit)?) {
        val clean = cleanForSpeech(text)
        stopSpeaking()
        if (clean.isBlank()) { onFinished?.invoke(); return }
        cloudJob = scope.launch {
            _speaking.value = true
            val file = try {
                withContext(Dispatchers.IO) {
                    val audio = ElevenLabs.synthesize(cfg.key, voice.aiVoiceId!!, cfg.model, clean)
                    File(context.cacheDir, "voz.mp3").apply { writeBytes(audio) }
                }
            } catch (e: Exception) {
                _cloudError.value = (e as? ElevenLabs.Error)?.message ?: "No se pudo generar la voz de IA; uso la del móvil."
                _speaking.value = false
                speakDevice(text, voice, onFinished)
                return@launch
            }
            _cloudError.value = null
            val mp = MediaPlayer()
            player = mp
            var done = false
            val finishCloud = {
                if (!done) {
                    done = true
                    _speaking.value = false
                    _mouth.value = 0f
                    runCatching { mp.release() }
                    if (player === mp) player = null
                    onFinished?.invoke()
                }
            }
            try {
                mp.setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
                mp.setDataSource(file.absolutePath)
                mp.setOnCompletionListener { finishCloud() }
                mp.setOnErrorListener { _, _, _ -> finishCloud(); true }
                mp.prepare()
                mp.start()
            } catch (e: Exception) {
                finishCloud(); return@launch
            }
            // Animación de la boca mientras suena el audio.
            var open = false
            while (isActive && !done) {
                open = !open
                _mouth.value = if (open) 0.55f + (Math.random() * 0.4).toFloat() else 0.15f
                delay(110)
            }
        }
    }

    private fun speakDevice(text: String, voice: VoiceSettings, onFinished: (() -> Unit)?) {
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
        cloudJob?.cancel()
        cloudJob = null
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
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
        stopSpeaking()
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
