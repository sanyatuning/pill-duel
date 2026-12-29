package io.github.sanyatuning.pillduel

import kotlin.random.Random

class Slot(val deviceId: Int, var level: Int, var speed: Speed) {
    var ready = false
}

enum class Screen { LOBBY, COUNTDOWN, PLAYING, PAUSED, RESULT }

class Game(private val random: Random = Random.Default) {
    val slots = arrayOfNulls<Slot>(2)
    var players = arrayOfNulls<Player>(2)
        private set
    var screen = Screen.LOBBY
        private set
    var winner = -1
        private set
    val wins = IntArray(2)
    val levels = intArrayOf(5, 5)
    val speeds = arrayOf(Speed.MED, Speed.MED)
    var onSettingsChanged: () -> Unit = {}
    var onSound: (Sound) -> Unit = {}
    var preferredSlot: (deviceId: Int) -> Int = { -1 }

    var resultMs = 0L
        private set

    var countdownMs = 0L
        private set

    val countdownNumber get() = (COUNTDOWN_MS - countdownMs + 999) / 1000

    val isDuel get() = players.all { it != null }

    val canContinue get() = resultMs >= RESULT_LOCK_MS

    fun input(deviceId: Int, button: Button, pressed: Boolean): Boolean {
        val index = slots.indexOfFirst { it?.deviceId == deviceId }
        if (!pressed) {
            if (index >= 0) players[index]?.release(button)
            return true
        }
        when (screen) {
            Screen.LOBBY -> return lobby(index, deviceId, button)
            Screen.PLAYING -> when (button) {
                Button.START, Button.BACK -> screen = Screen.PAUSED
                else -> if (index >= 0) players[index]?.press(button)
            }
            Screen.PAUSED -> when (button) {
                Button.START, Button.A -> screen = Screen.PLAYING
                Button.B, Button.BACK -> toLobby()
                else -> {}
            }
            Screen.COUNTDOWN -> {}
            Screen.RESULT -> if (canContinue && button in setOf(Button.A, Button.START, Button.BACK)) toLobby()
        }
        return true
    }

    private fun lobby(index: Int, deviceId: Int, button: Button): Boolean {
        if (index < 0) {
            if (button == Button.BACK) return false
            val preferred = preferredSlot(deviceId)
            val free = if (preferred in slots.indices && slots[preferred] == null) preferred else slots.indexOfFirst { it == null }
            if (free >= 0 && (button == Button.A || button == Button.START)) slots[free] = Slot(deviceId, levels[free], speeds[free])
            return true
        }
        val slot = slots[index]!!
        if (slot.ready && button != Button.B && button != Button.BACK && button != Button.START) return true
        when (button) {
            Button.UP -> slot.level = minOf(20, slot.level + 1)
            Button.DOWN -> slot.level = maxOf(0, slot.level - 1)
            Button.LEFT -> slot.speed = Speed.entries[maxOf(0, slot.speed.ordinal - 1)]
            Button.RIGHT -> slot.speed = Speed.entries[minOf(Speed.entries.size - 1, slot.speed.ordinal + 1)]
            Button.A -> slot.ready = true
            Button.START -> {
                slot.ready = true
                if (slots.all { it == null || it.ready }) start()
            }
            Button.B, Button.BACK -> if (slot.ready) slot.ready = false else slots[index] = null
        }
        if (slots.all { it?.ready == true }) start()
        return true
    }

    fun deviceRemoved(deviceId: Int) {
        val index = slots.indexOfFirst { it?.deviceId == deviceId }
        if (index < 0) return
        slots[index] = null
        if (screen == Screen.PLAYING) screen = Screen.PAUSED
    }

    private fun start() {
        slots.forEachIndexed { i, slot ->
            if (slot == null) return@forEachIndexed
            levels[i] = slot.level
            speeds[i] = slot.speed
        }
        onSettingsChanged()
        val seed = random.nextLong()
        players = Array(2) { i -> slots[i]?.let { Player(it.level, it.speed, seed, random) { sound -> onSound(sound) } } }
        winner = -1
        countdownMs = 0
        screen = Screen.COUNTDOWN
        onSound(Sound.COUNT)
    }

    private fun toLobby() {
        slots.forEach { it?.ready = false }
        screen = Screen.LOBBY
    }

    fun update(dt: Long) {
        if (screen == Screen.RESULT) resultMs += dt
        if (screen == Screen.COUNTDOWN) countDown(dt)
        if (screen != Screen.PLAYING) return
        players.forEach { it?.update(dt) }
        players.forEachIndexed { i, player ->
            if (player == null || player.outgoing == 0) return@forEachIndexed
            players[1 - i]?.incoming?.addAll(List(player.outgoing) { random.nextInt(COLORS) })
            player.outgoing = 0
        }
        val won = players.indexOfFirst { it?.phase == Phase.WON }
        val lost = players.indexOfFirst { it?.phase == Phase.LOST }
        when {
            won >= 0 -> finish(won)
            lost >= 0 -> finish(if (isDuel) 1 - lost else -1)
        }
    }

    private fun countDown(dt: Long) {
        val before = countdownNumber
        countdownMs += dt
        if (countdownMs >= COUNTDOWN_MS) {
            screen = Screen.PLAYING
            onSound(Sound.GO)
        } else if (countdownNumber != before) {
            onSound(Sound.COUNT)
        }
    }

    private fun finish(winnerIndex: Int) {
        winner = winnerIndex
        if (isDuel) wins[winnerIndex]++
        screen = Screen.RESULT
        resultMs = 0
        onSound(if (winnerIndex >= 0) Sound.WIN else Sound.LOSE)
    }

    private companion object {
        const val RESULT_LOCK_MS = 2000L
        const val COUNTDOWN_MS = 3000L
    }
}
