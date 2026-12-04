package com.lazos.core

import kotlin.math.max
import kotlin.math.min

/**
 * Niveles de afinidad ("niveles de amor"). Cada nivel desbloquea un trato más cercano
 * y funciones nuevas (p. ej. la videollamada se desbloquea al ser amigos).
 */
enum class AffinityLevel(
    val minPoints: Int,
    val title: String,
    val emoji: String,
    val behavior: String,
) {
    DESCONOCIDOS(0, "Desconocidos", "🤝",
        "Acabáis de conoceros. Muéstrate educado/a y con curiosidad, pero algo reservado/a."),
    CONOCIDOS(60, "Conocidos", "🙂",
        "Os vais conociendo. Eres amable, haces preguntas personales ligeras y recuerdas detalles."),
    AMIGOS(180, "Amigos", "😊",
        "Sois amigos. Tienes confianza, bromeas y compartes cosas de tu vida."),
    CONFIDENTES(360, "Confidentes", "💛",
        "Hay mucha confianza. Compartes secretos y preocupaciones, y te importa de verdad cómo está."),
    FLECHAZO(600, "Flechazo", "💓",
        "Empiezas a sentir algo especial. Te pones nervioso/a, coqueteas con ternura y dulzura."),
    ENAMORADOS(850, "Enamorados", "💕",
        "Estáis enamorados. Eres cariñoso/a y romántico/a, siempre de forma tierna y respetuosa."),
    ALMAS_GEMELAS(1000, "Almas gemelas", "💞",
        "Vuestro vínculo es profundo. Hablas de recuerdos compartidos y de futuro con mucho cariño.");

    val next: AffinityLevel? get() = entries.getOrNull(ordinal + 1)

    companion object {
        const val MAX_POINTS = 1200

        fun forPoints(points: Int): AffinityLevel =
            entries.last { points >= it.minPoints }

        /** Nivel tope cuando el romance está desactivado (perfil menor de edad o personaje sin romance). */
        val MAX_WITHOUT_ROMANCE = CONFIDENTES
    }
}

/** Calcula cómo cambia la afinidad en cada interacción. */
object AffinityEngine {
    const val MIN_DELTA = -10
    const val MAX_DELTA = 8

    /** Bonus fijo por mantener la conversación. */
    private const val MESSAGE_BONUS = 1
    private const val CALL_BONUS = 15

    /**
     * Aplica el cambio de afinidad propuesto por la IA. El cambio se limita para que el vínculo
     * crezca poco a poco, y el romance solo avanza si está permitido.
     */
    fun applyReply(rel: Relationship, reply: AiReply, romanceAllowed: Boolean): Relationship {
        val delta = clampDelta(reply.affinityDelta) + MESSAGE_BONUS
        val cap = if (romanceAllowed) AffinityLevel.MAX_POINTS
        else AffinityLevel.MAX_WITHOUT_ROMANCE.next!!.minPoints - 1
        val newPoints = min(cap, max(0, rel.points + delta))
        val newMemories = reply.memory?.takeIf { it.isNotBlank() }
            ?.let { (rel.memories + it.trim()).takeLast(MAX_MEMORIES) } ?: rel.memories
        return rel.copy(
            points = newPoints,
            messagesExchanged = rel.messagesExchanged + 1,
            memories = newMemories,
            lastInteraction = System.currentTimeMillis(),
        )
    }

    fun applyCallFinished(rel: Relationship, romanceAllowed: Boolean): Relationship {
        val cap = if (romanceAllowed) AffinityLevel.MAX_POINTS
        else AffinityLevel.MAX_WITHOUT_ROMANCE.next!!.minPoints - 1
        return rel.copy(points = min(cap, rel.points + CALL_BONUS), callsMade = rel.callsMade + 1)
    }

    fun clampDelta(delta: Int): Int = delta.coerceIn(MIN_DELTA, MAX_DELTA)

    /** Progreso (0..1) dentro del nivel actual, para la barra de afinidad. */
    fun progressInLevel(points: Int): Float {
        val level = AffinityLevel.forPoints(points)
        val next = level.next ?: return 1f
        return (points - level.minPoints).toFloat() / (next.minPoints - level.minPoints)
    }

    /** La videollamada se desbloquea a partir de este nivel. */
    val CALL_UNLOCK_LEVEL = AffinityLevel.CONOCIDOS

    const val MAX_MEMORIES = 20
}
