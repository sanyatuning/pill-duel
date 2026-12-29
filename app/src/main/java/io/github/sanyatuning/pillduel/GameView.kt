package io.github.sanyatuning.pillduel

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Choreographer
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class GameView(context: Context, private val game: Game) : View(context), Choreographer.FrameCallback {
    private var lastFrameNanos = 0L
    private var clockMs = 0L
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = OUTLINE
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        val dt = if (lastFrameNanos == 0L) 0L else ((frameTimeNanos - lastFrameNanos) / 1_000_000).coerceAtMost(50)
        lastFrameNanos = frameTimeNanos
        clockMs += dt
        game.update(dt)
        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(BACKGROUND)
        val scale = min(width / WIDTH, height / HEIGHT)
        canvas.save()
        canvas.translate((width - WIDTH * scale) / 2, (height - HEIGHT * scale) / 2)
        canvas.scale(scale, scale)
        if (game.screen == Screen.LOBBY) drawLobby(canvas) else drawMatch(canvas)
        canvas.restore()
    }

    private fun drawLobby(canvas: Canvas) {
        label(canvas, str(R.string.app_name).uppercase(), WIDTH / 2, 190f, 130f)
        label(canvas, str(R.string.tagline), WIDTH / 2, 270f, 34f, DIM)
        for (i in 0..1) {
            val cx = 480f + i * 960f
            fill.color = Color.argb(60, 255, 255, 255)
            rect.set(cx - 340, 340f, cx + 340, 820f)
            canvas.drawRoundRect(rect, 40f, 40f, fill)
            val slot = game.slots[i]
            label(canvas, str(R.string.player_n, i + 1), cx, 420f, 54f, PALETTE[i * 2])
            if (slot == null) {
                label(canvas, str(R.string.press_a), cx, 590f, 44f, DIM)
                label(canvas, str(R.string.to_join), cx, 645f, 44f, DIM)
                continue
            }
            label(canvas, str(R.string.level_choice, slot.level), cx, 540f, 48f)
            label(canvas, str(R.string.speed_choice, speedName(slot.speed)), cx, 620f, 48f)
            if (slot.ready) label(canvas, str(R.string.ready), cx, 750f, 60f, READY)
            else label(canvas, str(R.string.press_ready), cx, 750f, 48f, DIM)
            if (game.isDuel || game.wins.any { it > 0 }) label(canvas, str(R.string.wins, game.wins[i]), cx, 800f, 30f, DIM)
        }
        label(canvas, str(R.string.lobby_hint), WIDTH / 2, 950f, 36f, DIM)
    }

    private fun drawMatch(canvas: Canvas) {
        val duel = game.isDuel
        game.players.forEachIndexed { i, player ->
            if (player != null) drawPlayer(canvas, player, i, if (duel) 480f + i * 960f else WIDTH / 2, duel)
        }
        if (duel) label(canvas, "${game.wins[0]} : ${game.wins[1]}", WIDTH / 2, 130f, 80f)
        when (game.screen) {
            Screen.PAUSED -> overlay(canvas, str(R.string.paused), str(R.string.paused_hint))
            Screen.COUNTDOWN -> drawCountdown(canvas)
            Screen.RESULT -> if (duel) {
                if (game.canContinue) label(canvas, str(R.string.continue_hint), WIDTH / 2, HEIGHT - 40, 44f, DIM)
            } else {
                overlay(canvas, resultTitle(), if (game.canContinue) str(R.string.continue_hint) else "")
            }
            else -> {}
        }
    }

    private fun resultTitle() = when {
        game.winner >= 0 -> str(R.string.all_cleared)
        else -> str(R.string.game_over)
    }

    private fun drawPlayer(canvas: Canvas, player: Player, index: Int, cx: Float, duel: Boolean) {
        val board = player.board
        val left = cx - board.width * CELL / 2
        val top = 200f
        val right = left + board.width * CELL
        val bottom = top + board.height * CELL

        fill.color = Color.argb(70, 120, 140, 255)
        rect.set(left - 12, top - 12, right + 12, bottom + 12)
        canvas.drawRoundRect(rect, 28f, 28f, fill)
        canvas.drawRoundRect(rect, 28f, 28f, outline)
        rect.set(left + 3 * CELL - 12, top - 70, left + 5 * CELL + 12, top - 12)
        canvas.drawRect(rect, outline)

        val flashOn = (player.phaseMs / 70) % 2 == 0L
        for (y in 0 until board.height) for (x in 0 until board.width) {
            val cell = board[x, y] ?: continue
            val clearing = y * board.width + x in player.clearing
            drawCell(canvas, left + x * CELL, top + y * CELL, cell, if (clearing && flashOn) 90 else 255)
        }
        player.capsule?.parts()?.forEach { drawCell(canvas, left + it.x * CELL, top + it.y * CELL, it.cell) }

        val (first, second) = player.next
        drawCell(canvas, left + 3 * CELL, top - 70 - CELL, Cell(first, Kind.LEFT))
        drawCell(canvas, left + 4 * CELL, top - 70 - CELL, Cell(second, Kind.RIGHT))

        val infoX = if (index == 0 || !duel) left - 40 else right + 40
        text.textAlign = if (index == 0 || !duel) Paint.Align.RIGHT else Paint.Align.LEFT
        text.textSize = 56f
        text.color = PALETTE[index * 2]
        canvas.drawText("${index + 1}P", infoX, top + 60, text)
        text.color = Color.WHITE
        text.textSize = 40f
        canvas.drawText(str(R.string.viruses, board.virusCount), infoX, top + 160, text)
        canvas.drawText(str(R.string.level, player.level), infoX, top + 230, text)
        canvas.drawText(speedName(player.speed), infoX, top + 300, text)
        canvas.drawText(str(R.string.score, player.score), infoX, top + 400, text)
        if (player.incoming.isNotEmpty()) {
            text.color = PALETTE[0]
            canvas.drawText(str(R.string.incoming, player.incoming.size), infoX, top + 500, text)
        }
        if (duel && game.screen == Screen.RESULT) {
            rect.set(left - 12, top - 12, right + 12, bottom + 12)
            drawResult(canvas, game.winner == index)
        }
    }

    private fun drawResult(canvas: Canvas, won: Boolean) {
        val pulse = (sin(clockMs / 150f) + 1) / 2
        if (won) {
            fill.color = Color.argb((60 + 60 * pulse).toInt(), 255, 210, 63)
            canvas.drawRoundRect(rect, 28f, 28f, fill)
            val glowWidth = outline.strokeWidth
            outline.strokeWidth = 14f + 8f * pulse
            outline.color = WINNER
            canvas.drawRoundRect(rect, 28f, 28f, outline)
            outline.strokeWidth = glowWidth
            outline.color = OUTLINE
            label(canvas, str(R.string.winner), rect.centerX(), rect.centerY(), 120f + 12f * pulse, WINNER)
        } else {
            fill.color = Color.argb(170, 0, 0, 0)
            canvas.drawRoundRect(rect, 28f, 28f, fill)
            label(canvas, str(R.string.loser), rect.centerX(), rect.centerY(), 80f, DIM)
        }
    }

    private fun drawCell(canvas: Canvas, x: Float, y: Float, cell: Cell, alpha: Int = 255) {
        val inset = 3f
        rect.set(x + inset, y + inset, x + CELL - inset, y + CELL - inset)
        paint(PALETTE[cell.color], alpha)
        if (cell.kind == Kind.VIRUS) {
            drawVirus(canvas, x + CELL / 2, y + CELL / 2, alpha)
            return
        }
        canvas.drawRoundRect(rect, CELL * 0.42f, CELL * 0.42f, fill)
        when (cell.kind) {
            Kind.LEFT -> canvas.drawRect(rect.centerX(), rect.top, rect.right + inset, rect.bottom, fill)
            Kind.RIGHT -> canvas.drawRect(rect.left - inset, rect.top, rect.centerX(), rect.bottom, fill)
            Kind.TOP -> canvas.drawRect(rect.left, rect.centerY(), rect.right, rect.bottom + inset, fill)
            Kind.BOTTOM -> canvas.drawRect(rect.left, rect.top - inset, rect.right, rect.centerY(), fill)
            else -> {}
        }
        paint(Color.WHITE, alpha * 100 / 255)
        canvas.drawCircle(rect.left + CELL * 0.28f, rect.top + CELL * 0.26f, CELL * 0.09f, fill)
    }

    private fun drawVirus(canvas: Canvas, cx: Float, cy: Float, alpha: Int) {
        val phase = clockMs / 180f + cx * 0.07f + cy * 0.05f
        val radius = CELL * 0.3f * (1 + 0.07f * sin(phase))
        for (spike in 0 until 8) {
            val angle = spike * Math.PI / 4 + phase * 0.2
            canvas.drawCircle(cx + cos(angle).toFloat() * radius, cy + sin(angle).toFloat() * radius, CELL * 0.09f, fill)
        }
        canvas.drawCircle(cx, cy, radius, fill)
        val look = sin(phase * 0.5f) * radius * 0.08f
        for (side in listOf(-1, 1)) {
            paint(Color.WHITE, alpha)
            canvas.drawCircle(cx + side * radius * 0.38f, cy - radius * 0.12f, radius * 0.3f, fill)
            paint(Color.BLACK, alpha)
            canvas.drawCircle(cx + side * radius * 0.38f + look, cy - radius * 0.08f, radius * 0.14f, fill)
        }
    }

    private fun drawCountdown(canvas: Canvas) {
        fill.color = Color.argb(120, 0, 0, 0)
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, fill)
        val withinSecond = (game.countdownMs % 1000) / 1000f
        label(canvas, game.countdownNumber.toString(), WIDTH / 2, HEIGHT / 2 + 100, 320f * (1.3f - 0.3f * withinSecond), WINNER)
    }

    private fun overlay(canvas: Canvas, title: String, hint: String) {
        fill.color = Color.argb(170, 0, 0, 0)
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, fill)
        label(canvas, title, WIDTH / 2, HEIGHT / 2, 110f)
        label(canvas, hint, WIDTH / 2, HEIGHT / 2 + 100, 44f, DIM)
    }

    private fun str(id: Int, vararg args: Any) = context.getString(id, *args)

    private fun speedName(speed: Speed) = str(
        when (speed) {
            Speed.LOW -> R.string.speed_low
            Speed.MED -> R.string.speed_med
            Speed.HIGH -> R.string.speed_high
        },
    )

    private fun paint(color: Int, alpha: Int) {
        fill.color = color
        fill.alpha = alpha
    }

    private fun label(canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int = Color.WHITE) {
        text.textAlign = Paint.Align.CENTER
        text.textSize = size
        text.color = color
        canvas.drawText(value, x, y, text)
    }

    private companion object {
        const val WIDTH = 1920f
        const val HEIGHT = 1080f
        const val CELL = 54f
        val BACKGROUND = Color.rgb(27, 22, 64)
        val DIM = Color.rgb(170, 175, 210)
        val READY = Color.rgb(120, 230, 140)
        val WINNER = Color.rgb(255, 210, 63)
        val OUTLINE = Color.argb(200, 200, 210, 255)
        val PALETTE = intArrayOf(Color.rgb(255, 90, 122), Color.rgb(255, 210, 63), Color.rgb(62, 193, 243))
    }
}
