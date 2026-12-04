package com.lazos.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Crear un personaje a partir de una foto: la IA mira la imagen y propone una ficha de
 * personaje FICTICIO inspirado en su estilo (aspecto, ambiente, ropa), sin identificar a nadie.
 */
object PhotoCharacter {

    /** Resultado del análisis de la foto. */
    data class Draft(
        val character: Character?,
        /** Motivo por el que no se puede crear (p. ej. la foto parece de un menor). */
        val refusal: String? = null,
    )

    const val PROMPT = """Eres el creador de personajes de una app de historias interactivas.
Mira la foto y crea un personaje FICTICIO y ADULTO inspirado en ella: su aspecto, su estilo, la ropa, el lugar y el ambiente.

Normas:
- No intentes identificar a la persona ni digas quién es, aunque parezca alguien famoso. Inventa un nombre nuevo.
- Si la foto muestra a alguien que parece menor de 18 años, o contenido sexual o violento, NO crees el personaje: pon "allowed": false y explica el motivo en "reason".
- Si la foto no muestra a una persona (un animal, un dibujo, un paisaje), inventa igualmente un personaje humano adulto inspirado en lo que transmite.
- Escribe todo en español de España, con un tono cálido y sugerente, apto para todos los públicos.
- Colores en formato hexadecimal "#RRGGBB" aproximados a los de la foto.

Responde ÚNICAMENTE con un objeto JSON con esta forma:
{"allowed": true, "reason": "", "name": "", "age": 25, "gender": "", "tagline": "", "personality": "", "backstory": "", "scenario": "", "greeting": "", "speakingStyle": "", "likes": [""], "dislikes": [""], "skinColor": "#RRGGBB", "hairColor": "#RRGGBB", "eyeColor": "#RRGGBB", "outfitColor": "#RRGGBB", "hairStyle": "CORTO|LARGO|COLETA|RIZADO|RAPADO", "accessory": "NINGUNO|GAFAS|FLOR|GORRO|PENDIENTES", "voicePitch": 1.0}"""

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Convierte la respuesta de la IA en un borrador de personaje. */
    fun parse(raw: String, photoPath: String? = null): Draft {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return Draft(null, "La IA no ha devuelto una ficha válida. Prueba otra vez.")
        val obj = runCatching { json.parseToJsonElement(raw.substring(start, end + 1)) as JsonObject }
            .getOrElse { return Draft(null, "La IA no ha devuelto una ficha válida. Prueba otra vez.") }

        fun str(k: String) = obj[k]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        fun list(k: String) = (obj[k] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
            ?.filter { it.isNotEmpty() }.orEmpty()

        if (obj["allowed"]?.jsonPrimitive?.booleanOrNull == false) {
            return Draft(null, str("reason").ifBlank { "Esta foto no se puede usar para crear un personaje." })
        }
        val defaults = Appearance()
        val character = Character(
            name = str("name").ifBlank { "Sin nombre" }.take(40),
            age = (obj["age"]?.jsonPrimitive?.intOrNull ?: 25).coerceIn(Safety.ADULT_AGE, 99),
            gender = str("gender"),
            tagline = str("tagline").take(120),
            personality = str("personality").take(600),
            backstory = str("backstory").take(1200),
            scenario = str("scenario").take(600),
            greeting = str("greeting").take(400),
            speakingStyle = str("speakingStyle").take(200),
            likes = list("likes").take(8),
            dislikes = list("dislikes").take(8),
            appearance = Appearance(
                skinColor = hex(str("skinColor")) ?: defaults.skinColor,
                hairColor = hex(str("hairColor")) ?: defaults.hairColor,
                eyeColor = hex(str("eyeColor")) ?: defaults.eyeColor,
                outfitColor = hex(str("outfitColor")) ?: defaults.outfitColor,
                hairStyle = HairStyle.entries.firstOrNull { it.name.equals(str("hairStyle"), true) } ?: HairStyle.CORTO,
                accessory = Accessory.entries.firstOrNull { it.name.equals(str("accessory"), true) } ?: Accessory.NINGUNO,
            ),
            voice = VoiceSettings(pitch = (obj["voicePitch"]?.jsonPrimitive?.floatOrNull ?: 1f).coerceIn(0.5f, 1.8f)),
            photoPath = photoPath,
        )
        return Draft(character)
    }

    /** "#RRGGBB" → color ARGB opaco. */
    fun hex(s: String): Long? {
        val clean = s.removePrefix("#").trim()
        if (clean.length != 6) return null
        return clean.toLongOrNull(16)?.let { 0xFF000000 or it }
    }
}
