package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import com.example.system.configureAppCheck
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.SmartToy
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.settings.VoicePersona
import com.example.ui.PetRockViewModel
import com.example.ui.components.ForgedGlassRingOverlay
import com.example.ui.components.OptionsSubmenuDialog
import com.example.ui.components.PendingOverwriteDialog
import com.example.ui.screens.DocsNatScreen
import com.example.ui.screens.ForgeScreen
import com.example.ui.screens.SquawkSwarmScreen
import com.example.ui.screens.SwitchboardScreen
import com.example.ui.theme.DynaPetRockTheme

/**
 * Type-safe route identifiers for Jetpack Navigation Compose.
 */
object DynaRoutes {
    const val ROCK = "rock_switchboard"
    const val DOCS_NAT = "docs_nat"
    const val SQUAWK = "squawk_swarm"
    const val FORGE = "forge_ci"
}

private data class NavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Single-Activity host for Dyna & Pet Rock 2027.
 * Handles edge-to-edge WindowInsets, adaptive NavigationBar / NavigationRail,
 * runtime permissions (RECORD_AUDIO, POST_NOTIFICATIONS), zero-permission SAF tree picker
 * for Sherpa Mode, and incoming OS Share Intents.
 */
class MainActivity : ComponentActivity() {
    private var activeViewModel: PetRockViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)

        val initialSharedText = extractSharedText(intent)

        setContent {
            val vm: PetRockViewModel = viewModel()
            SideEffect { activeViewModel = vm }
            val rootState by vm.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(initialSharedText) {
                if (!initialSharedText.isNullOrBlank()) {
                    vm.handleSharedIncomingText(initialSharedText)
                }
            }
            DynaPetRockTheme(palettePreset = rootState.visualSettings.palettePreset) {
                DynaAppShell(vm = vm)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Android 10+ allows ClipboardManager access only once the window holds input focus
        if (hasFocus) {
            activeViewModel?.refreshOsTelemetry()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val shared = extractSharedText(intent)
        if (!shared.isNullOrBlank()) {
            activeViewModel?.handleSharedIncomingText(shared)
            DynaAppGraph.getRepository(this).eventBus.emit(
                topic = "os.share_intent",
                sourceNode = "share-sheet",
                summary = "Shared payload (${shared.length} chars): ${shared.take(64)}"
            )
        }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            return intent.getStringExtra(Intent.EXTRA_TEXT)
        }
        return null
    }
}

@Composable
fun DynaAppShell(vm: PetRockViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DynaRoutes.ROCK
    val snackbarHostState = remember { SnackbarHostState() }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startVoiceCommand()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.refreshOsTelemetry()
        if (granted) {
            vm.sendTestNotification()
        }
    }

    // Opt-in zero-permission SAF folder picker for external Android directories
    val sherpaTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        vm.scanSherpaExternalSaf(treeUri)
    }

    // Google Drive Play Services OAuth authorization launcher
    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        vm.handleGoogleDriveResolutionResult(result.data)
    }

    // Foreground-only Location permission launcher for Geo-Tag & AR Anchors
    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshLocationPermissionState()
    }

    // Zero-permission Android Photo Picker for dynamic mobile desktop backsplash
    val customBacksplashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        vm.importCustomBacksplash(uri)
    }

    // Audio file picker for custom voice-clone reference audio sample
    val voiceCloneFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val label = uri.lastPathSegment ?: "clone_ref.wav"
            vm.saveSpeechConfig(state.visualSettings.speechConfig.copy(voiceCloneRefLabel = label))
        }
    }

    val handsFreeMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.setHandsFreeRingArmed(granted)
    }

    val handleHandsFreeToggle: (Boolean) -> Unit = { arm ->
        if (arm && !vm.acousticRingTrigger.hasRecordPermission()) {
            handsFreeMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            vm.setHandsFreeRingArmed(arm)
        }
    }

    LaunchedEffect(state.toastBanner) {
        val msg = state.toastBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    val navItems = remember {
        listOf(
            NavItem(DynaRoutes.ROCK, "Rock", Icons.Rounded.SmartToy, Icons.Outlined.SmartToy, "nav_rock"),
            NavItem(DynaRoutes.DOCS_NAT, "Docs", Icons.Rounded.Description, Icons.Outlined.Description, "nav_docs"),
            NavItem(DynaRoutes.SQUAWK, "Squawk", Icons.Rounded.CellTower, Icons.Outlined.CellTower, "nav_squawk"),
            NavItem(DynaRoutes.FORGE, "Forge", Icons.Rounded.Build, Icons.Outlined.Build, "nav_forge")
        )
    }

    val handleVoiceToggle: () -> Unit = {
        if (state.isListeningVoice) {
            vm.stopVoiceCommand()
        } else if (vm.voiceController.hasRecordPermission()) {
            vm.startVoiceCommand()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val handleRequestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.sendTestNotification()
        }
    }

    var globalPointerOffset by remember { mutableStateOf<Offset?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        globalPointerOffset = when (event.type) {
                            PointerEventType.Move, PointerEventType.Press, PointerEventType.Enter -> change?.position
                            PointerEventType.Release, PointerEventType.Exit -> null
                            else -> globalPointerOffset
                        }
                    }
                }
            }
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(DynaRoutes.ROCK) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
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
                if (useRail) {
                    NavigationRail {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(DynaRoutes.ROCK) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = DynaRoutes.ROCK,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(DynaRoutes.ROCK) {
                        SwitchboardScreen(
                            state = state,
                            onTapRock = vm::tapPetRock,
                            onLongPressWhoopie = { vm.triggerWhoopieCushion("Hold-to-vent Whoopie Cushion") },
                            onCycleFace = vm::cycleFacePreview,
                            onSherpaLocalScout = vm::scanSherpaLocalVault,
                            onSherpaPickExternalFolder = { sherpaTreeLauncher.launch(null) },
                            onCommandChange = vm::updateCommandInput,
                            onSubmitCommand = vm::submitNaturalCommand,
                            onVoiceToggle = handleVoiceToggle,
                            onClipboardIngest = vm::ingestFromClipboard,
                            onConfirmRollback = {
                                state.pendingRollbackCandidate?.let { vm.confirmRollback(it.snapshot) }
                            },
                            onDismissRollback = vm::dismissRollbackCandidate,
                            onNavigateDocs = { navController.navigate(DynaRoutes.DOCS_NAT) },
                            onCopyBlock = vm::copyBlock,
                            onShareBlock = vm::shareBlock,
                            onDeleteEvent = vm::deleteEvent,
                            onDismissAiResponse = vm::dismissAiResponse,
                            onTogglePersona = {
                                val next = if (state.visualSettings.voicePersona == VoicePersona.AETHER) {
                                    VoicePersona.AETHRA
                                } else {
                                    VoicePersona.AETHER
                                }
                                vm.setVoicePersona(next)
                            },
                            onOpenOptions = { vm.setOptionsDialogVisible(true) },
                            onCaptureGeoAnchor = { vm.captureGeoTagAnchor("Quick Field Anchor") }
                        )
                    }
                    composable(DynaRoutes.DOCS_NAT) {
                        DocsNatScreen(
                            state = state,
                            onVectorQueryChange = vm::updateVectorSearch,
                            onSelectDoc = vm::selectDoc,
                            onSaveDoc = { docName, text, snap, allowOverwrite ->
                                vm.saveDocEdits(docName, text, snap, allowOverwrite)
                            },
                            onCopyDoc = vm::copyDocToClipboard,
                            onSyncAllDocs = vm::triggerDynamicSyncAll,
                            onToggleRevealHiddenFiles = vm::toggleRevealHiddenFiles,
                            onApplyStego = vm::applyStegoWatermarkToSelectedDoc,
                            onInspectStego = vm::inspectSelectedDocStego,
                            onStripStego = vm::stripSelectedDocStego,
                            onCreateSnapshot = vm::createManualSnapshot,
                            onInspectDiff = vm::inspectSnapshotDiff,
                            onRollbackSnapshot = vm::confirmRollback,
                            onCopyBlock = vm::copyBlock,
                            onShareBlock = vm::shareBlock,
                            onDeleteSnapshot = vm::deleteSnapshot,
                            onDeleteDoc = vm::deleteDoc
                        )
                    }
                    composable(DynaRoutes.SQUAWK) {
                        SquawkSwarmScreen(
                            state = state,
                            onSelectChannel = vm::setActiveChannel,
                            onSendSquawk = vm::sendSquawkMessage,
                            onVoiceToggle = handleVoiceToggle,
                            onToggleRogerBeep = vm::toggleRogerBeep,
                            onToggleTts = vm::toggleTts,
                            onStopAllAudio = vm::stopAllAudio,
                            onVerifyRclonePlan = vm::verifyAndStageRclonePlan,
                            onCopyRcloneCommand = vm::copyRclonePlan,
                            onUpdateRcloneOptions = vm::saveRcloneOptions,
                            onAddCustomRemote = vm::addCustomRcloneRemote,
                            onDeleteRcloneRemote = vm::deleteRcloneRemote,
                            onAuthorizeDrive = {
                                vm.authorizeGoogleDrive { req -> driveAuthLauncher.launch(req) }
                            },
                            onSignInCredentialManager = vm::signInWithCredentialManager,
                            onSetManualDriveToken = vm::setManualDriveToken,
                            onSearchDrive = vm::listDriveFiles,
                            onPullDriveFile = vm::pullDriveFileToVault,
                            onPushSelectedDocToDrive = vm::pushSelectedDocToDrive,
                            onCheckWayback = vm::checkWayback,
                            onArchiveToWayback = vm::archiveToWayback,
                            onRequestLocationPermission = {
                                locationPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onCaptureGeoAnchor = { label -> vm.captureGeoTagAnchor(label) },
                            onOpenMapsPin = vm::openLastAnchorInGoogleMaps,
                            onRegisterSwarmNode = vm::registerSwarmNode,
                            onRemoveSwarmNode = vm::removeSwarmNode,
                            onFlushSync = vm::triggerDynamicSyncAll,
                            onCopyBlock = vm::copyBlock,
                            onShareBlock = vm::shareBlock,
                            onDeleteSquawk = vm::deleteSquawk
                        )
                    }
                    composable(DynaRoutes.FORGE) {
                        ForgeScreen(
                            state = state,
                            onCreateSkill = vm::createCustomSkill,
                            onToggleSkill = vm::toggleSkill,
                            onRunCiSuite = vm::runCiSuite,
                            onCopyCiYaml = vm::copyCiWorkflowToClipboard,
                            onRequestNotificationPermission = handleRequestNotifications,
                            onSendTestNotification = vm::sendTestNotification,
                            onRefreshOsTelemetry = vm::refreshOsTelemetry,
                            onIngestClipboard = vm::ingestFromClipboard,
                            onSelectPalette = vm::setPalette,
                            onSelectBacksplashMode = vm::setBacksplashMode,
                            onPickCustomBacksplash = {
                                customBacksplashLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onOpenOptions = { vm.setOptionsDialogVisible(true) },
                            onSelectAnimationTier = vm::setAnimationTier,
                            onChangePoofSpeed = vm::setPoofSpeed,
                            onToggleAutoCalmOnFrustration = vm::setAutoCalmOnFrustration,
                            onToggleHandsFreeArmed = handleHandsFreeToggle,
                            onSummonRing = { vm.summonForgedRing("Recalled from Forge") },
                            onStopAllAudio = vm::stopAllAudio,
                            onCopyBlock = vm::copyBlock,
                            onShareBlock = vm::shareBlock,
                            onDeleteSkill = vm::deleteSkill
                        )
                    }
                }
            }
        }

        // Draggable Forged Glass Ring radial orb overlay across all routes
        ForgedGlassRingOverlay(
            visualSettings = state.visualSettings,
            isRingExpanded = state.isRingExpanded,
            isRingVisible = state.isRingVisible,
            isHardwareNear = state.isHardwareNear,
            pointerOffset = globalPointerOffset,
            onToggleExpanded = vm::setRingExpanded,
            onDismissRing = vm::dismissForgedRing,
            onSummonRing = { vm.summonForgedRing("Recalled at last spot") },
            onSaveRingPosition = vm::saveRingPosition,
            onQuickSync = vm::triggerDynamicSyncAll,
            onQuickSherpa = vm::scanSherpaLocalVault,
            onQuickNatSnapshot = { vm.createManualSnapshot("Forged Ring Quick Checkpoint") },
            onQuickSquawk = { navController.navigate(DynaRoutes.SQUAWK) },
            onSimulateClapOrWhoopie = {
                vm.summonForgedRing("Hands-Free Test Recall")
                vm.triggerWhoopieCushion("Forged Ring Acoustic Test")
            },
            onSelectPalette = vm::setPalette,
            onSelectAnimationTier = vm::setAnimationTier,
            onChangePoofSpeed = vm::setPoofSpeed,
            onToggleHandsFreeArmed = handleHandsFreeToggle,
            onToggleAutoCalmOnFrustration = vm::setAutoCalmOnFrustration,
            onStopAllAudio = vm::stopAllAudio,
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
        )

        // Options & Speech Endpoints Submenu Dialog
        OptionsSubmenuDialog(
            state = state,
            onDismiss = { vm.setOptionsDialogVisible(false) },
            onSelectPersona = vm::setVoicePersona,
            onTestPersonaVoice = vm::testPersonaVoice,
            onSaveSpeechConfig = vm::saveSpeechConfig,
            onProbeSpeechEndpoints = vm::probeSpeechEndpoints,
            onPickVoiceCloneAudio = { voiceCloneFileLauncher.launch("audio/*") },
            onSelectBacksplashMode = vm::setBacksplashMode,
            onPickCustomBacksplash = {
                customBacksplashLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onSaveDuressPinConfig = vm::saveDuressPinConfig,
            onVerifyPinEntry = vm::verifyPinEntry
        )

        // Non-Destructive Overwrite Gate Dialog
        PendingOverwriteDialog(
            request = state.pendingOverwrite,
            onSaveSafeCopy = { vm.approvePendingOverwrite(saveAsNonDestructiveCopy = true) },
            onAuthorizeOverwrite = { vm.approvePendingOverwrite(saveAsNonDestructiveCopy = false) },
            onCancel = vm::dismissPendingOverwrite
        )
    }
}
