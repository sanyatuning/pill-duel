package io.github.sanyatuning.pillduel

import android.app.Activity
import android.hardware.input.InputManager
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import kotlin.math.abs

class MainActivity : Activity(), InputManager.InputDeviceListener {
    private val game = Game()
    private val sticks = HashMap<Int, IntArray>()
    private lateinit var sounds: Sounds

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        loadSettings()
        game.onSettingsChanged = ::saveSettings
        game.preferredSlot = ::rememberedSlot
        sounds = Sounds(this)
        game.onSound = sounds::play
        setContentView(GameView(this, game))
        (getSystemService(INPUT_SERVICE) as InputManager).registerInputDeviceListener(this, null)
    }

    private fun loadSettings() {
        val prefs = getPreferences(MODE_PRIVATE)
        for (i in 0..1) {
            game.levels[i] = prefs.getInt("level$i", game.levels[i])
            game.speeds[i] = Speed.entries.getOrNull(prefs.getInt("speed$i", -1)) ?: game.speeds[i]
        }
    }

    private fun saveSettings() {
        val editor = getPreferences(MODE_PRIVATE).edit()
        for (i in 0..1) editor.putInt("level$i", game.levels[i]).putInt("speed$i", game.speeds[i].ordinal)
        game.slots.forEachIndexed { i, slot ->
            slot?.let { descriptor(it.deviceId) }?.let { editor.putString("device$i", it) }
        }
        editor.apply()
    }

    private fun rememberedSlot(deviceId: Int): Int {
        val descriptor = descriptor(deviceId) ?: return -1
        val prefs = getPreferences(MODE_PRIVATE)
        return (0..1).firstOrNull { prefs.getString("device$it", null) == descriptor } ?: -1
    }

    private fun descriptor(deviceId: Int) = InputDevice.getDevice(deviceId)?.descriptor

    override fun onDestroy() {
        (getSystemService(INPUT_SERVICE) as InputManager).unregisterInputDeviceListener(this)
        sounds.release()
        super.onDestroy()
    }

    override fun onInputDeviceRemoved(deviceId: Int) = game.deviceRemoved(deviceId)

    override fun onInputDeviceAdded(deviceId: Int) = Unit

    override fun onInputDeviceChanged(deviceId: Int) = Unit

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val button = buttonFor(event.keyCode) ?: return super.dispatchKeyEvent(event)
        if (event.repeatCount > 0) return true
        if (!game.input(event.deviceId, button, event.action == KeyEvent.ACTION_DOWN)) finish()
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val joystick = event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (!joystick || event.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(event)
        val last = sticks.getOrPut(event.deviceId) { IntArray(2) }
        val x = direction(event, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_X)
        val y = direction(event, MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_Y)
        emit(event.deviceId, last[0], x, Button.LEFT, Button.RIGHT)
        emit(event.deviceId, last[1], y, Button.UP, Button.DOWN)
        last[0] = x
        last[1] = y
        return true
    }

    private fun direction(event: MotionEvent, hatAxis: Int, stickAxis: Int): Int {
        val hat = event.getAxisValue(hatAxis)
        val value = if (abs(hat) > 0.5f) hat else event.getAxisValue(stickAxis)
        return when {
            value < -0.5f -> -1
            value > 0.5f -> 1
            else -> 0
        }
    }

    private fun emit(deviceId: Int, old: Int, new: Int, negative: Button, positive: Button) {
        if (old == new) return
        if (old != 0) game.input(deviceId, if (old < 0) negative else positive, false)
        if (new != 0) game.input(deviceId, if (new < 0) negative else positive, true)
    }

    private fun buttonFor(keyCode: Int) = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT -> Button.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> Button.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> Button.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> Button.DOWN
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1,
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> Button.A
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1 -> Button.B
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> Button.START
        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_SELECT -> Button.BACK
        else -> null
    }
}
