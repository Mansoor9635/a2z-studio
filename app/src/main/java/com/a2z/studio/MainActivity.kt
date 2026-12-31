package com.a2z.studio

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.a2z.studio.data.UserPrefs
import com.a2z.studio.designsystem.A2ZStudioTheme
import com.a2z.studio.designsystem.AdaptiveMotion
import com.a2z.studio.engine.AppUpdater
import com.a2z.studio.engine.FileInspector
import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.SafeFileStore
import com.a2z.studio.engine.SizeEstimator
import com.a2z.studio.engine.UpdateState
import com.a2z.studio.model.AdvancedOptions
import com.a2z.studio.ui.components.AdaptiveToastController
import com.a2z.studio.ui.components.AdaptiveToastHost
import com.a2z.studio.ui.components.LocalToastController
import com.a2z.studio.ui.components.ToastTone
import kotlinx.coroutines.Job
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.TaskConfig
import com.a2z.studio.model.ToolId
import com.a2z.studio.ui.components.DockTab
import com.a2z.studio.ui.components.FrostedGlassDock
import com.a2z.studio.ui.history.HistoryScreen
import com.a2z.studio.ui.home.HomeScreen
import com.a2z.studio.ui.queue.QueueScreen
import com.a2z.studio.ui.result.ResultScreen
import com.a2z.studio.ui.settings.SettingsScreen
import com.a2z.studio.ui.task.TaskScreen
import com.a2z.studio.ui.tools.AllToolsScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingUris = mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableMaxRefreshRate()
        extractSharedUris(intent)?.takeIf { it.isNotEmpty() }?.let { pendingUris.value = it }

        val container = (application as A2ZApp).container
        setContent {
            val prefs by container.prefs.prefs.collectAsState(initial = UserPrefs())
            LaunchedEffect(prefs.maxParallelJobs) {
                container.concurrency.setUserParallelCap(prefs.maxParallelJobs)
            }

            A2ZStudioTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor,
                reducedMotionOverride = prefs.reducedMotionOverride,
                hapticsEnabled = prefs.hapticsEnabled,
                showTechnicalDetails = prefs.showTechnicalDetails
            ) {
                A2ZRoot(
                    container = container,
                    prefs = prefs,
                    incomingUris = pendingUris.value,
                    onConsumeIncomingUris = { pendingUris.value = emptyList() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enableMaxRefreshRate()
    }

    /**
     * Opt into the highest supported display refresh rate matching the current resolution
     * (e.g., 144Hz, 120Hz, or 90Hz) instead of allowing OEM throttles to lock the app at 60/90Hz.
     */
    private fun enableMaxRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else {
                @Suppress("DEPRECATION") windowManager.defaultDisplay
            } ?: return
            val currentMode = activeDisplay.mode
            val bestMode = activeDisplay.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
                ?: activeDisplay.supportedModes.maxByOrNull { it.refreshRate }
                ?: return

            val lp = window.attributes
            if (lp.preferredDisplayModeId != bestMode.modeId || lp.preferredRefreshRate != bestMode.refreshRate) {
                lp.preferredDisplayModeId = bestMode.modeId
                lp.preferredRefreshRate = bestMode.refreshRate
                window.attributes = lp
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedUris(intent)?.takeIf { it.isNotEmpty() }?.let { pendingUris.value = it }
    }

    private fun extractSharedUris(intent: Intent?): List<Uri>? {
        intent ?: return null
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                uri?.let { listOf(it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION") intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list?.filterNotNull()
            }
            Intent.ACTION_VIEW -> intent.data?.let { listOf(it) }
            else -> null
        }
    }
}

@Composable
private fun A2ZRoot(
    container: AppContainer,
    prefs: UserPrefs,
    incomingUris: List<Uri>,
    onConsumeIncomingUris: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val toastController = remember { AdaptiveToastController() }

    val jobsState by container.jobs.jobs.collectAsState(initial = null)
    val jobs = jobsState.orEmpty()
    val savedPresets by container.jobs.savedPresets.collectAsState(initial = emptyList())
    val deviceStatus by container.concurrency.status.collectAsState()

    var selectedFiles by remember { mutableStateOf<List<InputFileInfo>>(emptyList()) }
    var isInspecting by remember { mutableStateOf(false) }
    var stagedTool by remember { mutableStateOf<ToolId?>(null) }
    var stagedPreset by remember { mutableStateOf<SmartPreset?>(null) }
    var stagedFormat by remember { mutableStateOf<OutputFormat?>(null) }
    var stagedAdvanced by remember { mutableStateOf<AdvancedOptions?>(null) }
    var currentTaskJobId by remember { mutableStateOf<String?>(null) }
    var notifPrompted by remember { mutableStateOf(false) }
    var autoFocusToolsSearch by remember { mutableStateOf(false) }

    // In-app GitHub Releases updater state (strictly opt-in; never auto-phones home)
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var updateDownloadJob by remember { mutableStateOf<Job?>(null) }

    val checkForUpdates: () -> Unit = {
        if (updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading) {
            updateState = UpdateState.Checking
            scope.launch {
                val res = AppUpdater.checkForUpdates()
                updateState = res
                when (res) {
                    is UpdateState.Available -> toastController.show(
                        "Update v${res.info.versionName} available",
                        ToastTone.INFO
                    )
                    is UpdateState.UpToDate -> toastController.show(
                        "You're on the latest version",
                        ToastTone.SUCCESS
                    )
                    is UpdateState.Error -> toastController.show(res.message, ToastTone.ERROR)
                    else -> Unit
                }
            }
        }
    }

    val installReadyUpdate: () -> Unit = {
        val ready = updateState as? UpdateState.ReadyToInstall
        if (ready != null) {
            val started = runCatching { AppUpdater.launchInstaller(context, ready.apkFile) }.getOrDefault(false)
            if (!started) {
                toastController.show(
                    "Allow 'Install unknown apps' once, then tap Install again",
                    ToastTone.WARN
                )
            }
        }
    }

    val startUpdateDownload: () -> Unit = {
        val avail = updateState as? UpdateState.Available
        if (avail != null) {
            updateDownloadJob?.cancel()
            updateState = UpdateState.Downloading(avail.info, 0L, avail.info.assetSizeBytes)
            updateDownloadJob = scope.launch {
                val result = AppUpdater.downloadApk(context, avail.info) { got, total ->
                    updateState = UpdateState.Downloading(avail.info, got, total)
                }
                result.onSuccess { file ->
                    updateState = UpdateState.ReadyToInstall(avail.info, file)
                    toastController.show(
                        "v${avail.info.versionName} downloaded",
                        ToastTone.SUCCESS,
                        actionLabel = "Install",
                        onAction = { installReadyUpdate() }
                    )
                }.onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) {
                        updateState = UpdateState.Available(avail.info)
                        toastController.show("Download cancelled", ToastTone.INFO)
                    } else {
                        updateState = UpdateState.Error(err.message ?: "Download failed.")
                        toastController.show("Download failed", ToastTone.ERROR)
                    }
                }
            }
        }
    }

    val cancelUpdateDownload: () -> Unit = {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun inspectAndOpenTask(uris: List<Uri>, append: Boolean = false, toolOverride: ToolId? = stagedTool) {
        if (uris.isEmpty()) return
        isInspecting = true
        stagedTool = toolOverride
        currentTaskJobId = null
        if (navController.currentDestination?.route != "task") {
            navController.navigate("task") { launchSingleTop = true }
        }
        scope.launch {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            val info = uris.map { FileInspector.inspect(context, it) }
            selectedFiles = if (append) (selectedFiles + info).distinctBy { it.uriString } else info
            isInspecting = false
        }
    }

    /**
     * File-first inspection on Home: keeps the user on Home so the hero smoothly transitions
     * into the context-aware SelectedFilePanel with only relevant actions.
     */
    fun inspectOnHome(uris: List<Uri>) {
        if (uris.isEmpty()) return
        isInspecting = true
        stagedTool = null
        stagedPreset = null
        stagedFormat = null
        stagedAdvanced = null
        currentTaskJobId = null
        if (navController.currentDestination?.route != DockTab.HOME.route) {
            navController.navigate(DockTab.HOME.route) {
                popUpTo(DockTab.HOME.route) { inclusive = false }
                launchSingleTop = true
            }
        }
        scope.launch {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            selectedFiles = uris.map { FileInspector.inspect(context, it) }
            isInspecting = false
        }
    }

    LaunchedEffect(incomingUris) {
        if (incomingUris.isNotEmpty()) {
            onConsumeIncomingUris()
            inspectOnHome(incomingUris)
        }
    }

    val openDocsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val onTask = navController.currentDestination?.route == "task"
            if (onTask) inspectAndOpenTask(uris, append = selectedFiles.isNotEmpty())
            else inspectOnHome(uris)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) {
            val onTask = navController.currentDestination?.route == "task"
            if (onTask) inspectAndOpenTask(uris, append = selectedFiles.isNotEmpty())
            else inspectOnHome(uris)
        }
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: DockTab.HOME.route
    val dockRoutes = remember { DockTab.entries.map { it.route }.toSet() }
    val activeQueueCount = remember(jobs) {
        jobs.count { it.status == com.a2z.studio.model.JobStatus.RUNNING || it.status == com.a2z.studio.model.JobStatus.QUEUED }
    }
    val recentFinished = remember(jobs) {
        jobs.filter {
            it.status == com.a2z.studio.model.JobStatus.COMPLETED ||
                it.status == com.a2z.studio.model.JobStatus.PARTIAL_FAILURE ||
                it.status == com.a2z.studio.model.JobStatus.OUTPUT_LARGER
        }
    }
    val totalSavedBytes = remember(recentFinished) {
        recentFinished
            .filter { it.toolId != ToolId.ARCHIVE_EXTRACT && it.toolId != ToolId.CHECKSUM_HASH && it.toolId != ToolId.ARCHIVE_CREATE }
            .sumOf { (it.totalInputBytes - it.totalOutputBytes).coerceAtLeast(0L) }
    }
    val toolUsageCounts = remember(recentFinished) {
        recentFinished.groupingBy { it.toolId }.eachCount()
    }
    val reducedMotion = com.a2z.studio.designsystem.AdaptiveTheme.reducedMotion
    val canvasColor = com.a2z.studio.designsystem.AdaptiveTheme.colors.canvas
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    // Shared gliding dock pill index owned at root so embedded per-tab docks animate seamlessly!
    val dockGlide = remember { Animatable(0f) }
    LaunchedEffect(currentRoute, reducedMotion) {
        val targetIdx = DockTab.entries.indexOfFirst { it.route == currentRoute }
        if (targetIdx >= 0) {
            if (reducedMotion) dockGlide.snapTo(targetIdx.toFloat())
            else dockGlide.animateTo(targetIdx.toFloat(), spring(dampingRatio = 0.80f, stiffness = 460f))
        }
    }

    // Toast notification when a background job completes while user is on another screen.
    // Guard against null initial Room emission so theme changes/rotation never fire phantom toasts.
    val knownFinishedIds = remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(jobsState, currentRoute) {
        val loadedJobs = jobsState ?: return@LaunchedEffect
        val finishedNow = loadedJobs.filter {
            it.status == com.a2z.studio.model.JobStatus.COMPLETED ||
                it.status == com.a2z.studio.model.JobStatus.OUTPUT_LARGER ||
                it.status == com.a2z.studio.model.JobStatus.PARTIAL_FAILURE ||
                it.status == com.a2z.studio.model.JobStatus.FAILED
        }
        val prev = knownFinishedIds.value
        val curIds = finishedNow.map { it.id }.toSet()
        knownFinishedIds.value = curIds
        if (prev != null && currentRoute != "task" && !currentRoute.startsWith("result/")) {
            val newlyDone = finishedNow.firstOrNull { it.id !in prev }
            if (newlyDone != null) {
                val (msg, tone) = when (newlyDone.status) {
                    com.a2z.studio.model.JobStatus.COMPLETED -> "Done: ${newlyDone.title}" to ToastTone.SUCCESS
                    com.a2z.studio.model.JobStatus.FAILED -> "Couldn't finish ${newlyDone.title}" to ToastTone.ERROR
                    else -> "Review ${newlyDone.title}" to ToastTone.WARN
                }
                toastController.show(
                    text = msg,
                    tone = tone,
                    actionLabel = "View",
                    onAction = { navController.navigate("result/${newlyDone.id}") { launchSingleTop = true } }
                )
            }
        }
    }

    val safePopBack: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }

    val onSelectTab: (DockTab) -> Unit = { tab ->
        if (currentRoute != tab.route) {
            navController.navigate(tab.route) {
                popUpTo(DockTab.HOME.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // Single-layer opaque spring GPU slides: fluid & interruptible at 60/90/120/144Hz
    // with zero alpha snapshot layers or dual-layer jitter.
    val slideSpec = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
        dampingRatio = 0.96f,
        stiffness = 620f
    )
    val pushSlideIn: () -> EnterTransition = {
        if (reducedMotion) EnterTransition.None
        else slideInHorizontally(slideSpec) { it }
    }
    val popSlideOut: () -> ExitTransition = {
        if (reducedMotion) ExitTransition.None
        else slideOutHorizontally(slideSpec) { it }
    }

    CompositionLocalProvider(LocalToastController provides toastController) {
    Box(modifier = Modifier.fillMaxSize().background(canvasColor)) {
        NavHost(
            navController = navController,
            startDestination = DockTab.HOME.route,
            enterTransition = {
                val target = targetState.destination.route
                val source = initialState.destination.route
                if (target in dockRoutes && source in dockRoutes) EnterTransition.None else pushSlideIn()
            },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = {
                val target = targetState.destination.route
                val source = initialState.destination.route
                if (target in dockRoutes && source in dockRoutes) ExitTransition.None else popSlideOut()
            },
            predictivePopEnterTransition = { EnterTransition.None },
            predictivePopExitTransition = { popSlideOut() }
        ) {
            composable(DockTab.HOME.route) {
                Box(modifier = Modifier.fillMaxSize().background(canvasColor)) {
                    HomeScreen(
                        pinnedTools = prefs.pinnedTools,
                        hasCustomPins = prefs.hasCustomPins,
                        usageCounts = toolUsageCounts,
                        recentSearches = prefs.recentSearches,
                        selectedFiles = selectedFiles,
                        isInspecting = isInspecting,
                        recentResults = recentFinished,
                        totalSavedBytes = totalSavedBytes,
                        onPickPhotosVideos = {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        },
                        onPickDocuments = {
                            openDocsLauncher.launch(arrayOf("*/*"))
                        },
                        onPickMultiple = {
                            openDocsLauncher.launch(arrayOf("*/*"))
                        },
                        onClearSelectedFiles = { selectedFiles = emptyList() },
                        onOpenAllTools = {
                            autoFocusToolsSearch = false
                            onSelectTab(DockTab.TOOLS)
                        },
                        onOpenHistory = { onSelectTab(DockTab.HISTORY) },
                        onOpenTool = { tool, format, useSelectedFiles ->
                            stagedTool = tool
                            stagedPreset = null
                            stagedFormat = format
                            stagedAdvanced = null
                            if (!useSelectedFiles) selectedFiles = emptyList()
                            currentTaskJobId = null
                            navController.navigate("task") { launchSingleTop = true }
                        },
                        onOpenResult = { id -> navController.navigate("result/$id") { launchSingleTop = true } },
                        onOpenOutputFile = { item ->
                            val file = java.io.File(item.filePath)
                            if (!file.exists()) {
                                toastController.show("This saved copy is no longer available", ToastTone.WARN)
                            } else {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(item.contentUri), item.mimeType)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(Intent.createChooser(intent, "Open with")) }
                                    .onFailure { toastController.show("No app found to open this file", ToastTone.WARN) }
                            }
                        },
                        onShareOutputFile = { item ->
                            val file = java.io.File(item.filePath)
                            if (!file.exists()) {
                                toastController.show("This saved copy is no longer available", ToastTone.WARN)
                            } else {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = item.mimeType
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(item.contentUri))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(Intent.createChooser(intent, "Share file")) }
                                    .onFailure { toastController.show("Could not open share sheet", ToastTone.WARN) }
                            }
                        },
                        onOpenSettings = { navController.navigate("settings") { launchSingleTop = true } },
                        onSetPinnedSlot = { slot, tool ->
                            scope.launch { container.prefs.setPinnedSlot(slot, tool) }
                            toastController.show("Shortcut updated", ToastTone.SUCCESS)
                        },
                        onSwapPinnedSlots = { a, b -> scope.launch { container.prefs.swapPinnedSlots(a, b) } },
                        onResetPinnedTools = {
                            scope.launch { container.prefs.resetPinnedTools() }
                            toastController.show("Shortcuts reset", ToastTone.INFO)
                        },
                        onRecordSearch = { q -> scope.launch { container.prefs.recordSearch(q) } },
                        onClearRecentSearches = {
                            scope.launch { container.prefs.clearRecentSearches() }
                            toastController.show("Recent searches cleared", ToastTone.INFO)
                        }
                    )
                    FrostedGlassDock(
                        activeRoute = DockTab.HOME.route,
                        activeQueueCount = activeQueueCount,
                        onSelect = onSelectTab,
                        glideIndexProvider = { dockGlide.value },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            composable(DockTab.TOOLS.route) {
                Box(modifier = Modifier.fillMaxSize().background(canvasColor)) {
                    AllToolsScreen(
                        pinnedTools = prefs.pinnedTools,
                        savedPresets = savedPresets,
                        usageCounts = toolUsageCounts,
                        autoFocusSearch = autoFocusToolsSearch,
                        onAutoFocusConsumed = { autoFocusToolsSearch = false },
                        onSelectTool = { tool, format ->
                            stagedTool = tool; stagedPreset = null; stagedFormat = format; stagedAdvanced = null
                            selectedFiles = emptyList()
                            currentTaskJobId = null
                            navController.navigate("task") { launchSingleTop = true }
                        },
                        onApplySavedPreset = { sp ->
                            stagedTool = sp.toolId
                            stagedPreset = sp.preset
                            stagedFormat = sp.outputFormat
                            stagedAdvanced = sp.advanced
                            selectedFiles = emptyList()
                            currentTaskJobId = null
                            navController.navigate("task") { launchSingleTop = true }
                        },
                        onDeletePreset = { id ->
                            scope.launch { container.jobs.deletePreset(id) }
                            toastController.show("Preset removed", ToastTone.INFO)
                        },
                        onTogglePin = { tool ->
                            val wasPinned = tool in prefs.pinnedTools
                            scope.launch { container.prefs.togglePin(tool) }
                            toastController.show(if (wasPinned) "Removed from Home" else "Pinned to Home", ToastTone.SUCCESS)
                        }
                    )
                    FrostedGlassDock(
                        activeRoute = DockTab.TOOLS.route,
                        activeQueueCount = activeQueueCount,
                        onSelect = onSelectTab,
                        glideIndexProvider = { dockGlide.value },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            composable("task") {
                val activeJob = currentTaskJobId?.let { id -> jobs.firstOrNull { it.id == id } }
                val remembered by (stagedTool ?: selectedFiles.firstOrNull()?.let {
                    com.a2z.studio.engine.ToolCatalog.defaultToolFor(it.category, it.detectedExt, selectedFiles.size)
                })?.let { tool ->
                    container.prefs.observeLastChoice(tool)
                }?.collectAsState(initial = null to null) ?: remember { mutableStateOf(null to null) }

                TaskScreen(
                    files = selectedFiles,
                    isInspecting = isInspecting,
                    initialTool = stagedTool,
                    initialPreset = stagedPreset ?: remembered.first ?: prefs.defaultPreset,
                    initialFormat = stagedFormat ?: remembered.second,
                    initialAdvanced = stagedAdvanced,
                    activeJob = activeJob,
                    stripExifDefault = prefs.stripExifDefault,
                    onAddMoreFiles = { openDocsLauncher.launch(arrayOf("*/*")) },
                    onRemoveFile = { uri -> selectedFiles = selectedFiles.filterNot { it.uriString == uri } },
                    onMoveFile = { from, to ->
                        if (from in selectedFiles.indices && to in selectedFiles.indices && from != to) {
                            val mutable = selectedFiles.toMutableList()
                            val item = mutable.removeAt(from)
                            mutable.add(to, item)
                            selectedFiles = mutable
                        }
                    },
                    onStartTask = { config: TaskConfig, password: String? ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPrompted) {
                            notifPrompted = true
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        val est = SizeEstimator.estimate(context, selectedFiles, config)
                        scope.launch {
                            val id = container.jobs.enqueue(
                                uris = selectedFiles.map { it.uriString },
                                names = selectedFiles.map { it.displayName },
                                totalInputBytes = selectedFiles.sumOf { it.sizeBytes },
                                config = config,
                                password = password,
                                engineLabel = est.engineBadge,
                                etaSeconds = est.estimatedSeconds
                            )
                            currentTaskJobId = id
                        }
                    },
                    onSavePreset = { name, config ->
                        scope.launch {
                            container.jobs.savePreset(name, config)
                            toastController.show("Preset saved", ToastTone.SUCCESS)
                        }
                    },
                    onClearCache = {
                        val freed = SafeFileStore.clearStaging(context)
                        toastController.show("Cleared ${Formatters.bytes(freed)}", ToastTone.SUCCESS)
                    },
                    onOpenResult = { id ->
                        currentTaskJobId = null
                        selectedFiles = emptyList()
                        navController.navigate("result/$id") {
                            popUpTo("task") { inclusive = true }
                        }
                    },
                    onOpenQueue = {
                        onSelectTab(DockTab.QUEUE)
                    },
                    onBack = safePopBack
                )
            }

            composable(DockTab.QUEUE.route) {
                Box(modifier = Modifier.fillMaxSize().background(canvasColor)) {
                    QueueScreen(
                        jobs = jobs,
                        deviceStatus = deviceStatus,
                        onCancel = { id ->
                            container.jobs.cancel(id)
                            toastController.show("Job cancelled", ToastTone.INFO)
                        },
                        onRetry = { id ->
                            container.jobs.retry(id)
                            toastController.show("Retrying job\u2026", ToastTone.INFO)
                        },
                        onOpenResult = { id -> navController.navigate("result/$id") { launchSingleTop = true } },
                        onPickFiles = { openDocsLauncher.launch(arrayOf("*/*")) },
                        onClearCompleted = {
                            scope.launch { container.jobs.clearFinished() }
                            toastController.show("Activity cleared", ToastTone.INFO)
                        }
                    )
                    FrostedGlassDock(
                        activeRoute = DockTab.QUEUE.route,
                        activeQueueCount = activeQueueCount,
                        onSelect = onSelectTab,
                        glideIndexProvider = { dockGlide.value },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            composable(
                route = "result/{jobId}",
                arguments = listOf(navArgument("jobId") { type = NavType.StringType })
            ) { entry ->
                val jobId = entry.arguments?.getString("jobId").orEmpty()
                val job = jobs.firstOrNull { it.id == jobId }
                ResultScreen(
                    job = job,
                    onBack = safePopBack,
                    onRetry = { id, pwd -> container.jobs.retry(id, pwd) },
                    onRetryFailed = { id ->
                        scope.launch {
                            container.jobs.retryFailedItems(id)?.let {
                                onSelectTab(DockTab.QUEUE)
                            }
                        }
                    },
                    onDiscardOutput = { id -> scope.launch { container.jobs.discardOutput(id) } },
                    onChainOutput = { item ->
                        stagedTool = null; stagedPreset = null; stagedFormat = null; stagedAdvanced = null
                        inspectAndOpenTask(listOf(Uri.parse(item.contentUri)), append = false, toolOverride = null)
                    },
                    onUpdateOutputs = { id, updated -> scope.launch { container.jobs.updateOutputs(id, updated) } },
                    onProcessAnother = {
                        selectedFiles = emptyList()
                        currentTaskJobId = null
                        navController.navigate(DockTab.HOME.route) {
                            popUpTo(DockTab.HOME.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(DockTab.HISTORY.route) {
                Box(modifier = Modifier.fillMaxSize().background(canvasColor)) {
                    HistoryScreen(
                        jobs = jobs,
                        onOpenResult = { id -> navController.navigate("result/$id") { launchSingleTop = true } },
                        onRetryJob = { id ->
                            container.jobs.retry(id)
                            onSelectTab(DockTab.QUEUE)
                        },
                        onDeleteJob = { id ->
                            scope.launch { container.jobs.deleteHistory(id) }
                            toastController.show("Removed from history", ToastTone.INFO)
                        },
                        onClearAll = {
                            scope.launch { container.jobs.clearFinished() }
                            toastController.show("History cleared", ToastTone.INFO)
                        },
                        onPickFiles = { openDocsLauncher.launch(arrayOf("*/*")) }
                    )
                    FrostedGlassDock(
                        activeRoute = DockTab.HISTORY.route,
                        activeQueueCount = activeQueueCount,
                        onSelect = onSelectTab,
                        glideIndexProvider = { dockGlide.value },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            composable("settings") {
                SettingsScreen(
                    prefs = prefs,
                    deviceStatus = deviceStatus,
                    updateState = updateState,
                    onCheckUpdates = checkForUpdates,
                    onDownloadUpdate = startUpdateDownload,
                    onCancelUpdateDownload = cancelUpdateDownload,
                    onInstallUpdate = installReadyUpdate,
                    onThemeChange = { m -> scope.launch { container.prefs.setThemeMode(m) } },
                    onDynamicColorChange = { v -> scope.launch { container.prefs.setDynamicColor(v) } },
                    onStripExifChange = { v -> scope.launch { container.prefs.setStripExif(v) } },
                    onDefaultPresetChange = { p -> scope.launch { container.prefs.setDefaultPreset(p) } },
                    onMaxParallelChange = { v -> scope.launch { container.prefs.setMaxParallel(v) } },
                    onHapticsChange = { v -> scope.launch { container.prefs.setHaptics(v) } },
                    onReducedMotionChange = { v -> scope.launch { container.prefs.setReducedMotion(v) } },
                    onShowTechnicalChange = { v -> scope.launch { container.prefs.setShowTechnicalDetails(v) } },
                    onResetPreferences = { scope.launch { container.prefs.resetAllPreferences() } },
                    onBack = safePopBack
                )
            }
        }

        // Floating flagship toast notification capsule positioned cleanly above chrome
        AdaptiveToastHost(
            controller = toastController,
            bottomOffset = when {
                currentRoute in dockRoutes -> 112.dp
                currentRoute == "settings" -> 24.dp
                else -> 108.dp
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
    }
}
