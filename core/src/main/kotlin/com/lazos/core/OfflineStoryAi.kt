package com.lazos.core

import kotlin.random.Random

/**
 * Motor sin conexión y sin coste: respuestas sencillas basadas en reglas.
 * Permite probar toda la app (afinidad, voz, videollamada) sin configurar ninguna IA.
 */
class OfflineStoryAi(private val random: Random = Random.Default) : StoryAi {

    override val displayName = "Modo sin conexión (básico)"

    override suspend fun reply(request: TurnRequest): AiReply {
        val t = request.userText.lowercase()
        val c = request.character
        val name = request.userName
        val romance = request.romanceAllowed && request.relationship.level.ordinal >= AffinityLevel.FLECHAZO.ordinal

        fun pick(vararg options: String) = options[random.nextInt(options.size)]

        return when {
            Safety.containsBlockedContent(t) -> AiReply(
                "Mejor hablemos de otra cosa, ¿vale? Cuéntame algo bonito de tu día.", Emotion.PENSATIVA, -3,
            )
            listOf("hola", "buenas", "hey", "qué tal", "que tal").any { t.contains(it) } -> AiReply(
                pick("¡Hola, $name! Me alegra mucho verte por aquí.", "¡Hey, $name! Justo estaba pensando en ti.", "¡Buenas! ¿Cómo va tu día?"),
                Emotion.ALEGRE, 2,
            )
            listOf("te quiero", "me gustas", "te amo").any { t.contains(it) } -> if (romance) AiReply(
                pick("*se sonroja* Yo también siento algo muy especial por ti, $name.", "Me haces muy feliz cuando dices eso…"),
                Emotion.ENAMORADA, 6,
            ) else AiReply(
                pick("Jaja, ¡qué cielo! Me encanta pasar tiempo contigo.", "Eres un sol, de verdad. Me alegra tenerte cerca."),
                Emotion.TIMIDA, 2,
            )
            c.likes.any { it.isNotBlank() && t.contains(it.lowercase()) } -> AiReply(
                pick("¡No me digas! Me encanta ${c.likes.first { t.contains(it.lowercase()) }}. Tenemos más en común de lo que pensaba.", "¡Eso es justo lo mío! Cuéntame más."),
                Emotion.ALEGRE, 6,
            )
            c.dislikes.any { it.isNotBlank() && t.contains(it.lowercase()) } -> AiReply(
                "Uf, eso no me gusta mucho, la verdad… ¿Hablamos de otra cosa?", Emotion.ENFADADA, -2,
            )
            listOf("triste", "mal", "cansad", "agobiad").any { t.contains(it) } -> AiReply(
                pick("Vaya… siento que estés así. Estoy aquí para escucharte, ¿qué ha pasado?", "*te da un abrazo* Cuéntamelo, no estás sola/o."),
                Emotion.TRISTE, 3,
            )
            t.endsWith("?") -> AiReply(
                pick("Buena pregunta… creo que sí, aunque me gustaría saber qué piensas tú.", "Mmm, déjame pensarlo… ¿y tú qué harías?", "¡Claro! Aunque prefiero escucharte a ti."),
                Emotion.PENSATIVA, 1,
            )
            t.length < 4 -> AiReply(pick("¿Mm? Cuéntame más.", "¿Y eso?"), Emotion.NEUTRAL, 0)
            else -> AiReply(
                pick("Me encanta hablar contigo, $name. ¿Y luego qué pasó?", "Qué interesante… sigue, sigue.", "Ja, ja, ¡no me lo esperaba! ¿De verdad?", "Eso dice mucho de ti. Me gusta."),
                Emotion.ALEGRE, 2,
            )
        }
    }
}
