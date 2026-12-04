package com.lazos.core

import kotlin.math.min

/** Regalo gratuito que se puede dar a un personaje (sin monedas: solo un límite diario). */
data class Gift(
    val id: String,
    val name: String,
    val emoji: String,
    val basePoints: Int,
    /** Nivel mínimo para poder darlo. */
    val minLevel: AffinityLevel = AffinityLevel.DESCONOCIDOS,
    /** Palabras que, si aparecen en los gustos del personaje, hacen que le encante. */
    val keywords: List<String> = emptyList(),
)

object Gifts {
    const val DAILY_LIMIT = 3
    const val LOVED_BONUS = 6

    val all = listOf(
        Gift("cafe", "Café para llevar", "☕", 3, keywords = listOf("café", "cafe", "té")),
        Gift("flor", "Una flor", "🌷", 4, keywords = listOf("flor", "jardín", "primavera")),
        Gift("chocolate", "Chocolate", "🍫", 4, keywords = listOf("chocolate", "dulce", "magdalena", "pastel")),
        Gift("libro", "Un libro", "📖", 5, AffinityLevel.CONOCIDOS, listOf("libro", "poesía", "lectura", "cuento")),
        Gift("musica", "Una canción dedicada", "🎵", 5, AffinityLevel.CONOCIDOS, listOf("música", "piano", "flamenco", "jazz", "canción")),
        Gift("peluche", "Un peluche", "🧸", 6, AffinityLevel.AMIGOS, listOf("gato", "perro", "animal", "anime")),
        Gift("entradas", "Entradas de cine", "🎟️", 7, AffinityLevel.AMIGOS, listOf("cine", "película", "fútbol", "concierto")),
        Gift("carta", "Una carta escrita a mano", "💌", 8, AffinityLevel.CONFIDENTES),
        Gift("estrella", "Ponerle su nombre a una estrella", "🌟", 10, AffinityLevel.FLECHAZO, listOf("estrella", "cielo", "noche")),
        Gift("ramo", "Un ramo de rosas", "💐", 10, AffinityLevel.FLECHAZO),
    )

    fun available(level: AffinityLevel) = all.filter { level.ordinal >= it.minLevel.ordinal }

    fun isLoved(gift: Gift, character: Character): Boolean {
        val likes = character.likes.joinToString(" ").lowercase()
        return gift.keywords.any { likes.contains(it) }
    }

    fun points(gift: Gift, character: Character) =
        gift.basePoints + if (isLoved(gift, character)) LOVED_BONUS else 0

    /** Regalos que aún se pueden dar hoy. */
    fun remainingToday(rel: Relationship, today: Long = epochDay()): Int =
        if (rel.giftDay != today) DAILY_LIMIT else (DAILY_LIMIT - rel.giftsToday).coerceAtLeast(0)

    /** Aplica un regalo a la relación. Devuelve null si ya no quedan regalos hoy. */
    fun give(rel: Relationship, gift: Gift, character: Character, romanceAllowed: Boolean, today: Long = epochDay()): Relationship? {
        if (remainingToday(rel, today) <= 0) return null
        val cap = if (romanceAllowed) AffinityLevel.MAX_POINTS
        else AffinityLevel.MAX_WITHOUT_ROMANCE.next!!.minPoints - 1
        val giftsToday = if (rel.giftDay == today) rel.giftsToday + 1 else 1
        return rel.copy(
            points = min(cap, rel.points + points(gift, character)),
            giftsGiven = rel.giftsGiven + 1,
            giftsToday = giftsToday,
            giftDay = today,
        )
    }

    fun epochDay(): Long = System.currentTimeMillis() / 86_400_000L
}

/** Escena o cita que cambia el lugar de la historia; se desbloquean con la afinidad. */
data class Scene(val id: String, val title: String, val emoji: String, val minLevel: AffinityLevel, val description: String)

object Scenes {
    val all = listOf(
        Scene("paseo", "Paseo por el parque", "🌳", AffinityLevel.DESCONOCIDOS, "Dais un paseo tranquilo por un parque lleno de gente."),
        Scene("cafe", "Café en una terraza", "☕", AffinityLevel.CONOCIDOS, "Os sentáis en una terraza soleada a tomar algo."),
        Scene("lluvia", "Refugio de la lluvia", "🌧️", AffinityLevel.CONOCIDOS, "Empieza a llover y os refugiáis juntos en un portal."),
        Scene("feria", "Noche de feria", "🎡", AffinityLevel.AMIGOS, "Vais a una feria con luces, música y una noria."),
        Scene("viaje", "Escapada de fin de semana", "🚗", AffinityLevel.CONFIDENTES, "Hacéis una escapada en coche a un pueblo de costa."),
        Scene("atardecer", "Atardecer en la playa", "🌅", AffinityLevel.FLECHAZO, "Veis juntos la puesta de sol sentados en la arena."),
        Scene("cena", "Cena a la luz de las velas", "🕯️", AffinityLevel.ENAMORADOS, "Una cena especial en un restaurante precioso."),
        Scene("estrellas", "Noche bajo las estrellas", "✨", AffinityLevel.ALMAS_GEMELAS, "Tumbados en la hierba, mirando las estrellas y hablando del futuro."),
    )

    fun available(level: AffinityLevel) = all.filter { level.ordinal >= it.minLevel.ordinal }

    /** Texto que se envía a la IA para cambiar de escena. */
    fun prompt(scene: Scene) = "📍 (Cambio de escena: ${scene.title}. ${scene.description} Describe brevemente la escena y continúa la historia.)"
}

/** Recompensas que se desbloquean al subir de nivel. */
object Rewards {
    fun forLevel(level: AffinityLevel): List<String> = when (level) {
        AffinityLevel.DESCONOCIDOS -> listOf("💬 Chat y voz", "🌳 Escena: paseo por el parque", "🎁 Regalos básicos")
        AffinityLevel.CONOCIDOS -> listOf("📹 Videollamadas", "☕ Escenas: café y refugio de la lluvia", "📖 Regalos: libro y canción")
        AffinityLevel.AMIGOS -> listOf("🎡 Escena: noche de feria", "🧸 Regalos: peluche y entradas de cine")
        AffinityLevel.CONFIDENTES -> listOf("🚗 Escena: escapada de fin de semana", "💌 Regalo: carta a mano", "💗 Fondo de corazones en la videollamada")
        AffinityLevel.FLECHAZO -> listOf("🌅 Escena: atardecer en la playa", "🌟 Regalos: estrella y ramo", "😊 Te llama con un apodo cariñoso")
        AffinityLevel.ENAMORADOS -> listOf("🕯️ Escena: cena a la luz de las velas", "💕 Mensajes más románticos")
        AffinityLevel.ALMAS_GEMELAS -> listOf("✨ Escena: noche bajo las estrellas", "💞 Final especial de la historia")
    }
}

/** Logros de la relación. */
data class Achievement(val emoji: String, val title: String, val unlocked: Boolean)

object Achievements {
    fun of(rel: Relationship): List<Achievement> = listOf(
        Achievement("👋", "Primer contacto", rel.messagesExchanged >= 1),
        Achievement("💬", "50 mensajes", rel.messagesExchanged >= 50),
        Achievement("🗨️", "200 mensajes", rel.messagesExchanged >= 200),
        Achievement("📹", "Primera videollamada", rel.callsMade >= 1),
        Achievement("📞", "10 videollamadas", rel.callsMade >= 10),
        Achievement("🎁", "Primer regalo", rel.giftsGiven >= 1),
        Achievement("🎀", "20 regalos", rel.giftsGiven >= 20),
        Achievement("🧠", "Te recuerda 5 cosas", rel.memories.size >= 5),
        Achievement("💓", "Flechazo", rel.level.ordinal >= AffinityLevel.FLECHAZO.ordinal),
        Achievement("💞", "Almas gemelas", rel.level == AffinityLevel.ALMAS_GEMELAS),
    )
}
