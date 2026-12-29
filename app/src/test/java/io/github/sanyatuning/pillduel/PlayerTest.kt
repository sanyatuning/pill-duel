package io.github.sanyatuning.pillduel

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerTest {
    @Test
    fun playersWithSameSeedGetSameCapsules() {
        val first = Player(0, Speed.LOW, seed = 42)
        val second = Player(20, Speed.HIGH, seed = 42)

        assertEquals(first.capsule?.parts(), second.capsule?.parts())
        assertEquals(first.next, second.next)
    }

    @Test
    fun playersWithSameSeedAndLevelGetSameBoard() {
        val first = Player(7, Speed.LOW, seed = 42)
        val second = Player(7, Speed.HIGH, seed = 42)

        for (y in 0 until first.board.height) for (x in 0 until first.board.width) {
            assertEquals(first.board[x, y], second.board[x, y])
        }
    }
}
