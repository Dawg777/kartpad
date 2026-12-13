package dev.kartpad.android.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import dev.kartpad.android.data.GameProfile
import dev.kartpad.android.data.KartPadConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class RaceControlState(
    val steer: Float = 0f,
    val throttle: Boolean = false,
    val brake: Boolean = false,
    val drift: Boolean = false,
    val itemTrigger: Boolean = false,
    val wheelieOrTrick: Boolean = false,
    val lookBack: Boolean = false,
)

/**
 * Hardware-accelerated OpenGL ES circuit viewport renderer.
 * Runs at the decoupled internal framebuffer resolution configured via SurfaceHolder.setFixedSize
 * and paces every frame accurately against targetFps (30 / 60 / 120 FPS) while reporting true
 * per-frame render work durations to Android ADPF PerformanceHintManager.
 */
class RaceViewportRenderer(
    private val framePacingEngine: FramePacingEngine,
    private val configRef: AtomicReference<KartPadConfig>,
    private val profileRef: AtomicReference<GameProfile>,
    private val controlsRef: AtomicReference<RaceControlState>,
) : GLSurfaceView.Renderer {

    private var programId = 0
    private var uMvpLocation = -1
    private var uColorLocation = -1
    private var aPositionLocation = -1

    private lateinit var quadBuffer: FloatBuffer
    private lateinit var kartBuffer: FloatBuffer

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Simulation physics state (updated deterministically using frame dt)
    private var speedKmh = 42f
    private var trackDistance = 0f
    private var lateralOffset = 0f
    private var headingAngle = 0f
    private var driftCharge = 0f
    private var boostFrames = 0
    private var lastStepNs = System.nanoTime()
    private var nextPacingDeadlineNs = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val cfg = configRef.get()
        framePacingEngine.ensureAdpfSessionOnRenderThread(cfg)

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_DITHER)

        programId = linkShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        uMvpLocation = GLES20.glGetUniformLocation(programId, "uMvp")
        uColorLocation = GLES20.glGetUniformLocation(programId, "uColor")
        aPositionLocation = GLES20.glGetAttribLocation(programId, "aPosition")

        // Unit ground quad in XZ plane
        quadBuffer = createFloatBuffer(
            floatArrayOf(
                -0.5f, 0f, -0.5f,
                0.5f, 0f, -0.5f,
                -0.5f, 0f, 0.5f,
                0.5f, 0f, 0.5f,
            ),
        )

        // Low-poly Kart wedge chassis
        kartBuffer = createFloatBuffer(
            floatArrayOf(
                // Top wedge
                -0.45f, 0.25f, 0.65f,
                0.45f, 0.25f, 0.65f,
                -0.25f, 0.35f, -0.75f,
                0.25f, 0.35f, -0.75f,
            ),
        )
        lastStepNs = System.nanoTime()
        nextPacingDeadlineNs = lastStepNs
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        val ratio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 58f, ratio, 0.2f, 220f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val cfg = configRef.get()
        framePacingEngine.ensureAdpfSessionOnRenderThread(cfg)

        // Deterministic pacing sleep so 30 / 60 / 120 FPS locks cleanly without busy-spin heat
        val targetFrameNs = 1_000_000_000L / cfg.targetFps.coerceIn(30, 120)
        paceToTargetDeadline(targetFrameNs)

        val frameStartNs = framePacingEngine.onRenderFrameBegin()

        val nowNs = System.nanoTime()
        val dtSec = ((nowNs - lastStepNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastStepNs = nowNs

        stepKartPhysics(dtSec, controlsRef.get())

        val isRetro = profileRef.get() == GameProfile.RETRO_REWIND
        if (isRetro) {
            GLES20.glClearColor(0.055f, 0.045f, 0.115f, 1.0f)
        } else {
            GLES20.glClearColor(0.05f, 0.08f, 0.14f, 1.0f)
        }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(programId)

        val camYaw = headingAngle + if (controlsRef.get().lookBack) PI.toFloat() else 0f
        val camDist = if (cfg.targetFps >= 120) 4.4f else 4.8f
        val camX = lateralOffset - sin(camYaw) * camDist
        val camZ = -cos(camYaw) * camDist
        val targetX = lateralOffset + sin(camYaw) * 6f
        val targetZ = cos(camYaw) * 6f

        Matrix.setLookAtM(
            viewMatrix,
            0,
            camX,
            2.15f,
            camZ,
            targetX,
            0.65f,
            targetZ,
            0f,
            1f,
            0f,
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Draw circuit segments forward & lateral horizon glow
        drawCircuitTrack(isRetro, cfg)

        // Draw rival karts (simplified geometry count when simplerComputerKarts enabled)
        drawRivalKarts(cfg)

        // Draw player kart
        drawKartEntity(
            x = lateralOffset,
            y = 0.05f,
            z = 0.6f,
            yawDeg = Math.toDegrees(headingAngle.toDouble()).toFloat() * 0.7f,
            r = if (isRetro) 0.13f else 0.98f,
            g = if (isRetro) 0.84f else 0.22f,
            b = if (isRetro) 0.91f else 0.28f,
            scale = 1.0f,
        )

        // Draw mini-turbo boost flame / bloom highlight unless disabled
        if (!cfg.disableBloom && (boostFrames > 0 || driftCharge > 0.35f)) {
            val turboR = if (boostFrames > 0) 0.20f else 1.0f
            val turboG = if (boostFrames > 0) 0.88f else 0.68f
            val turboB = if (boostFrames > 0) 0.96f else 0.15f
            drawQuad(
                x = lateralOffset,
                y = 0.22f,
                z = 0.05f,
                w = 0.75f,
                l = 0.75f,
                r = turboR,
                g = turboG,
                b = turboB,
            )
        }

        framePacingEngine.onRenderFrameEnd(frameStartNs, cfg)
    }

    private fun paceToTargetDeadline(targetFrameNs: Long) {
        val now = System.nanoTime()
        if (nextPacingDeadlineNs == 0L || now - nextPacingDeadlineNs > targetFrameNs * 3L) {
            nextPacingDeadlineNs = now + targetFrameNs
            return
        }
        val remainingNs = nextPacingDeadlineNs - now
        if (remainingNs > 1_600_000L) {
            val sleepMs = (remainingNs - 1_200_000L) / 1_000_000L
            if (sleepMs > 0L) {
                runCatching { Thread.sleep(sleepMs) }
            }
        }
        while (System.nanoTime() < nextPacingDeadlineNs) {
            Thread.onSpinWait()
        }
        nextPacingDeadlineNs += targetFrameNs
    }

    private fun stepKartPhysics(dt: Float, input: RaceControlState) {
        val maxSpeed = if (boostFrames > 0) 118f else 88f
        if (boostFrames > 0) boostFrames--

        speedKmh = when {
            input.brake -> (speedKmh - 95f * dt).coerceAtLeast(-15f)
            input.throttle -> (speedKmh + 58f * dt).coerceAtMost(maxSpeed)
            else -> (speedKmh - 24f * dt).coerceAtLeast(18f)
        }

        val speedWorld = speedKmh * 0.42f
        trackDistance += speedWorld * dt

        val steerResponse = if (input.drift) 1.55f else 1.1f
        val targetYaw = -input.steer * 0.45f * steerResponse
        headingAngle += (targetYaw - headingAngle) * (8f * dt).coerceAtMost(1f)
        lateralOffset = (lateralOffset - input.steer * speedWorld * dt * 0.42f).coerceIn(-6.2f, 6.2f)

        if (input.drift && kotlin.math.abs(input.steer) > 0.25f) {
            driftCharge = (driftCharge + dt * 0.9f).coerceAtMost(1.2f)
        } else {
            if (driftCharge > 0.5f) {
                boostFrames = 45
            }
            driftCharge = 0f
        }

        if (input.wheelieOrTrick && boostFrames == 0) {
            boostFrames = 24
        }
    }

    private fun drawCircuitTrack(isRetro: Boolean, cfg: KartPadConfig) {
        val segmentLength = 6.0f
        val segmentCount = if (cfg.simplerComputerKarts) 22 else 30
        val scrollOffset = trackDistance % (segmentLength * 2f)

        for (i in -2 until segmentCount) {
            val zPos = i * segmentLength - scrollOffset
            val curveShift = sin((trackDistance + zPos) * 0.032f) * 3.2f
            val stripeEven = ((i + 100) % 2 == 0)

            // Asphalt road tile
            val asphalt = if (stripeEven) 0.16f else 0.19f
            drawQuad(
                x = curveShift,
                y = 0f,
                z = zPos,
                w = 13.5f,
                l = segmentLength + 0.08f,
                r = asphalt,
                g = asphalt + 0.01f,
                b = asphalt + 0.04f,
            )

            // Alternating racing kerbs (Crimson / White or Cyan / Magenta in Retro Rewind)
            val kerbR = if (stripeEven) (if (isRetro) 0.12f else 0.95f) else 0.92f
            val kerbG = if (stripeEven) (if (isRetro) 0.82f else 0.18f) else 0.94f
            val kerbB = if (stripeEven) (if (isRetro) 0.90f else 0.24f) else 0.97f

            drawQuad(curveShift - 7.1f, 0.02f, zPos, 0.85f, segmentLength + 0.05f, kerbR, kerbG, kerbB)
            drawQuad(curveShift + 7.1f, 0.02f, zPos, 0.85f, segmentLength + 0.05f, kerbR, kerbG, kerbB)

            // Center dashed racing line
            if (stripeEven) {
                drawQuad(curveShift, 0.02f, zPos, 0.24f, segmentLength * 0.55f, 0.88f, 0.90f, 0.94f)
            }
        }
    }

    private fun drawRivalKarts(cfg: KartPadConfig) {
        val rivalCount = if (cfg.simplerComputerKarts) 3 else 7
        for (i in 0 until rivalCount) {
            val phase = trackDistance * 0.05f + i * 1.45f
            val zPos = 8f + ((i * 15f - (trackDistance * 0.35f % 90f) + 90f) % 90f)
            val curveShift = sin((trackDistance + zPos) * 0.032f) * 3.2f
            val xPos = curveShift + sin(phase) * 3.6f
            drawKartEntity(
                x = xPos,
                y = 0.05f,
                z = zPos,
                yawDeg = cos(phase) * 10f,
                r = 0.25f + (i % 3) * 0.25f,
                g = 0.55f + ((i + 1) % 2) * 0.3f,
                b = 0.92f - (i % 3) * 0.2f,
                scale = if (cfg.simplerComputerKarts) 0.85f else 0.95f,
            )
        }
    }

    private fun drawQuad(
        x: Float,
        y: Float,
        z: Float,
        w: Float,
        l: Float,
        r: Float,
        g: Float,
        b: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, w, 1f, l)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpLocation, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(uColorLocation, r, g, b, 1f)

        quadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPositionLocation)
        GLES20.glVertexAttribPointer(aPositionLocation, 3, GLES20.GL_FLOAT, false, 0, quadBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun drawKartEntity(
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float,
        r: Float,
        g: Float,
        b: Float,
        scale: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpLocation, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(uColorLocation, r, g, b, 1f)

        kartBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPositionLocation)
        GLES20.glVertexAttribPointer(aPositionLocation, 3, GLES20.GL_FLOAT, false, 0, kartBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun createFloatBuffer(values: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(values.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(values)
                position(0)
            }

    private fun linkShaderProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
        return GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            attribute vec3 aPosition;
            void main() {
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            void main() {
                gl_FragColor = uColor;
            }
        """
    }
}
