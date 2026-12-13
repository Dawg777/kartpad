package dev.kartpad.android.ui.screens

import android.app.Activity
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.SurfaceHolder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.kartpad.android.data.GameProfile
import dev.kartpad.android.data.HudSize
import dev.kartpad.android.data.KartPadConfig
import dev.kartpad.android.data.RenderScaleOption
import dev.kartpad.android.data.TouchControlOffset
import dev.kartpad.android.engine.DeviceOptimizer
import dev.kartpad.android.engine.FramePacingEngine
import dev.kartpad.android.engine.RaceViewportRenderer
import dev.kartpad.android.engine.TelemetrySnapshot
import dev.kartpad.android.ui.components.PacingPill
import dev.kartpad.android.ui.components.TelemetrySparkline
import dev.kartpad.android.ui.components.ToggleRowCard
import dev.kartpad.android.ui.theme.LocalTelemetryColors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RaceScreen(
    profile: GameProfile,
    config: KartPadConfig,
    telemetry: TelemetrySnapshot,
    touchOffsets: Map<String, TouchControlOffset>,
    hasConnectedController: Boolean,
    framePacingEngine: FramePacingEngine,
    renderer: RaceViewportRenderer,
    onTouchControlsChanged: (
        steer: Float,
        throttle: Boolean,
        brake: Boolean,
        drift: Boolean,
        itemTrigger: Boolean,
        lookBack: Boolean,
        trick: Boolean,
    ) -> Unit,
    onUpdateTouchOffset: (TouchControlOffset) -> Unit,
    onResetTouchOffsets: () -> Unit,
    onUpdateConfig: ((KartPadConfig) -> KartPadConfig) -> Unit,
    onExitRace: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val telemetryColors = LocalTelemetryColors.current

    var showPitMenu by remember { mutableStateOf(false) }
    var showLayoutEditor by remember { mutableStateOf(false) }

    // Interactive touch control states
    var stickSteer by remember { mutableFloatStateOf(0f) }
    var gasPressed by remember { mutableStateOf(false) }
    var gasLatched by remember { mutableStateOf(config.touchAutoAccelerate) }
    var brakePressed by remember { mutableStateOf(false) }
    var driftPressed by remember { mutableStateOf(false) }
    var itemPressed by remember { mutableStateOf(false) }
    var itemLatched by remember { mutableStateOf(false) }
    var lookBackPressed by remember { mutableStateOf(false) }
    var trickPressed by remember { mutableStateOf(false) }

    // 1.0s press-and-hold auto-accelerate latch matching KartPadOverlayView behavior
    LaunchedEffect(gasPressed, config.touchAutoAccelerate) {
        if (gasPressed && config.touchAutoAccelerate) {
            delay(1_000L)
            if (gasPressed) {
                gasLatched = !gasLatched
            }
        }
    }

    // 0.67s press-and-hold L item trailing latch
    LaunchedEffect(itemPressed, config.touchItemHold) {
        if (itemPressed && config.touchItemHold) {
            delay(670L)
            if (itemPressed) {
                itemLatched = !itemLatched
            }
        }
    }

    // Push unified touch inputs to render thread atomically
    LaunchedEffect(
        stickSteer,
        gasPressed,
        gasLatched,
        brakePressed,
        driftPressed,
        itemPressed,
        itemLatched,
        lookBackPressed,
        trickPressed,
    ) {
        onTouchControlsChanged(
            stickSteer,
            gasPressed || gasLatched,
            brakePressed,
            driftPressed,
            itemPressed || itemLatched,
            lookBackPressed,
            trickPressed,
        )
    }

    // Apply ADPF, GameManager.MODE_GAMEPLAY_UNINTERRUPTIBLE, display refresh lock, thermal monitor
    LaunchedEffect(
        config.targetFps,
        config.renderScale,
        config.matchDisplayRefresh,
        config.sustainedPerformance,
        config.thermalAutoScale,
        config.adpfPerformanceHints,
    ) {
        activity?.let {
            framePacingEngine.applyWindowAndDisplayTuning(it, config, inGameplay = true)
        }
        framePacingEngine.startThermalMonitoring(config)
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.let {
                framePacingEngine.applyWindowAndDisplayTuning(it, config, inGameplay = false)
            }
            framePacingEngine.stopThermalMonitoring()
        }
    }

    BackHandler {
        if (showLayoutEditor) {
            showLayoutEditor = false
        } else if (showPitMenu) {
            showPitMenu = false
        } else {
            showPitMenu = true
        }
    }

    val (internalW, internalH) = DeviceOptimizer.internalFramebufferSize(config, telemetry.thermalFactor)
    val glSurfaceRef = remember { mutableStateOf<GLSurfaceView?>(null) }

    // Decouple internal GL framebuffer size dynamically whenever render scale changes
    LaunchedEffect(internalW, internalH, config.decoupleFromNativeDisplay, config.targetFps) {
        glSurfaceRef.value?.let { glv ->
            if (config.decoupleFromNativeDisplay) {
                glv.holder.setFixedSize(internalW, internalH)
            } else {
                glv.holder.setSizeFromLayout()
            }
            framePacingEngine.lockSurfaceFrameRate(glv.holder.surface, config)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Hardware-accelerated GLES Circuit Viewport with Unbuffered Input Dispatch
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                object : GLSurfaceView(ctx) {
                    override fun onTouchEvent(event: MotionEvent): Boolean {
                        if (config.unbufferedInput) {
                            requestUnbufferedDispatch(event)
                        }
                        return super.onTouchEvent(event)
                    }
                }.apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    if (config.decoupleFromNativeDisplay) {
                        holder.setFixedSize(internalW, internalH)
                    }
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            framePacingEngine.lockSurfaceFrameRate(holder.surface, config)
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int,
                        ) {
                            framePacingEngine.lockSurfaceFrameRate(holder.surface, config)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
                    })
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glSurfaceRef.value = this
                }
            },
        )

        // Top Safe-Area HUD & Pit Button
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            if (config.showFpsHud) {
                val hudPadding = when (config.hudSize) {
                    HudSize.SMALL -> 8.dp
                    HudSize.MEDIUM -> 12.dp
                    HudSize.LARGE -> 16.dp
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = Color(0xBB0B0E14),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(hudPadding),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val fpsColor = when {
                                telemetry.currentFps >= config.targetFps * 0.92f -> telemetryColors.good
                                telemetry.currentFps >= config.targetFps * 0.72f -> telemetryColors.warn
                                else -> telemetryColors.critical
                            }
                            Text(
                                text = "${telemetry.currentFps.roundToInt()} FPS",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = fpsColor,
                            )
                            Text(
                                text = "1% LOW ${telemetry.onePercentLowFps.roundToInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = telemetryColors.cyan,
                            )
                            Text(
                                text = "P95 ${"%.1f".format(telemetry.p95FrameMs)}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${internalW}×${internalH} (${config.renderScale}×)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                            Text(
                                text = if (telemetry.adpfActive) "ADPF BOOST" else "STANDARD",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (telemetry.adpfActive) telemetryColors.good else telemetryColors.warn,
                            )
                            Text(
                                text = "${telemetry.activeDisplayHz.roundToInt()}Hz",
                                style = MaterialTheme.typography.labelSmall,
                                color = telemetryColors.cyan,
                            )
                        }
                        if (config.hudSize != HudSize.SMALL && telemetry.recentFrameTimesMs.isNotEmpty()) {
                            TelemetrySparkline(
                                frameTimesMs = telemetry.recentFrameTimesMs,
                                targetFps = config.targetFps,
                                modifier = Modifier
                                    .width(190.dp)
                                    .height(22.dp),
                            )
                        }
                    }
                }
            }

            // Pit Menu & Exit pill at top-right
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showLayoutEditor) {
                    PacingPill(label = "DRAG BUTTONS TO REPOSITION", color = telemetryColors.warn)
                    Button(
                        onClick = { showLayoutEditor = false },
                        modifier = Modifier.height(48.dp).testTag("done_layout_editor_button"),
                    ) {
                        Text("Done")
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xBB0B0E14),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    IconButton(
                        onClick = { showPitMenu = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_pit_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Open In-Race Pit Menu",
                            tint = Color.White,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xBB0B0E14),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    IconButton(
                        onClick = onExitRace,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("exit_race_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Exit Race to Garage",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Multi-touch racing controls overlay (hidden automatically when physical gamepad active if configured)
            val showTouch = !(config.hideTouchOnController && hasConnectedController) || showLayoutEditor
            if (showTouch) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (showLayoutEditor) 1.0f else config.touchOpacity),
                ) {
                    val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                    val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
                    val stickOffset = touchOffsets["stick"] ?: TouchControlOffset("stick", 0.16f, 0.72f)
                    val aOffset = touchOffsets["A"] ?: TouchControlOffset("A", 0.86f, 0.70f)
                    val bOffset = touchOffsets["B"] ?: TouchControlOffset("B", 0.74f, 0.78f)
                    val rOffset = touchOffsets["R"] ?: TouchControlOffset("R", 0.88f, 0.48f)
                    val lOffset = touchOffsets["L"] ?: TouchControlOffset("L", 0.14f, 0.30f)
                    val xOffset = touchOffsets["X"] ?: TouchControlOffset("X", 0.76f, 0.56f)

                    // Steering Pad / Joystick
                    TouchPadControl(
                        offset = stickOffset,
                        containerWidthPx = widthPx,
                        containerHeightPx = heightPx,
                        baseSizeDp = 128 * config.touchScale * stickOffset.scale,
                        editMode = showLayoutEditor,
                        onMoved = { nx, ny -> onUpdateTouchOffset(stickOffset.copy(normX = nx, normY = ny)) },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(Color(0x551A2232))
                                .border(2.dp, telemetryColors.cyan.copy(alpha = 0.7f), CircleShape)
                                .pointerInput(showLayoutEditor) {
                                    if (showLayoutEditor) return@pointerInput
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val p = event.changes.firstOrNull()
                                            if (p == null || !p.pressed) {
                                                stickSteer = 0f
                                            } else {
                                                val center = size.width / 2f
                                                val dx = ((p.position.x - center) / center.coerceAtLeast(1f))
                                                stickSteer = dx.coerceIn(-1f, 1f)
                                                p.consume()
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset((stickSteer * 38f).roundToInt(), 0)
                                    }
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(telemetryColors.cyan.copy(alpha = 0.85f)),
                            )
                        }
                    }

                    // A (Gas) button
                    TouchActionButton(
                        label = if (gasLatched) "A · LOCK" else "A",
                        subLabel = "GAS",
                        accent = telemetryColors.good,
                        active = gasPressed || gasLatched,
                        offset = aOffset,
                        containerWidthPx = widthPx,
                        containerHeightPx = heightPx,
                        scale = config.touchScale * aOffset.scale,
                        editMode = showLayoutEditor,
                        onMoved = { nx, ny -> onUpdateTouchOffset(aOffset.copy(normX = nx, normY = ny)) },
                        onPressChange = { pressed ->
                            gasPressed = pressed
                            if (pressed && gasLatched) gasLatched = false
                        },
                    )

                    // B (Brake / Reverse) button
                    TouchActionButton(
                        label = "B",
                        subLabel = "BRAKE",
                        accent = telemetryColors.crimson,
                        active = brakePressed,
                        offset = bOffset,
                        containerWidthPx = widthPx,
                        containerHeightPx = heightPx,
                        scale = config.touchScale * bOffset.scale,
                        editMode = showLayoutEditor,
                        onMoved = { nx, ny -> onUpdateTouchOffset(bOffset.copy(normX = nx, normY = ny)) },
                        onPressChange = { brakePressed = it },
                    )

                    // R (Hop / Drift) button
                    TouchActionButton(
                        label = "R",
                        subLabel = "DRIFT",
                        accent = telemetryColors.warn,
                        active = driftPressed,
                        offset = rOffset,
                        containerWidthPx = widthPx,
                        containerHeightPx = heightPx,
                        scale = config.touchScale * rOffset.scale,
                        editMode = showLayoutEditor,
                        onMoved = { nx, ny -> onUpdateTouchOffset(rOffset.copy(normX = nx, normY = ny)) },
                        onPressChange = { driftPressed = it },
                    )

                    // L (Item / Hold Trail) button
                    TouchActionButton(
                        label = if (itemLatched) "L · HOLD" else "L",
                        subLabel = "ITEM",
                        accent = telemetryColors.cyan,
                        active = itemPressed || itemLatched,
                        offset = lOffset,
                        containerWidthPx = widthPx,
                        containerHeightPx = heightPx,
                        scale = config.touchScale * lOffset.scale,
                        editMode = showLayoutEditor,
                        onMoved = { nx, ny -> onUpdateTouchOffset(lOffset.copy(normX = nx, normY = ny)) },
                        onPressChange = { pressed ->
                            itemPressed = pressed
                            if (pressed && itemLatched) itemLatched = false
                        },
                    )

                    // X (Trick / Look Back)
                    TouchActionButton(
                        label = "X",
                        subLabel = "TRICK",
                        accent = Color.White,
                        active = trickPressed,
                        offset = xOffset,
                        containerWidthPx = widthPx,
                        containerHeightPx = heightPx,
                        scale = config.touchScale * xOffset.scale,
                        editMode = showLayoutEditor,
                        onMoved = { nx, ny -> onUpdateTouchOffset(xOffset.copy(normX = nx, normY = ny)) },
                        onPressChange = { trickPressed = it },
                    )
                }
            }
        }
    }

    if (showPitMenu) {
        ModalBottomSheet(onDismissRequest = { showPitMenu = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${profile.title} · Pit Menu",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Live Frame-Pacing: ${telemetry.currentFps.roundToInt()} FPS · 1% Low ${telemetry.onePercentLowFps.roundToInt()} · ${internalW}×${internalH}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Target FPS", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 120).forEach { fps ->
                        FilterChip(
                            selected = config.targetFps == fps,
                            onClick = { onUpdateConfig { it.copy(targetFps = fps) } },
                            label = { Text("$fps FPS") },
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
                Text("Internal Render Scale", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        RenderScaleOption.NATIVE_WII,
                        RenderScaleOption.BALANCED_HD,
                        RenderScaleOption.TABLET_OPTIMAL,
                        RenderScaleOption.FULL_HD,
                    ).forEach { opt ->
                        FilterChip(
                            selected = abs(config.renderScale - opt.scale) < 0.05f,
                            onClick = { onUpdateConfig { it.copy(renderScale = opt.scale) } },
                            label = { Text(opt.label) },
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
                ToggleRowCard(
                    title = "ADPF Big-Core Hint Session",
                    description = "Keep Dimensity 8350 clocks locked for consistent 1% lows",
                    checked = config.adpfPerformanceHints,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(adpfPerformanceHints = v) } },
                    testTag = "pit_toggle_adpf",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showPitMenu = false
                            showLayoutEditor = true
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.DragIndicator, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Touch Layout")
                    }
                    OutlinedButton(
                        onClick = onResetTouchOffsets,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Touch Positions")
                    }
                }
                Button(
                    onClick = {
                        showPitMenu = false
                        onExitRace()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Exit Race to Garage")
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun TouchPadControl(
    offset: TouchControlOffset,
    containerWidthPx: Float,
    containerHeightPx: Float,
    baseSizeDp: Float,
    editMode: Boolean,
    onMoved: (Float, Float) -> Unit,
    content: @Composable () -> Unit,
) {
    val sizeDp = baseSizeDp.coerceIn(72f, 190f).dp
    val sizePx = with(LocalDensity.current) { sizeDp.toPx() }
    val xPx = (offset.normX * containerWidthPx - sizePx / 2f).coerceIn(0f, (containerWidthPx - sizePx).coerceAtLeast(0f))
    val yPx = (offset.normY * containerHeightPx - sizePx / 2f).coerceIn(0f, (containerHeightPx - sizePx).coerceAtLeast(0f))

    Box(
        modifier = Modifier
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .size(sizeDp)
            .then(
                if (editMode) {
                    Modifier.pointerInput(offset.id, containerWidthPx, containerHeightPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val nx = (offset.normX + dragAmount.x / containerWidthPx.coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
                            val ny = (offset.normY + dragAmount.y / containerHeightPx.coerceAtLeast(1f)).coerceIn(0.14f, 0.90f)
                            onMoved(nx, ny)
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }
}

@Composable
private fun TouchActionButton(
    label: String,
    subLabel: String,
    accent: Color,
    active: Boolean,
    offset: TouchControlOffset,
    containerWidthPx: Float,
    containerHeightPx: Float,
    scale: Float,
    editMode: Boolean,
    onMoved: (Float, Float) -> Unit,
    onPressChange: (Boolean) -> Unit,
) {
    val sizeDp = (64f * scale).coerceIn(52f, 112f).dp
    val sizePx = with(LocalDensity.current) { sizeDp.toPx() }
    val xPx = (offset.normX * containerWidthPx - sizePx / 2f).coerceIn(0f, (containerWidthPx - sizePx).coerceAtLeast(0f))
    val yPx = (offset.normY * containerHeightPx - sizePx / 2f).coerceIn(0f, (containerHeightPx - sizePx).coerceAtLeast(0f))

    Box(
        modifier = Modifier
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .size(sizeDp)
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.72f) else Color(0x88141A24))
            .border(
                width = if (editMode) 2.5.dp else 1.5.dp,
                color = if (editMode) Color.Yellow else accent,
                shape = CircleShape,
            )
            .pointerInput(editMode, offset.id, containerWidthPx, containerHeightPx) {
                if (editMode) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val nx = (offset.normX + dragAmount.x / containerWidthPx.coerceAtLeast(1f)).coerceIn(0.06f, 0.94f)
                        val ny = (offset.normY + dragAmount.y / containerHeightPx.coerceAtLeast(1f)).coerceIn(0.14f, 0.90f)
                        onMoved(nx, ny)
                    }
                } else {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            when (event.type) {
                                PointerEventType.Press -> onPressChange(true)
                                PointerEventType.Release,
                                PointerEventType.Exit,
                                -> onPressChange(false)
                                else -> {
                                    val anyPressed = event.changes.any { it.pressed }
                                    onPressChange(anyPressed)
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }
}
