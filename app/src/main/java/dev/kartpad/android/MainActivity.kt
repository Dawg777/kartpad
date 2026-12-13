package dev.kartpad.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.kartpad.android.data.GameProfile
import dev.kartpad.android.ui.KartPadViewModel
import dev.kartpad.android.ui.components.ShaderPrecompileModal
import dev.kartpad.android.ui.screens.ControlsScreen
import dev.kartpad.android.ui.screens.DataAndUpdaterScreen
import dev.kartpad.android.ui.screens.LauncherScreen
import dev.kartpad.android.ui.screens.OptimizerScreen
import dev.kartpad.android.ui.screens.RaceScreen
import dev.kartpad.android.ui.theme.KartPadTheme
import kotlinx.serialization.Serializable

@Serializable data object GarageRoute
@Serializable data object OptimizerRoute
@Serializable data object DataRoute
@Serializable data object ControlsRoute
@Serializable data class RaceRoute(val profileId: String)

private data class TopDestination(
    val route: Any,
    val labelRes: Int,
    val icon: ImageVector,
    val tag: String,
)

class MainActivity : ComponentActivity() {

    private val viewModel: KartPadViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val config by viewModel.config.collectAsStateWithLifecycle()
            KartPadTheme(darkTheme = config.darkMode) {
                KartPadRootApp(viewModel = viewModel)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (viewModel.handleHardwareKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (viewModel.handleHardwareMotion(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }
}

@Composable
private fun KartPadRootApp(viewModel: KartPadViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val config by viewModel.config.collectAsStateWithLifecycle()
    val hardware by viewModel.hardwareProfile.collectAsStateWithLifecycle()
    val benchmarks by viewModel.benchmarks.collectAsStateWithLifecycle()
    val miis by viewModel.miis.collectAsStateWithLifecycle()
    val ghosts by viewModel.ghosts.collectAsStateWithLifecycle()
    val touchOffsets by viewModel.touchOffsets.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val motionSteer by viewModel.motionSteer.collectAsStateWithLifecycle()
    val controllers by viewModel.connectedControllers.collectAsStateWithLifecycle()
    val retroCheckState by viewModel.retroCheckState.collectAsStateWithLifecycle()
    val retroWorkInfo by viewModel.retroWorkInfo.collectAsStateWithLifecycle()
    val shaderPrecompile by viewModel.shaderPrecompile.collectAsStateWithLifecycle()
    val benchmarkState by viewModel.benchmarkState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val renderer = remember { viewModel.createRenderer() }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.importExtractedFolder(uri)
    }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importGameZip(uri)
    }
    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importCommonKey(uri)
    }
    val saveExportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) viewModel.exportSaveBackup(uri)
    }
    val ghostPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importGhostFile(uri)
    }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.checkAndAutoUpdateRetroRewind(startUpdateIfAvailable = true)
    }

    val context = androidx.compose.ui.platform.LocalContext.current

    fun requestUpdateWithNotifPerm() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.checkAndAutoUpdateRetroRewind(startUpdateIfAvailable = true)
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusBanner()
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val isInRace = backStackEntry?.destination?.hasRoute<RaceRoute>() == true

    val topDestinations = remember {
        listOf(
            TopDestination(GarageRoute, R.string.nav_launcher, Icons.Rounded.Flag, "tab_garage"),
            TopDestination(OptimizerRoute, R.string.nav_optimizer, Icons.Rounded.Tune, "tab_optimizer"),
            TopDestination(DataRoute, R.string.nav_updater, Icons.Rounded.CloudDownload, "tab_updater"),
            TopDestination(ControlsRoute, R.string.nav_controls, Icons.Rounded.SportsEsports, "tab_controls"),
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp && !isInRace

        Scaffold(
            contentWindowInsets = if (isInRace) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isInRace) {
                    NavigationBar {
                        topDestinations.forEach { dest ->
                            val selected = backStackEntry?.destination?.hasRoute(dest.route::class) == true
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(GarageRoute) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(dest.icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        topDestinations.forEach { dest ->
                            val selected = backStackEntry?.destination?.hasRoute(dest.route::class) == true
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(GarageRoute) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(dest.icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = GarageRoute,
                    ) {
                        composable<GarageRoute> {
                            LauncherScreen(
                                config = config,
                                hardware = hardware,
                                retroCheckState = retroCheckState,
                                retroWorkInfo = retroWorkInfo,
                                onLaunchProfile = { profile ->
                                    viewModel.launchRace(profile) {
                                        navController.navigate(RaceRoute(profile.id))
                                    }
                                },
                                onApplyTabletOptimization = { fps ->
                                    viewModel.applyHonorPadOptimization(fps)
                                },
                                onCheckRetroUpdate = { requestUpdateWithNotifPerm() },
                                onCancelRetroUpdate = { viewModel.cancelRetroUpdate() },
                                onChangeLaunchPref = { pref ->
                                    viewModel.updateConfig { it.copy(launchPreference = pref) }
                                },
                                onToggleTheme = {
                                    viewModel.updateConfig { it.copy(darkMode = !it.darkMode) }
                                },
                                onNavigateOptimizer = {
                                    navController.navigate(OptimizerRoute)
                                },
                            )
                        }

                        composable<OptimizerRoute> {
                            OptimizerScreen(
                                config = config,
                                hardware = hardware,
                                telemetry = telemetry,
                                benchmarkState = benchmarkState,
                                benchmarks = benchmarks,
                                onUpdateConfig = viewModel::updateConfig,
                                onApplySpeedPreset = viewModel::applySpeedPreset,
                                onRunBenchmark = {
                                    viewModel.runTenSecondBenchmark {
                                        navController.navigate(RaceRoute(GameProfile.BASE.id))
                                    }
                                },
                                onCopyDiagnostics = viewModel::copyDiagnosticsReport,
                            )
                        }

                        composable<DataRoute> {
                            DataAndUpdaterScreen(
                                config = config,
                                miis = miis,
                                ghosts = ghosts,
                                retroCheckState = retroCheckState,
                                retroWorkInfo = retroWorkInfo,
                                onUpdateConfig = viewModel::updateConfig,
                                onCheckRetroUpdate = { requestUpdateWithNotifPerm() },
                                onTriggerPackSyncNow = { viewModel.triggerRetroPackSyncNow() },
                                onCancelRetroUpdate = viewModel::cancelRetroUpdate,
                                onPickGameFolder = { folderPicker.launch(null) },
                                onPickGameZip = { zipPicker.launch(arrayOf("application/zip", "*/*")) },
                                onPickCommonKey = { keyPicker.launch(arrayOf("application/octet-stream", "*/*")) },
                                onExportSaveBackup = { saveExportPicker.launch("rksys.dat") },
                                onImportGhost = { ghostPicker.launch(arrayOf("application/octet-stream", "*/*")) },
                                onAddMii = viewModel::addCustomMii,
                                onRemoveMii = viewModel::removeMii,
                            )
                        }

                        composable<ControlsRoute> {
                            ControlsScreen(
                                config = config,
                                controllers = controllers,
                                motionSteer = motionSteer,
                                onUpdateConfig = viewModel::updateConfig,
                                onResetTouchLayout = viewModel::resetTouchOffsets,
                                onTestRumble = {
                                    viewModel.inputManager.triggerRumble(config.controllerRumbleStrength, 80L)
                                },
                            )
                        }

                        composable<RaceRoute> { entry ->
                            val args = entry.arguments?.getString("profileId") ?: GameProfile.BASE.id
                            val profile = GameProfile.entries.firstOrNull { it.id == args } ?: GameProfile.BASE
                            RaceScreen(
                                profile = profile,
                                config = config,
                                telemetry = telemetry,
                                touchOffsets = touchOffsets,
                                hasConnectedController = controllers.isNotEmpty(),
                                framePacingEngine = viewModel.framePacingEngine,
                                renderer = renderer,
                                onTouchControlsChanged = viewModel::updateTouchControls,
                                onUpdateTouchOffset = viewModel::updateTouchOffset,
                                onResetTouchOffsets = viewModel::resetTouchOffsets,
                                onUpdateConfig = viewModel::updateConfig,
                                onExitRace = {
                                    viewModel.stopRace(context as? ComponentActivity)
                                    navController.popBackStack()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    ShaderPrecompileModal(state = shaderPrecompile)
}
