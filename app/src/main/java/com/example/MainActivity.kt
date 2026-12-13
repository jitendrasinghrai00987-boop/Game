package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.firebase.configureAppCheck
import com.example.ui.screens.AegisGameScreen
import com.example.ui.screens.CoreScreen
import com.example.ui.screens.SmartHomeScreen
import com.example.ui.screens.TelemetryScreen
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepHudSurface
import com.example.ui.theme.JarvisHubTheme
import com.example.ui.theme.ObsidianAbyss
import com.example.viewmodel.JarvisNavEvent
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.launch

const val ROUTE_CORE = "core_screen"
const val ROUTE_SMART_HOME = "smart_home_screen"
const val ROUTE_GAME = "aegis_game_screen"
const val ROUTE_TELEMETRY = "telemetry_screen"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    NavDestination(
        route = ROUTE_CORE,
        labelRes = R.string.nav_core,
        selectedIcon = Icons.Filled.Hub,
        unselectedIcon = Icons.Outlined.Hub,
        testTag = "nav_core"
    ),
    NavDestination(
        route = ROUTE_SMART_HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    NavDestination(
        route = ROUTE_GAME,
        labelRes = R.string.nav_game,
        selectedIcon = Icons.Filled.SportsEsports,
        unselectedIcon = Icons.Outlined.SportsEsports,
        testTag = "nav_game"
    ),
    NavDestination(
        route = ROUTE_TELEMETRY,
        labelRes = R.string.nav_telemetry,
        selectedIcon = Icons.Filled.Analytics,
        unselectedIcon = Icons.Outlined.Analytics,
        testTag = "nav_telemetry"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            JarvisHubTheme {
                JarvisHubApp()
            }
        }
    }
}

@Composable
fun JarvisHubApp(
    viewModel: JarvisViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_CORE
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updateMicPermission(granted)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateMicPermission(granted)
        if (granted) {
            viewModel.startVoiceListening()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission denied. You can still type commands below.")
            }
        }
    }

    fun handleVoiceTap() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updateMicPermission(hasPerm)
        if (hasPerm) {
            viewModel.toggleVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.navEvents.collect { event ->
            when (event) {
                JarvisNavEvent.OpenGame -> navigateTo(ROUTE_GAME)
                JarvisNavEvent.OpenSmartHome -> navigateTo(ROUTE_SMART_HOME)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianAbyss,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = DeepHudSurface,
                        tonalElevation = 4.dp
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ArcCyan,
                                    selectedTextColor = ArcCyan,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = DeepHudSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ArcCyan,
                                    selectedTextColor = ArcCyan,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_CORE,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_CORE) {
                        CoreScreen(
                            uiState = uiState,
                            onCoreVoiceTap = ::handleVoiceTap,
                            onSubmitCommand = { viewModel.submitCommand(it, fromVoice = false) },
                            onRetryCommand = { viewModel.retryLastCommand() },
                            onToggleAutoListen = { viewModel.setAutoListen(it) },
                            onStopSpeaking = { viewModel.stopSpeaking() },
                            onDismissVoiceHint = { viewModel.clearVoiceHint() },
                            onOpenGameQuick = { navigateTo(ROUTE_GAME) }
                        )
                    }
                    composable(ROUTE_SMART_HOME) {
                        SmartHomeScreen(
                            uiState = uiState,
                            onSelectRoom = { viewModel.selectRoom(it) },
                            onActivateScene = { viewModel.activateScene(it) },
                            onToggleDevice = { viewModel.toggleDevice(it) },
                            onSetDeviceLevel = { id, lvl -> viewModel.setDeviceLevel(id, lvl) },
                            onCycleClimateMode = { viewModel.cycleClimateMode(it) }
                        )
                    }
                    composable(ROUTE_GAME) {
                        AegisGameScreen(
                            highScore = uiState.gameHighScore,
                            bestWave = uiState.gameBestWave,
                            debriefState = uiState.gameDebriefState,
                            onRecordResult = { s, w, n -> viewModel.recordGameResult(s, w, n) },
                            onRequestDebrief = { s, w, n -> viewModel.requestGameDebrief(s, w, n) },
                            onResetDebrief = { viewModel.resetGameDebrief() }
                        )
                    }
                    composable(ROUTE_TELEMETRY) {
                        TelemetryScreen(
                            uiState = uiState,
                            onToggleAutoListen = { viewModel.setAutoListen(it) },
                            onToggleTts = { viewModel.setTtsEnabled(it) },
                            onSpeechRateChange = { viewModel.setSpeechRate(it) },
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onClearLogs = { viewModel.clearLogs() }
                        )
                    }
                }
            }
        }
    }
}
