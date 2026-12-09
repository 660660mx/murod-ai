package com.murodai.app

import com.murodai.app.memory.MemoryRanker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryRankerTest {
    @Test fun explicitRemember() = assertEquals("men Toshkentda yashayman", MemoryRanker.extractFact("Eslab qol: men Toshkentda yashayman"))
    @Test fun name() = assertEquals("Mening ismim Murodjon", MemoryRanker.extractFact("Mening ismim Murodjon."))
    @Test fun job() = assertEquals("men Android dasturchiman", MemoryRanker.extractFact("men Android dasturchiman"))
    @Test fun question() = assertNull(MemoryRanker.extractFact("Kotlin nima?"))

    @Test fun ranksRelevantFirst() {
        val items = listOf("Sevimli rangi ko'k", "Kotlin dasturchisi", "Toshkentda yashaydi", "Mushugi bor")
        val r = MemoryRanker.rank(items, "Kotlin'da qanday kod yozaman?", 2)
        assertEquals("Kotlin dasturchisi", r.first())
        assertEquals(2, r.size)
    }

    @Test fun emptyItems() = assertTrue(MemoryRanker.rank(emptyList(), "x", 5).isEmpty())
}
