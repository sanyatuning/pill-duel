package dev.pillduel

import kotlin.random.Random

enum class Button { LEFT, RIGHT, UP, DOWN, A, B, START, BACK }

enum class Speed(val dropMs: Long, val label: String) {
    LOW(800, "Lassú"),
    MED(500, "Közepes"),
    HIGH(280, "Gyors"),
}

enum class Sound { MOVE, ROTATE, LAND, CLEAR, ATTACK, GARBAGE, WIN, LOSE, COUNT, GO }

enum class Phase { FALLING, CLEARING, SETTLING, WAITING, LOST, WON }

data class Placed(val x: Int, val y: Int, val cell: Cell)

class Capsule(var x: Int, var y: Int, var horizontal: Boolean, var first: Int, var second: Int) {
    fun parts(x: Int = this.x, y: Int = this.y, horizontal: Boolean = this.horizontal) =
        if (horizontal) listOf(Placed(x, y, Cell(first, Kind.LEFT)), Placed(x + 1, y, Cell(second, Kind.RIGHT)))
        else listOf(Placed(x, y, Cell(first, Kind.BOTTOM)), Placed(x, y - 1, Cell(second, Kind.TOP)))
}

class Player(
    val level: Int,
    val speed: Speed,
    seed: Long,
    private val random: Random = Random.Default,
    private val sound: (Sound) -> Unit = {},
) {
    private val capsuleRandom = Random(seed + 1)
    val board = Board().apply { addViruses(minOf(84, (level + 1) * 4), Random(seed)) }
    var capsule: Capsule? = null
        private set
    var next = randomPair()
        private set
    var phase = Phase.FALLING
        private set
    var phaseMs = 0L
        private set
    var score = 0
        private set
    var clearing: Set<Int> = emptySet()
        private set
    val incoming = mutableListOf<Int>()
    var outgoing = 0

    private var dropMs = 0L
    private var repeatMs = 0L
    private var placedCount = 0
    private var chainGroups = 0
    private var softDropArmed = false
    private var garbageFalling = false
    private var lockMs = 0L
    private val held = mutableSetOf<Button>()

    init {
        spawn()
    }

    private fun randomPair() = capsuleRandom.nextInt(COLORS) to capsuleRandom.nextInt(COLORS)

    fun press(button: Button) {
        held += button
        if (phase != Phase.FALLING) return
        when (button) {
            Button.LEFT, Button.RIGHT -> {
                repeatMs = 0
                shift(if (button == Button.LEFT) -1 else 1)
            }
            Button.A -> rotate(clockwise = true)
            Button.B -> rotate(clockwise = false)
            Button.DOWN -> softDropArmed = true
            else -> {}
        }
    }

    fun release(button: Button) {
        held -= button
    }

    fun update(dt: Long) {
        phaseMs += dt
        when (phase) {
            Phase.FALLING -> fall(dt)
            Phase.CLEARING -> if (phaseMs >= CLEAR_MS) finishClear()
            Phase.SETTLING -> if (phaseMs >= if (garbageFalling) GARBAGE_FALL_MS else SETTLE_MS) {
                phaseMs = 0
                if (!board.fallStep()) resolve()
            }
            Phase.WAITING -> if (phaseMs >= SPAWN_DELAY_MS) spawn()
            Phase.LOST, Phase.WON -> {}
        }
    }

    private fun fall(dt: Long) {
        val direction = when {
            Button.LEFT in held -> -1
            Button.RIGHT in held -> 1
            else -> 0
        }
        if (direction != 0) {
            repeatMs += dt
            while (repeatMs >= DAS_DELAY + DAS_REPEAT) {
                repeatMs -= DAS_REPEAT
                shift(direction)
            }
        }
        val softDrop = softDropArmed && Button.DOWN in held
        if (!canFall()) {
            lockMs += dt
            if (lockMs >= if (softDrop) LOCK_DELAY_MS else maxOf(LOCK_DELAY_MS, gravityMs())) lock()
            return
        }
        lockMs = 0
        dropMs += dt
        if (dropMs < if (softDrop) SOFT_DROP_MS else gravityMs()) return
        dropMs = 0
        tryMove(0, 1)
        if (direction != 0 && repeatMs >= DAS_DELAY) shift(direction)
    }

    private fun canFall() = capsule?.let { fits(it.parts(it.x, it.y + 1)) } ?: false

    private fun gravityMs() = maxOf(100L, speed.dropMs - placedCount / 10 * 20L)

    private fun fits(parts: List<Placed>) = parts.all { board.isFree(it.x, it.y) }

    private fun tryMove(dx: Int, dy: Int): Boolean {
        val c = capsule ?: return false
        if (!fits(c.parts(c.x + dx, c.y + dy))) return false
        c.x += dx
        c.y += dy
        return true
    }

    private fun shift(dx: Int) {
        if (tryMove(dx, 0)) sound(Sound.MOVE)
    }

    private fun rotate(clockwise: Boolean) {
        val c = capsule ?: return
        val toHorizontal = !c.horizontal
        val kicks = if (toHorizontal) listOf(0, -1) else listOf(0)
        val dx = kicks.firstOrNull { fits(c.parts(c.x + it, c.y, toHorizontal)) } ?: return
        if (clockwise == c.horizontal) c.first = c.second.also { c.second = c.first }
        c.x += dx
        c.horizontal = toHorizontal
        sound(Sound.ROTATE)
    }

    private fun lock() {
        val parts = capsule?.parts() ?: return
        val visible = parts.filter { it.y >= 0 }
        val cut = visible.size < parts.size
        visible.forEach { board[it.x, it.y] = if (cut) it.cell.copy(kind = Kind.SINGLE) else it.cell }
        capsule = null
        placedCount++
        sound(Sound.LAND)
        resolve()
    }

    private fun resolve() {
        garbageFalling = false
        val hits = board.findMatches()
        if (hits.isNotEmpty()) {
            clearing = hits
            chainGroups += maxOf(1, hits.size / 4)
            sound(Sound.CLEAR)
            enter(Phase.CLEARING)
            return
        }
        if (chainGroups >= 2) {
            outgoing += minOf(chainGroups, 4)
            sound(Sound.ATTACK)
        }
        chainGroups = 0
        if (incoming.isNotEmpty()) {
            board.dropGarbage(incoming.toList(), random)
            garbageFalling = true
            sound(Sound.GARBAGE)
            incoming.clear()
            enter(Phase.SETTLING)
            return
        }
        enter(Phase.WAITING)
    }

    private fun finishClear() {
        score += board.clear(clearing) * 100 * chainGroups
        clearing = emptySet()
        enter(if (board.virusCount == 0) Phase.WON else Phase.SETTLING)
    }

    private fun spawn() {
        val c = Capsule(3, 0, true, next.first, next.second)
        next = randomPair()
        if (!fits(c.parts())) {
            enter(Phase.LOST)
            return
        }
        capsule = c
        dropMs = 0
        lockMs = 0
        softDropArmed = false
        enter(Phase.FALLING)
    }

    private fun enter(next: Phase) {
        phase = next
        phaseMs = 0
    }

    private companion object {
        const val CLEAR_MS = 280L
        const val SETTLE_MS = 70L
        const val GARBAGE_FALL_MS = 150L
        const val SOFT_DROP_MS = 35L
        const val SPAWN_DELAY_MS = 250L
        const val LOCK_DELAY_MS = 300L
        const val DAS_DELAY = 170L
        const val DAS_REPEAT = 60L
    }
}
