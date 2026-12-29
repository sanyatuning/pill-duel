package io.github.sanyatuning.pillduel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BoardTest {
    @Test
    fun fourInARowClearsAndSplitsPartner() {
        val board = Board()
        repeat(3) { board[it, 15] = Cell(0, Kind.VIRUS) }
        board[3, 15] = Cell(0, Kind.LEFT)
        board[4, 15] = Cell(1, Kind.RIGHT)

        val hits = board.findMatches()

        assertEquals(4, hits.size)
        assertEquals(3, board.clear(hits))
        assertEquals(Kind.SINGLE, board[4, 15]?.kind)
    }

    @Test
    fun pairsFallTogetherUntilSupported() {
        val board = Board()
        board[0, 15] = Cell(2, Kind.VIRUS)
        board[0, 10] = Cell(0, Kind.LEFT)
        board[1, 10] = Cell(1, Kind.RIGHT)
        board[5, 3] = Cell(0, Kind.TOP)
        board[5, 4] = Cell(1, Kind.BOTTOM)

        while (board.fallStep()) Unit

        assertEquals(Kind.LEFT, board[0, 14]?.kind)
        assertEquals(Kind.RIGHT, board[1, 14]?.kind)
        assertEquals(Kind.TOP, board[5, 14]?.kind)
        assertEquals(Kind.BOTTOM, board[5, 15]?.kind)
    }

    @Test
    fun virusesNeverStartMatched() {
        val board = Board()
        board.addViruses(84, Random(1))

        assertTrue(board.findMatches().isEmpty())
        assertTrue(board.virusCount > 60)
    }
}
