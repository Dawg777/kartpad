package dev.kartpad.android.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.input.InputManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

data class ConnectedControllerInfo(
    val id: Int,
    val name: String,
    val descriptor: String,
)

class MotionAndControllerManager(context: Context) {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val inputManager = appContext.getSystemService(Context.INPUT_SERVICE) as? InputManager

    private val _motionSteer = MutableStateFlow(0f)
    val motionSteer: StateFlow<Float> = _motionSteer.asStateFlow()

    private val _shakeTrickPulseMs = MutableStateFlow(0L)
    val shakeTrickPulseMs: StateFlow<Long> = _shakeTrickPulseMs.asStateFlow()

    private val _controllers = MutableStateFlow<List<ConnectedControllerInfo>>(emptyList())
    val controllers: StateFlow<List<ConnectedControllerInfo>> = _controllers.asStateFlow()

    private var motionEnabled = false
    private var motionInverted = false
    private var motionSensitivity = 1.0f
    private var shakeEnabled = false
    private var shakeSensitivityLevel = 1
    private var lastShakeAtMs = 0L

    private var listenerRegistered = false

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]

                if (motionEnabled) {
                    // Tilt steering from tablet/phone landscape gravity vector
                    val rawTilt = (-ay / 6.5f) * motionSensitivity
                    val signed = if (motionInverted) -rawTilt else rawTilt
                    _motionSteer.value = signed.coerceIn(-1f, 1f)
                }

                if (shakeEnabled) {
                    val gForce = sqrt(ax * ax + ay * ay + az * az) / SensorManager.GRAVITY_EARTH
                    val threshold = when (shakeSensitivityLevel) {
                        0 -> 2.15f
                        2 -> 1.45f
                        else -> 1.75f
                    }
                    val now = System.currentTimeMillis()
                    if (gForce >= threshold && now - lastShakeAtMs > 320L) {
                        lastShakeAtMs = now
                        _shakeTrickPulseMs.value = now
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshControllers()
        override fun onInputDeviceRemoved(deviceId: Int) = refreshControllers()
        override fun onInputDeviceChanged(deviceId: Int) = refreshControllers()
    }

    fun startInputMonitoring() {
        refreshControllers()
        inputManager?.registerInputDeviceListener(inputDeviceListener, null)
    }

    fun stopInputMonitoring() {
        runCatching { inputManager?.unregisterInputDeviceListener(inputDeviceListener) }
        stopSensors()
    }

    fun updateSensorSettings(
        motionSteerEnabled: Boolean,
        inverted: Boolean,
        sensitivity: Float,
        shakeToTrick: Boolean,
        shakeSensitivity: Int,
    ) {
        this.motionEnabled = motionSteerEnabled
        this.motionInverted = inverted
        this.motionSensitivity = sensitivity
        this.shakeEnabled = shakeToTrick
        this.shakeSensitivityLevel = shakeSensitivity

        if (!motionSteerEnabled) {
            _motionSteer.value = 0f
        }
        val needSensors = motionSteerEnabled || shakeToTrick
        if (needSensors && !listenerRegistered) {
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (accel != null) {
                sensorManager?.registerListener(
                    sensorListener,
                    accel,
                    SensorManager.SENSOR_DELAY_GAME,
                )
                listenerRegistered = true
            }
        } else if (!needSensors && listenerRegistered) {
            stopSensors()
        }
    }

    private fun stopSensors() {
        if (listenerRegistered) {
            sensorManager?.unregisterListener(sensorListener)
            listenerRegistered = false
        }
    }

    fun refreshControllers() {
        val ids = InputDevice.getDeviceIds().toList()
        val found = ids.mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            val sources = dev.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (isGamepad && !dev.isVirtual) {
                ConnectedControllerInfo(
                    id = dev.id,
                    name = dev.name ?: "Game Controller",
                    descriptor = dev.descriptor ?: "",
                )
            } else {
                null
            }
        }
        _controllers.value = found
    }

    fun triggerRumble(strengthPercent: Int, durationMs: Long = 35L) {
        if (strengthPercent <= 0) return
        val amplitude = ((strengthPercent.coerceIn(0, 200) / 200f) * 255f).toInt().coerceIn(1, 255)
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        }
    }

    fun mapGamepadMotion(event: MotionEvent, previous: RaceControlState): RaceControlState? {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK) return null
        val x = event.getAxisValue(MotionEvent.AXIS_X)
        val deadZone = 0.08f
        val steer = if (abs(x) < deadZone) 0f else x.coerceIn(-1f, 1f)
        val rTrigger = event.getAxisValue(MotionEvent.AXIS_RTRIGGER) > 0.35f
        val lTrigger = event.getAxisValue(MotionEvent.AXIS_LTRIGGER) > 0.35f
        return previous.copy(
            steer = steer,
            throttle = previous.throttle || rTrigger,
            drift = previous.drift || rTrigger,
            itemTrigger = previous.itemTrigger || lTrigger,
        )
    }

    fun mapGamepadKey(keyCode: Int, isDown: Boolean, previous: RaceControlState): RaceControlState? {
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> previous.copy(throttle = isDown)
            KeyEvent.KEYCODE_BUTTON_B -> previous.copy(brake = isDown)
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2 -> previous.copy(drift = isDown)
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2 -> previous.copy(itemTrigger = isDown)
            KeyEvent.KEYCODE_BUTTON_X -> previous.copy(lookBack = isDown)
            KeyEvent.KEYCODE_DPAD_UP -> previous.copy(wheelieOrTrick = isDown)
            else -> null
        }
    }
}
