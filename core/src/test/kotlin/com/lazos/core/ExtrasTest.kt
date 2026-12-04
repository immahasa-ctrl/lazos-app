package com.lazos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExtrasTest {
    private val aitana = Presets.characters.first()

    @Test fun giftsHaveDailyLimitAndLovedBonus() {
        var rel = Relationship(aitana.id)
        val choco = Gifts.all.first { it.id == "chocolate" }
        assertTrue(Gifts.isLoved(choco, aitana))
        rel = Gifts.give(rel, choco, aitana, true, today = 10)!!
        assertEquals(choco.basePoints + Gifts.LOVED_BONUS, rel.points)
        rel = Gifts.give(rel, choco, aitana, true, today = 10)!!
        rel = Gifts.give(rel, choco, aitana, true, today = 10)!!
        assertNull(Gifts.give(rel, choco, aitana, true, today = 10))
        assertEquals(Gifts.DAILY_LIMIT, Gifts.remainingToday(rel, today = 11))
    }

    @Test fun choicesAreParsed() {
        val r = ReplyParser.parse("""{"text":"Hola","emotion":"ALEGRE","affinityDelta":1,"memory":"","choices":["A","B","C","D"]}""")
        assertEquals(listOf("A", "B", "C"), r.choices)
    }

    @Test fun scenesUnlockWithLevel() {
        assertEquals(1, Scenes.available(AffinityLevel.DESCONOCIDOS).size)
        assertEquals(Scenes.all.size, Scenes.available(AffinityLevel.ALMAS_GEMELAS).size)
    }
}
