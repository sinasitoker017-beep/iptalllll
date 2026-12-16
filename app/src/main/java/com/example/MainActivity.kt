package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.security.configureAppCheck
import com.example.ui.screens.JarvisConsoleScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TaskHistoryScreen
import com.example.ui.theme.JarvisCarbon
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTheme

private object JarvisRoutes {
    const val CONSOLE = "console"
    const val TASKS = "tasks"
    const val MEMORY = "memory"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before rendering UI or creating ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            JarvisTheme {
                JarvisAppRoot()
            }
        }
    }
}

@Composable
fun JarvisAppRoot(
    viewModel: JarvisViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: JarvisRoutes.CONSOLE

    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeSteps by viewModel.activeSteps.collectAsStateWithLifecycle()
    val pendingApproval by viewModel.pendingApproval.collectAsStateWithLifecycle()
    val attachedImageUri by viewModel.attachedImageUri.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val taskHistory by viewModel.taskHistory.collectAsStateWithLifecycle()
    val speechAvailable by viewModel.speechRecognitionAvailable.collectAsStateWithLifecycle()
    val ttsAvailable by viewModel.ttsAvailable.collectAsStateWithLifecycle()
    val ttsLanguageSupported by viewModel.ttsPreferredLanguageSupported.collectAsStateWithLifecycle()
    val ttsLanguageStatusText by viewModel.ttsLanguageStatusText.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val destinations = listOf(
        NavDestination(
            route = JarvisRoutes.CONSOLE,
            labelRes = R.string.nav_console,
            selectedIcon = Icons.Rounded.SmartToy,
            unselectedIcon = Icons.Outlined.SmartToy,
            testTag = "nav_console"
        ),
        NavDestination(
            route = JarvisRoutes.TASKS,
            labelRes = R.string.nav_tasks,
            selectedIcon = Icons.Rounded.History,
            unselectedIcon = Icons.Outlined.History,
            testTag = "nav_tasks"
        ),
        NavDestination(
            route = JarvisRoutes.MEMORY,
            labelRes = R.string.nav_memory,
            selectedIcon = Icons.Rounded.Psychology,
            unselectedIcon = Icons.Outlined.Psychology,
            testTag = "nav_memory"
        ),
        NavDestination(
            route = JarvisRoutes.SETTINGS,
            labelRes = R.string.nav_settings,
            selectedIcon = Icons.Rounded.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            testTag = "nav_settings"
        )
    )

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = JarvisObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = JarvisCarbon) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = JarvisCyan,
                                    selectedTextColor = JarvisCyan,
                                    indicatorColor = JarvisSurfaceElevated,
                                    unselectedIconColor = JarvisTextMuted,
                                    unselectedTextColor = JarvisTextMuted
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
                if (useNavigationRail) {
                    NavigationRail(containerColor = JarvisCarbon) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = JarvisCyan,
                                    selectedTextColor = JarvisCyan,
                                    indicatorColor = JarvisSurfaceElevated,
                                    unselectedIconColor = JarvisTextMuted,
                                    unselectedTextColor = JarvisTextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = JarvisRoutes.CONSOLE,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(JarvisRoutes.CONSOLE) {
                        JarvisConsoleScreen(
                            coreState = coreState,
                            isOnline = isOnline,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            audioLevel = audioLevel,
                            partialTranscript = partialTranscript,
                            settings = settings,
                            conversations = conversations,
                            activeSteps = activeSteps,
                            pendingApproval = pendingApproval,
                            attachedImageUri = attachedImageUri,
                            statusBanner = statusBanner,
                            onStartListening = viewModel::startVoiceListening,
                            onStopListening = viewModel::stopVoiceListening,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onStopAll = viewModel::stopAllAutomation,
                            onSubmitCommand = viewModel::submitCommand,
                            onAttachImage = viewModel::attachImage,
                            onApprovePlan = viewModel::approvePendingPlan,
                            onCancelPlan = viewModel::cancelPendingPlan,
                            onToggleVoiceReply = viewModel::setVoiceResponseEnabled,
                            onDismissBanner = viewModel::clearStatusBanner
                        )
                    }

                    composable(JarvisRoutes.TASKS) {
                        TaskHistoryScreen(
                            tasks = taskHistory,
                            onDeleteTask = viewModel::deleteTask,
                            onClearAll = viewModel::clearTaskHistory
                        )
                    }

                    composable(JarvisRoutes.MEMORY) {
                        MemoryScreen(
                            memories = memories,
                            onAddMemory = viewModel::addManualMemory,
                            onDeleteMemory = viewModel::deleteMemory,
                            onClearAllMemories = viewModel::clearAllMemories,
                            onClearConversations = viewModel::clearConversations
                        )
                    }

                    composable(JarvisRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            isOnline = isOnline,
                            speechRecognitionAvailable = speechAvailable,
                            ttsAvailable = ttsAvailable,
                            ttsLanguageSupported = ttsLanguageSupported,
                            ttsLanguageStatusText = ttsLanguageStatusText,
                            onSetVoiceResponse = viewModel::setVoiceResponseEnabled,
                            onSetContinuousListening = viewModel::setContinuousListeningEnabled,
                            onSetSpeechRate = viewModel::setSpeechRate,
                            onSetPreferredLanguage = viewModel::setPreferredLanguage,
                            onSetOfflineFallback = viewModel::setOfflineFallbackEnabled,
                            onSetConfirmSensitive = viewModel::setConfirmSensitiveActions,
                            onSetPrimaryModel = viewModel::setPrimaryModelName,
                            onSetCustomDirective = viewModel::setCustomSystemDirective
                        )
                    }
                }
            }
        }
    }
}
