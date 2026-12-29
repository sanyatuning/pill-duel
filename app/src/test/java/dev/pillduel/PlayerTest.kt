package dev.pillduel

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerTest {
    @Test
    fun playersWithSameSeedGetSameCapsules() {
        val first = Player(0, Speed.LOW, capsuleSeed = 42)
        val second = Player(20, Speed.HIGH, capsuleSeed = 42)

        assertEquals(first.capsule?.parts(), second.capsule?.parts())
        assertEquals(first.next, second.next)
    }
}
