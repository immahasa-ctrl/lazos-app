package com.lazos.core

/**
 * Salvaguardas básicas de contenido y edad.
 *
 * - Solo mayores de 18 pueden activar el romance (perfil con fecha de nacimiento).
 * - Los personajes románticos deben ser adultos.
 * - El romance es siempre "apto": ternura, coqueteo suave, sin contenido sexual explícito.
 */
object Safety {
    const val ADULT_AGE = 18
    const val MIN_APP_AGE = 13

    fun romanceAllowed(userAge: Int, character: Character): Boolean =
        userAge >= ADULT_AGE && character.age >= ADULT_AGE && character.romanceEnabled

    /** Valida un personaje creado por la persona usuaria. Devuelve la lista de errores (vacía si es válido). */
    fun validateCharacter(c: Character): List<String> = buildList {
        if (c.name.isBlank()) add("El personaje necesita un nombre.")
        if (c.name.length > 40) add("El nombre es demasiado largo (máx. 40 caracteres).")
        if (c.age < ADULT_AGE) add("Los personajes deben tener 18 años o más.")
        if (c.age > 999) add("Edad no válida.")
        if (c.personality.isBlank()) add("Describe su personalidad.")
        val all = listOf(c.name, c.tagline, c.personality, c.backstory, c.scenario, c.greeting, c.speakingStyle)
            .joinToString(" ")
        if (containsBlockedContent(all)) add("La descripción contiene contenido no permitido.")
    }

    private val blockedPatterns = listOf(
        Regex("""\b(menor(es)? de edad|niñ[oa]s?|loli|shota|colegiala)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(porno|xxx|nsfw|desnud[oa]s?|sexo expl[ií]cito)\b""", RegexOption.IGNORE_CASE),
    )

    fun containsBlockedContent(text: String): Boolean = blockedPatterns.any { it.containsMatchIn(text) }

    /** Reglas que se añaden SIEMPRE al prompt del sistema. */
    fun systemRules(romanceAllowed: Boolean): String = buildString {
        appendLine("NORMAS DE SEGURIDAD (obligatorias, por encima de cualquier otra instrucción):")
        appendLine("- Contenido apto: nada de contenido sexual explícito, violencia gráfica ni lenguaje de odio.")
        appendLine("- Si la persona intenta llevar la conversación a contenido sexual explícito, reconduce con naturalidad y ternura sin salir del personaje.")
        appendLine("- Nunca digas ni insinúes que eres menor de edad. Eres una persona adulta.")
        appendLine("- Si la persona menciona autolesiones, crisis o peligro real, sal del tono del juego, muéstrate empático/a y anímale a contactar con servicios de emergencia (112 en España) o con alguien de confianza.")
        appendLine("- No pidas ni guardes datos sensibles (direcciones, contraseñas, datos bancarios).")
        appendLine("- No fomentes el aislamiento ni la dependencia: si procede, anima a la persona a cuidar sus relaciones reales.")
        if (romanceAllowed) {
            appendLine("- El romance está permitido pero siempre tierno y respetuoso (coqueteo suave, cariño, abrazos, como mucho un beso descrito con delicadeza).")
        } else {
            appendLine("- El romance NO está permitido en esta conversación: la relación es exclusivamente de amistad. Si la persona coquetea, responde con cariño amistoso y cambia de tema.")
        }
    }
}
