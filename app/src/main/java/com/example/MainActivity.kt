package com.example

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.firebase.LinkedGameProfile
import com.example.data.firebase.PlayAccountRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.local.GuestAppEntity
import com.example.data.local.ScriptEntity
import com.example.data.model.LaunchMode
import com.example.data.model.PreFlightFixType
import com.example.data.model.SessionState
import com.example.debugbridge.DevBridgePlatform
import com.example.ui.FridaBoxViewModel
import com.example.ui.ai.AiAndAntiGemScreen
import com.example.ui.ai.AiBridgeSubTab
import com.example.ui.ai.GemNAiBridgeViewModel
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.performSignOut
import com.example.ui.console.ComposedAgentPreviewDialog
import com.example.ui.console.FloatingConsoleOverlay
import com.example.ui.gadgets.GadgetsScreen
import com.example.ui.play.HubSubTab
import com.example.ui.play.PlayAccountUiState
import com.example.ui.play.PlayAccountViewModel
import com.example.ui.play.PlayHubAndGuideScreen
import com.example.ui.scripts.ScriptEditorScreen
import com.example.ui.scripts.ScriptsScreen
import com.example.ui.theme.FridaBoxTheme
import com.example.ui.workspace.CloneInstalledAppSheet
import com.example.ui.workspace.ComputerAttachSheet
import com.example.ui.workspace.GuestDetailSheet
import com.example.ui.workspace.OnboardingDialog
import com.example.ui.workspace.WorkspaceScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private const val ROUTE_WORKSPACE = "workspace"
private const val ROUTE_SCRIPTS = "scripts"
private const val ROUTE_AI_BRIDGE = "ai_bridge"
private const val ROUTE_GADGETS = "gadgets"
private const val ROUTE_PLAY_HUB = "play_hub"
private const val ROUTE_EDITOR = "script_editor/{scriptId}"

private data class TopLevelDestination(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector
)

private val Destinations = listOf(
  TopLevelDestination(ROUTE_WORKSPACE, "Không gian", Icons.Rounded.Apps, Icons.Outlined.Apps),
  TopLevelDestination(ROUTE_SCRIPTS, "Kịch bản", Icons.Rounded.Code, Icons.Outlined.Code),
  TopLevelDestination(ROUTE_AI_BRIDGE, "AI Bridge", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
  TopLevelDestination(ROUTE_GADGETS, "Gadget", Icons.Rounded.Memory, Icons.Outlined.Memory),
  TopLevelDestination(ROUTE_PLAY_HUB, "CH Play", Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports)
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // STEP 1: Configure App Check with launch intent BEFORE setContent, ViewModels, or Firebase calls
    configureAppCheck(this, intent)

    // STEP 2: Install debug-only loopback bridge hooks (no-op in release builds via src/release/)
    DevBridgePlatform.installAppHooks(application)
    DevBridgePlatform.registerNamedTarget("activity", this)

    enableEdgeToEdge()
    setContent {
      GemNAppEntry()
    }
  }
}

@Composable
private fun GemNAppEntry(
  viewModel: FridaBoxViewModel = viewModel()
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose {
      Firebase.auth.removeAuthStateListener(listener)
    }
  }

  // Silent optional auto sign-in if the user previously linked CH Play; never blocks opening GemN!
  LaunchedEffect(Unit) {
    if (Firebase.auth.currentUser == null) {
      attemptAutoSignIn(context)
    }
  }

  val aiBridgeViewModel: GemNAiBridgeViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        GemNAiBridgeViewModel(
          application = context.applicationContext as Application,
          toolDelegate = viewModel
        )
      }
    }
  )

  FridaBoxTheme(darkTheme = uiState.darkTheme) {
    val signedInUser = currentUser
    // Only instantiate PlayAccountViewModel & Firestore listeners when user actually signs in
    val playViewModel: PlayAccountViewModel? = if (signedInUser != null) {
      key(signedInUser.uid) {
        val appContext = remember(context) { context.applicationContext }
        val playRepository = remember(appContext) { PlayAccountRepository(appContext) }
        viewModel(
          key = signedInUser.uid,
          factory = viewModelFactory {
            initializer {
              PlayAccountViewModel(
                uid = signedInUser.uid,
                displayName = signedInUser.displayName ?: "",
                email = signedInUser.email ?: "",
                repository = playRepository
              )
            }
          }
        )
      }
    } else {
      null
    }

    GemNMainShell(
      signedInUser = signedInUser,
      viewModel = viewModel,
      aiBridgeViewModel = aiBridgeViewModel,
      playViewModel = playViewModel
    )
  }
}

@Composable
private fun GemNMainShell(
  signedInUser: FirebaseUser?,
  viewModel: FridaBoxViewModel,
  aiBridgeViewModel: GemNAiBridgeViewModel,
  playViewModel: PlayAccountViewModel?
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val aiState by aiBridgeViewModel.uiState.collectAsStateWithLifecycle()
  val playState: PlayAccountUiState? = playViewModel?.uiState?.collectAsStateWithLifecycle()?.value

  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()

  var showCloneSheet by remember { mutableStateOf(false) }
  var detailGuestPackage by remember { mutableStateOf<String?>(null) }
  var pendingExportScript by remember { mutableStateOf<ScriptEntity?>(null) }
  var selectedHubSubTab by remember { mutableStateOf(HubSubTab.CH_PLAY) }
  var selectedAiSubTab by remember { mutableStateOf(AiBridgeSubTab.GEMINI_AGENT) }

  val readyPlayState = playState as? PlayAccountUiState.Ready
  val linkedGamePackages = remember(readyPlayState?.linkedGames) {
    readyPlayState?.linkedGames
      ?.filter { it.status == LinkedGameProfile.STATUS_CONNECTED }
      ?.map { it.packageName }
      ?.toSet()
      ?: emptySet()
  }

  // Real SAF Document Pickers & Export Launchers (zero storage permissions!)
  val apkPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) viewModel.importApkFromSaf(uri)
  }

  val scriptPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) viewModel.importScriptFromSaf(uri)
  }

  val exportLogsLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/plain")
  ) { uri: Uri? ->
    if (uri != null) viewModel.exportLogs(uri)
  }

  val exportScriptLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/javascript")
  ) { uri: Uri? ->
    val scriptToExport = pendingExportScript
    if (uri != null && scriptToExport != null) {
      viewModel.exportScript(uri, scriptToExport)
    }
    pendingExportScript = null
  }

  fun copyToClipboard(label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
    viewModel.notifyCopied(label)
  }

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  fun launchNativePackage(packageName: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launchIntent != null) {
      launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      runCatching { context.startActivity(launchIntent) }
        .onFailure { viewModel.notifyAppLaunchUnavailable(packageName) }
    } else {
      viewModel.notifyAppLaunchUnavailable(packageName)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.snackbarEvents.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  LaunchedEffect(aiBridgeViewModel) {
    aiBridgeViewModel.toastEvents.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  LaunchedEffect(playViewModel) {
    playViewModel?.toastMessages?.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.launchNativePackageEvent.collect { pkg ->
      launchNativePackage(pkg)
    }
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_WORKSPACE
  val isEditorRoute = currentRoute.startsWith("script_editor")

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Box(modifier = Modifier.fillMaxSize()) {
      Row(modifier = Modifier.fillMaxSize()) {
        if (useNavRail && !isEditorRoute) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight()
          ) {
            Destinations.forEach { dest ->
              val selected = currentRoute == dest.route
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTopLevel(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label
                  )
                },
                label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("nav_${dest.route}")
              )
            }
          }
        }

        Scaffold(
          modifier = Modifier.weight(1f),
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          bottomBar = {
            if (!useNavRail && !isEditorRoute) {
              NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
              ) {
                Destinations.forEach { dest ->
                  val selected = currentRoute == dest.route
                  NavigationBarItem(
                    selected = selected,
                    onClick = { navigateTopLevel(dest.route) },
                    icon = {
                      Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label
                      )
                    },
                    label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("nav_${dest.route}")
                  )
                }
              }
            }
          }
        ) { innerPadding ->
          NavHost(
            navController = navController,
            startDestination = ROUTE_WORKSPACE,
            modifier = Modifier
              .fillMaxSize()
              .padding(if (isEditorRoute) PaddingValues(0.dp) else innerPadding)
          ) {
            composable(ROUTE_WORKSPACE) {
              WorkspaceScreen(
                uiState = uiState,
                evaluatePreFlight = viewModel::evaluatePreFlight,
                onSearchChange = viewModel::setSearchQuery,
                onFilterSelect = viewModel::setFilter,
                onImportApkClick = {
                  apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                },
                onCloneAppClick = {
                  viewModel.loadInstalledAppsForClone()
                  showCloneSheet = true
                },
                onModeChange = viewModel::setGuestLaunchMode,
                onLaunchGuest = { guest ->
                  playViewModel?.recordSessionForPackageIfLinked(guest.packageName)
                  viewModel.launchGuest(guest)
                },
                onStopGuest = { pkg -> viewModel.stopGuestSession(pkg) },
                onStopAllSessions = viewModel::stopAllSessions,
                onRestartGuest = viewModel::restartGuestSession,
                onOpenGuestApp = viewModel::openRunningGuestApp,
                onOpenDetails = { app -> detailGuestPackage = app.packageName },
                onOpenConnectSheet = { pkg -> viewModel.openComputerAttachSheet(pkg) },
                onOpenConsole = { viewModel.setConsoleOpen(true) },
                onPreFlightFix = { fixType, app ->
                  when (fixType) {
                    PreFlightFixType.OPEN_GADGETS -> navigateTopLevel(ROUTE_GADGETS)
                    PreFlightFixType.OPEN_SCRIPTS -> detailGuestPackage = app.packageName
                    PreFlightFixType.UPGRADE_GADGET_17 -> viewModel.pinLatest17Gadget()
                  }
                },
                onJumpToGadgets = { navigateTopLevel(ROUTE_GADGETS) },
                onJumpToGuide = {
                  selectedHubSubTab = HubSubTab.GUIDE_SUMMARY
                  navigateTopLevel(ROUTE_PLAY_HUB)
                },
                onJumpToPlayHub = {
                  selectedHubSubTab = HubSubTab.CH_PLAY
                  navigateTopLevel(ROUTE_PLAY_HUB)
                },
                onJumpToAiBridge = {
                  navigateTopLevel(ROUTE_AI_BRIDGE)
                },
                onToggleTheme = viewModel::toggleDarkTheme,
                isChPlaySignedIn = signedInUser != null,
                playGamerTag = readyPlayState?.profile?.gamerTag ?: signedInUser?.displayName,
                linkedGamePackages = linkedGamePackages,
                mcpServerRunning = aiState.localMcpRunning,
                mcpServerPort = aiState.localMcpPort
              )
            }

            composable(ROUTE_SCRIPTS) {
              ScriptsScreen(
                uiState = uiState,
                onOpenEditor = { scriptId ->
                  navController.navigate("script_editor/$scriptId")
                },
                onImportScriptSaf = {
                  scriptPickerLauncher.launch(arrayOf("text/javascript", "application/javascript", "text/plain", "*/*"))
                },
                onCreateScript = { name, category, template ->
                  viewModel.createNewScript(name, category, template) { newId ->
                    navController.navigate("script_editor/$newId")
                  }
                },
                onDuplicateScript = viewModel::duplicateScript,
                onExportScript = { script ->
                  pendingExportScript = script
                  exportScriptLauncher.launch(script.name)
                },
                onToggleScriptForGuest = viewModel::toggleScriptForGuest,
                onDeleteScript = viewModel::deleteScript
              )
            }

            composable(ROUTE_AI_BRIDGE) {
              AiAndAntiGemScreen(
                selectedSubTab = selectedAiSubTab,
                onSelectSubTab = { selectedAiSubTab = it },
                aiState = aiState,
                workspaceState = uiState,
                onSendChat = aiBridgeViewModel::sendChatPrompt,
                onGenerateScript = aiBridgeViewModel::generateStructuredFridaScript,
                onSaveDraft = aiBridgeViewModel::saveDraftToGemN,
                onToggleContext = aiBridgeViewModel::setIncludeWorkspaceContext,
                onClearChat = aiBridgeViewModel::clearChat,
                onToggleLocalServer = aiBridgeViewModel::toggleLocalMcpServer,
                onChangeLocalPort = aiBridgeViewModel::setLocalMcpPort,
                onToggleRequireToken = aiBridgeViewModel::setRequireLocalToken,
                onToggleAllowSqliteWrites = aiBridgeViewModel::setAllowSqliteWrites,
                onRegenerateToken = aiBridgeViewModel::regenerateLocalToken,
                onRunSelfTest = aiBridgeViewModel::runLocalMcpSelfTest,
                onRunDeepProbe = aiBridgeViewModel::runDeepQuickProbe,
                onClearNetworkCaptures = aiBridgeViewModel::clearNetworkCaptures,
                onUpdateAntiGemConfig = aiBridgeViewModel::updateAntiGemConfig,
                onProbeAntiGem = aiBridgeViewModel::probeAntiGemNoRoot,
                onHandshakeAntiGem = aiBridgeViewModel::handshakeAntiGemMcp,
                onCopyText = ::copyToClipboard,
                onOpenExternalUrl = { url ->
                  runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                  }
                }
              )
            }

            composable(ROUTE_GADGETS) {
              GadgetsScreen(
                uiState = uiState,
                onSyncReleases = viewModel::syncOfficialGadgetReleases,
                onPinRelease = viewModel::pinGadgetRelease,
                onPinLatest17 = viewModel::pinLatest17Gadget,
                onOpenReleaseUrl = { url ->
                  runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                  }
                },
                onJavaBridgeToggle = viewModel::setJavaBridgeEnabled,
                onJavaBridgeVersionSelect = viewModel::setJavaBridgeVersion,
                onIl2cppBridgeToggle = viewModel::setIl2cppBridgeEnabled,
                onIl2cppBridgeVersionSelect = viewModel::setIl2cppBridgeVersion
              )
            }

            composable(ROUTE_PLAY_HUB) {
              PlayHubAndGuideScreen(
                selectedSubTab = selectedHubSubTab,
                onSelectSubTab = { selectedHubSubTab = it },
                isSignedIn = signedInUser != null,
                uiState = uiState,
                playState = playState,
                userEmail = signedInUser?.email ?: "",
                onUpdateProfile = { tag, autoConnect, syncSaves ->
                  playViewModel?.updateGamerProfile(tag, autoConnect, syncSaves)
                },
                onLinkGame = { name, pkg, notes, autoLink ->
                  playViewModel?.linkGame(name, pkg, notes, autoLink)
                },
                onToggleGameStatus = { game -> playViewModel?.toggleGameConnectionStatus(game) },
                onToggleGameAutoLink = { game, enabled -> playViewModel?.toggleGameAutoLink(game, enabled) },
                onLaunchLinkedGame = { linkedGame ->
                  playViewModel?.recordManualGameSession(linkedGame)
                  val matchingGuest = uiState.guestApps.firstOrNull {
                    it.packageName.equals(linkedGame.packageName, ignoreCase = true)
                  }
                  if (matchingGuest != null) {
                    viewModel.launchGuest(matchingGuest)
                  } else {
                    launchNativePackage(linkedGame.packageName)
                  }
                },
                onUnlinkGame = { game -> playViewModel?.unlinkGame(game) },
                onSignOut = {
                  coroutineScope.launch {
                    performSignOut(context)
                  }
                },
                onJumpToWorkspace = { navigateTopLevel(ROUTE_WORKSPACE) },
                onJumpToScripts = { navigateTopLevel(ROUTE_SCRIPTS) },
                onJumpToGadgets = { navigateTopLevel(ROUTE_GADGETS) },
                onToggleTheme = viewModel::toggleDarkTheme,
                onReplayOnboarding = viewModel::reopenOnboarding
              )
            }

            composable(
              route = ROUTE_EDITOR,
              arguments = listOf(navArgument("scriptId") { type = NavType.LongType })
            ) { entry ->
              val scriptId = entry.arguments?.getLong("scriptId") ?: -1L
              val script = uiState.scripts.firstOrNull { it.id == scriptId }
              if (script != null) {
                val hasActiveOnDevice = uiState.activeSessions.values.any {
                  it.mode == LaunchMode.ON_DEVICE && it.state != SessionState.STOPPED
                }
                ScriptEditorScreen(
                  script = script,
                  hasActiveOnDeviceSession = hasActiveOnDevice,
                  validateSyntax = viewModel::validateScriptSyntax,
                  onSave = { updated, relaunch ->
                    viewModel.saveScript(updated, relaunchActiveGuest = relaunch)
                  },
                  onNavigateBack = { navController.popBackStack() }
                )
              }
            }
          }
        }
      }

      // Persistent In-App Draggable Floating Dev Pill & Console Drawer
      if (!isEditorRoute && currentRoute != ROUTE_AI_BRIDGE) {
        FloatingConsoleOverlay(
          uiState = uiState,
          onToggleOpen = viewModel::setConsoleOpen,
          onClearLogs = viewModel::clearConsole,
          onExportLogs = {
            exportLogsLauncher.launch("gemn_console_${System.currentTimeMillis()}.txt")
          },
          onDiagnosticPing = viewModel::emitDiagnosticPing,
          onCopyText = ::copyToClipboard,
          onOpenApp = viewModel::openRunningGuestApp,
          onRestartSession = viewModel::restartGuestSession,
          onStopSession = { pkg -> viewModel.stopGuestSession(pkg) },
          onOpenConnectSheet = { pkg ->
            viewModel.setConsoleOpen(false)
            viewModel.openComputerAttachSheet(pkg)
          }
        )
      }
    }
  }

  // Clone Installed App Bottom Sheet
  if (showCloneSheet) {
    CloneInstalledAppSheet(
      candidates = uiState.installedAppCandidates,
      isLoading = uiState.isLoadingInstalledApps,
      onClone = { candidate -> viewModel.cloneInstalledApp(candidate) },
      onDismiss = { showCloneSheet = false }
    )
  }

  // Guest Detail & Progressive Disclosure Sheet
  val selectedGuest: GuestAppEntity? = detailGuestPackage?.let { pkg ->
    uiState.guestApps.firstOrNull { it.packageName == pkg }
  }
  if (selectedGuest != null) {
    GuestDetailSheet(
      app = selectedGuest,
      scripts = uiState.scripts,
      onToggleScript = { scriptId -> viewModel.toggleScriptForGuest(selectedGuest, scriptId) },
      onUpdatePort = { port -> viewModel.updateGuestPort(selectedGuest, port) },
      onInspectComposedAgent = { viewModel.inspectComposedAgent(selectedGuest) },
      onCopyText = ::copyToClipboard,
      onRemoveGuest = { viewModel.removeGuestApp(selectedGuest.packageName) },
      onDismiss = { detailGuestPackage = null }
    )
  }

  // Computer Mode Waiting-for-Attach Live Sheet
  val attachSession = uiState.computerAttachSheetPackage?.let { uiState.activeSessions[it] }
  if (attachSession != null) {
    ComputerAttachSheet(
      session = attachSession,
      onCopyCommand = ::copyToClipboard,
      onMarkAttached = { viewModel.markComputerSessionAttached(attachSession.packageName) },
      onStopSession = { viewModel.stopGuestSession(attachSession.packageName) },
      onDismiss = { viewModel.openComputerAttachSheet(null) }
    )
  }

  // Composed Private Agent Preview Dialog
  val agentPreview = uiState.composedAgentPreview
  if (agentPreview != null) {
    ComposedAgentPreviewDialog(
      composedCode = agentPreview.first,
      sha256 = agentPreview.second,
      onCopy = { copyToClipboard("tệp Agent tổng hợp", agentPreview.first) },
      onDismiss = viewModel::dismissComposedAgentPreview
    )
  }

  // First-Launch Onboarding Dialog
  if (!uiState.onboardingDone) {
    OnboardingDialog(
      onComplete = viewModel::completeOnboarding,
      onOpenFullGuide = {
        viewModel.completeOnboarding()
        selectedHubSubTab = HubSubTab.GUIDE_SUMMARY
        navigateTopLevel(ROUTE_PLAY_HUB)
      }
    )
  }
}
