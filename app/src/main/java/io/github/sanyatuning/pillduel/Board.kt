package io.github.sanyatuning.pillduel

import kotlin.random.Random

const val COLORS = 3

enum class Kind { VIRUS, SINGLE, LEFT, RIGHT, TOP, BOTTOM }

data class Cell(val color: Int, val kind: Kind)

class Board(val width: Int = 8, val height: Int = 16) {
    private val cells = arrayOfNulls<Cell>(width * height)

    operator fun get(x: Int, y: Int): Cell? = if (inside(x, y)) cells[y * width + x] else null

    operator fun set(x: Int, y: Int, cell: Cell?) {
        cells[y * width + x] = cell
    }

    fun inside(x: Int, y: Int) = x in 0 until width && y in 0 until height

    fun isFree(x: Int, y: Int) = x in 0 until width && y < height && (y < 0 || get(x, y) == null)

    fun at(index: Int) = cells[index]

    val virusCount get() = cells.count { it?.kind == Kind.VIRUS }

    fun findMatches(): Set<Int> {
        val hits = mutableSetOf<Int>()
        collectRuns(height, width, { line, pos -> line * width + pos }, hits)
        collectRuns(width, height, { line, pos -> pos * width + line }, hits)
        return hits
    }

    private fun collectRuns(lines: Int, length: Int, index: (Int, Int) -> Int, hits: MutableSet<Int>) {
        for (line in 0 until lines) {
            var start = 0
            for (pos in 1..length) {
                val color = cells[index(line, start)]?.color
                if (pos < length && color != null && cells[index(line, pos)]?.color == color) continue
                if (color != null && pos - start >= 4) for (p in start until pos) hits += index(line, p)
                start = pos
            }
        }
    }

    fun clear(hits: Set<Int>): Int {
        var viruses = 0
        for (i in hits) {
            val cell = cells[i] ?: continue
            if (cell.kind == Kind.VIRUS) viruses++
            partnerIndex(i, cell.kind)?.let { p -> cells[p]?.let { cells[p] = it.copy(kind = Kind.SINGLE) } }
        }
        hits.forEach { cells[it] = null }
        return viruses
    }

    private fun partnerIndex(i: Int, kind: Kind) = when (kind) {
        Kind.LEFT -> i + 1
        Kind.RIGHT -> i - 1
        Kind.TOP -> i + width
        Kind.BOTTOM -> i - width
        else -> null
    }

    fun fallStep(): Boolean {
        var moved = false
        for (y in height - 2 downTo 0) for (x in 0 until width) {
            val cell = get(x, y) ?: continue
            val canFall = when (cell.kind) {
                Kind.VIRUS, Kind.RIGHT -> false
                Kind.LEFT -> get(x, y + 1) == null && get(x + 1, y + 1) == null
                else -> get(x, y + 1) == null
            }
            if (!canFall) continue
            moveDown(x, y)
            if (cell.kind == Kind.LEFT) moveDown(x + 1, y)
            moved = true
        }
        return moved
    }

    private fun moveDown(x: Int, y: Int) {
        set(x, y + 1, get(x, y))
        set(x, y, null)
    }

    fun addViruses(count: Int, random: Random) {
        val top = maxOf(3, height - 3 - count / 4)
        var placed = 0
        var attempts = 0
        while (placed < count && attempts++ < count * 50) {
            val x = random.nextInt(width)
            val y = random.nextInt(top, height)
            if (get(x, y) != null) continue
            val color = (0 until COLORS).shuffled(random).firstOrNull { longestRun(x, y, it) < 3 } ?: continue
            set(x, y, Cell(color, Kind.VIRUS))
            placed++
        }
    }

    private fun longestRun(x: Int, y: Int, color: Int): Int {
        fun count(dx: Int, dy: Int): Int {
            var n = 0
            var cx = x + dx
            var cy = y + dy
            while (get(cx, cy)?.color == color) {
                n++
                cx += dx
                cy += dy
            }
            return n
        }
        return 1 + maxOf(count(1, 0) + count(-1, 0), count(0, 1) + count(0, -1))
    }

    fun dropGarbage(colors: List<Int>, random: Random) {
        val columns = (0 until width).filter { get(it, 0) == null }.shuffled(random)
        colors.zip(columns).forEach { (color, x) -> set(x, 0, Cell(color, Kind.SINGLE)) }
    }
}
