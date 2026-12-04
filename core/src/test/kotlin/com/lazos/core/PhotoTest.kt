package com.lazos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotoTest {
    @Test fun parsesDraft() {
        val raw = """{"allowed":true,"name":"Lucía","age":16,"gender":"mujer","tagline":"t","personality":"p","backstory":"b","scenario":"s","greeting":"g","speakingStyle":"","likes":["a"],"dislikes":[],"skinColor":"#F2D0B8","hairColor":"#7A5236","eyeColor":"#6B5A3A","outfitColor":"#2EAA4A","hairStyle":"largo","accessory":"NINGUNO","voicePitch":1.1}"""
        val d = PhotoCharacter.parse(raw, "/x.jpg")
        val c = assertNotNull(d.character)
        assertEquals("Lucía", c.name)
        assertEquals(18, c.age) // nunca menor de edad
        assertEquals(HairStyle.LARGO, c.appearance.hairStyle)
        assertEquals(0xFF2EAA4A, c.appearance.outfitColor)
        assertEquals("/x.jpg", c.photoPath)
        assertTrue(Safety.validateCharacter(c).isEmpty())
    }

    @Test fun refusalIsKept() {
        val d = PhotoCharacter.parse("""{"allowed":false,"reason":"Parece menor de edad."}""")
        assertNull(d.character)
        assertEquals("Parece menor de edad.", d.refusal)
    }
}
