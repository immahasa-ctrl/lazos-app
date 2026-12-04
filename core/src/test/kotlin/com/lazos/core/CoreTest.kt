package com.lazos.core

import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoreTest {
    private val aitana = Presets.characters.first()

    @Test fun levelsByPoints() {
        assertEquals(AffinityLevel.DESCONOCIDOS, AffinityLevel.forPoints(0))
        assertEquals(AffinityLevel.AMIGOS, AffinityLevel.forPoints(200))
        assertEquals(AffinityLevel.ALMAS_GEMELAS, AffinityLevel.forPoints(1100))
    }

    @Test fun deltaIsClampedAndPointsNeverNegative() {
        val rel = Relationship("x", points = 5)
        val up = AffinityEngine.applyReply(rel, AiReply("hola", affinityDelta = 999), romanceAllowed = true)
        assertEquals(5 + AffinityEngine.MAX_DELTA + 1, up.points)
        val down = AffinityEngine.applyReply(rel, AiReply("hola", affinityDelta = -999), romanceAllowed = true)
        assertEquals(0, down.points)
    }

    @Test fun romanceCapWithoutPermission() {
        val rel = Relationship("x", points = 590)
        val r = AffinityEngine.applyReply(rel, AiReply("hola", affinityDelta = 8), romanceAllowed = false)
        assertTrue(r.level.ordinal <= AffinityLevel.MAX_WITHOUT_ROMANCE.ordinal)
    }

    @Test fun safetyRules() {
        assertFalse(Safety.romanceAllowed(16, aitana))
        assertTrue(Safety.romanceAllowed(25, aitana))
        assertTrue(Safety.validateCharacter(aitana.copy(age = 15)).isNotEmpty())
        assertTrue(Safety.validateCharacter(aitana).isEmpty())
    }

    @Test fun presetsAreValid() {
        Presets.characters.forEach { assertTrue(Safety.validateCharacter(it).isEmpty(), it.name) }
    }

    @Test fun parserHandlesJsonAndPlainText() {
        val r = ReplyParser.parse("""Claro: {"text":"¡Hola!","emotion":"alegre","affinityDelta":3,"memory":"Le gusta el mar"}""")
        assertEquals("¡Hola!", r.text)
        assertEquals(Emotion.ALEGRE, r.emotion)
        assertEquals(3, r.affinityDelta)
        assertEquals("Le gusta el mar", r.memory)
        assertEquals("solo texto", ReplyParser.parse("solo texto").text)
    }

    @Test fun promptContainsSafetyAndLevel() {
        val p = PromptBuilder.systemPrompt(aitana, Relationship(aitana.id, points = 700), "Imma", false, ConversationMode.LLAMADA)
        assertTrue(p.contains("Flechazo"))
        assertTrue(p.contains("El romance NO está permitido"))
        assertTrue(p.contains("VIDEOLLAMADA"))
    }

    @Test fun offlineEngineReplies() = runBlocking {
        val ai = OfflineStoryAi(Random(1))
        val req = TurnRequest(aitana, Relationship(aitana.id), "Imma", true, ConversationMode.CHAT, emptyList(), "Me encanta dibujar")
        val r = ai.reply(req)
        assertTrue(r.text.isNotBlank())
        assertTrue(r.affinityDelta > 0)
    }
}
