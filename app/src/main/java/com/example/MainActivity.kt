package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.configureAppCheck
import com.example.data.ProjectStatus
import com.example.ui.StudioViewModel
import com.example.ui.navigation.StudioRoutes
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImportScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.RankedClipsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.signOutFromStudio
import com.example.ui.theme.ClipForgeTheme
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurpleContainer
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            ClipForgeTheme {
                ClipForgeAuthGate()
            }
        }
    }
}

@Composable
private fun ClipForgeAuthGate() {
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

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            ClipForgeApp(
                userId = user.uid,
                userEmail = user.email,
                viewModel = viewModel(key = user.uid)
            )
        }
    }
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val bottomTabs = listOf(
    BottomTab(StudioRoutes.HOME, "Studio", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomTab(StudioRoutes.IMPORT, "Import", Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_import"),
    BottomTab(StudioRoutes.HISTORY, "History", Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    BottomTab(StudioRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun ClipForgeApp(
    userId: String,
    userEmail: String?,
    viewModel: StudioViewModel = viewModel(key = userId)
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val projects by viewModel.allProjects.collectAsStateWithLifecycle()
    val allClips by viewModel.allClips.collectAsStateWithLifecycle()
    val cloudProjectCount by viewModel.cloudProjectCount.collectAsStateWithLifecycle()
    val cloudClipCount by viewModel.cloudClipCount.collectAsStateWithLifecycle()
    val isSyncingCloud by viewModel.isSyncingCloud.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val selectedClipFilter by viewModel.selectedClipFilter.collectAsStateWithLifecycle()
    val isRegeneratingHook by viewModel.isRegeneratingHook.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = StudioBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = StudioSurface,
                    tonalElevation = 0.dp,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(StudioRoutes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ElectricBlue,
                                selectedTextColor = TextPrimary,
                                indicatorColor = ElectricPurpleContainer,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            ),
                            modifier = Modifier.testTag(tab.tag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = StudioRoutes.HOME
            ) {
                composable(StudioRoutes.HOME) {
                    HomeScreen(
                        projects = projects,
                        allClips = allClips,
                        onImportVideo = { navController.navigate(StudioRoutes.IMPORT) },
                        onPasteYouTube = { navController.navigate(StudioRoutes.IMPORT) },
                        onOpenProject = { projectId ->
                            val project = projects.firstOrNull { it.id == projectId }
                            if (project?.status == ProjectStatus.COMPLETED.name && project.clipCount > 0) {
                                navController.navigate(StudioRoutes.rankedClips(projectId))
                            } else {
                                navController.navigate(StudioRoutes.analysis(projectId))
                            }
                        },
                        onPreviewClip = { clipId ->
                            navController.navigate(StudioRoutes.preview(clipId))
                        },
                        onOpenHistory = {
                            navController.navigate(StudioRoutes.HISTORY) {
                                popUpTo(StudioRoutes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }

                composable(StudioRoutes.IMPORT) {
                    ImportScreen(
                        importState = importState,
                        preferences = preferences,
                        onPickLocalVideo = viewModel::inspectLocalVideo,
                        onFetchYouTubeUrl = viewModel::inspectYouTubeUrl,
                        onResetImport = viewModel::resetImportState,
                        onStartAnalysis = { meta, duration, hookStyle, hookMode, transcript ->
                            viewModel.createProjectAndAnalyze(
                                meta = meta,
                                targetDurationSec = duration,
                                hookStyle = hookStyle,
                                hookMode = hookMode,
                                transcriptInput = transcript,
                                onProjectCreated = { newProjectId ->
                                    navController.navigate(StudioRoutes.analysis(newProjectId))
                                }
                            )
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = StudioRoutes.ANALYSIS,
                    arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                ) { entry ->
                    val projectId = entry.arguments?.getLong("projectId") ?: -1L
                    val project by viewModel.observeProject(projectId).collectAsStateWithLifecycle(null)
                    AnalysisScreen(
                        projectId = projectId,
                        project = project,
                        analysisState = analysisState,
                        onRetry = { id -> viewModel.startAnalysis(id) },
                        onOpenRankedClips = { id ->
                            viewModel.resetAnalysisState()
                            navController.navigate(StudioRoutes.rankedClips(id)) {
                                popUpTo(StudioRoutes.HOME)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = StudioRoutes.RANKED_CLIPS,
                    arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                ) { entry ->
                    val projectId = entry.arguments?.getLong("projectId") ?: -1L
                    val project by viewModel.observeProject(projectId).collectAsStateWithLifecycle(null)
                    val clips by viewModel.observeClipsForProject(projectId).collectAsStateWithLifecycle(emptyList())
                    RankedClipsScreen(
                        project = project,
                        clips = clips,
                        selectedFilter = selectedClipFilter,
                        onSelectFilter = viewModel::setClipFilter,
                        onPreviewClip = { clipId -> navController.navigate(StudioRoutes.preview(clipId)) },
                        onEditClip = { clipId -> navController.navigate(StudioRoutes.editor(clipId)) },
                        onExportClip = { clipId -> navController.navigate(StudioRoutes.export(projectId, clipId)) },
                        onExportAll = { navController.navigate(StudioRoutes.export(projectId)) },
                        onRenameClip = viewModel::renameClip,
                        onDeleteClip = viewModel::deleteClip,
                        onReanalyze = {
                            viewModel.startAnalysis(projectId)
                            navController.navigate(StudioRoutes.analysis(projectId))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = StudioRoutes.PREVIEW,
                    arguments = listOf(navArgument("clipId") { type = NavType.LongType })
                ) { entry ->
                    val clipId = entry.arguments?.getLong("clipId") ?: -1L
                    val clip by viewModel.observeClip(clipId).collectAsStateWithLifecycle(null)
                    val project = projects.firstOrNull { it.id == clip?.projectId }
                    PreviewScreen(
                        clip = clip,
                        project = project,
                        onEdit = { id -> navController.navigate(StudioRoutes.editor(id)) },
                        onExport = { projId, cId -> navController.navigate(StudioRoutes.export(projId, cId)) },
                        onAttachLocalVideo = viewModel::attachLocalVideoToProject,
                        onUpdateHookMode = { target, mode ->
                            viewModel.updateClip(target.copy(hookMode = mode.name))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = StudioRoutes.EDITOR,
                    arguments = listOf(navArgument("clipId") { type = NavType.LongType })
                ) { entry ->
                    val clipId = entry.arguments?.getLong("clipId") ?: -1L
                    val clip by viewModel.observeClip(clipId).collectAsStateWithLifecycle(null)
                    val project = projects.firstOrNull { it.id == clip?.projectId }
                    EditorScreen(
                        clip = clip,
                        project = project,
                        isRegeneratingHook = isRegeneratingHook,
                        onSaveClip = viewModel::updateClip,
                        onRegenerateHook = viewModel::regenerateHook,
                        onPreviewClip = { id -> navController.navigate(StudioRoutes.preview(id)) },
                        onExportClip = { projId, cId -> navController.navigate(StudioRoutes.export(projId, cId)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = StudioRoutes.EXPORT,
                    arguments = listOf(
                        navArgument("projectId") { type = NavType.LongType },
                        navArgument("clipId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val projectId = entry.arguments?.getLong("projectId") ?: -1L
                    val clipId = entry.arguments?.getLong("clipId") ?: -1L
                    val project by viewModel.observeProject(projectId).collectAsStateWithLifecycle(null)
                    val clips by viewModel.observeClipsForProject(projectId).collectAsStateWithLifecycle(emptyList())
                    ExportScreen(
                        project = project,
                        clips = clips,
                        focusClipId = clipId,
                        exportState = exportState,
                        onExportSingle = viewModel::exportSingleClip,
                        onExportAll = viewModel::exportAllClips,
                        onAttachLocalVideo = viewModel::attachLocalVideoToProject,
                        onUpdateClipAspect = { clip, aspect ->
                            viewModel.updateClip(clip.copy(aspectRatio = aspect.name))
                        },
                        onBuildShareIntent = viewModel::buildShareIntent,
                        onDeleteClip = viewModel::deleteClip,
                        onResetExport = viewModel::resetExportState,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(StudioRoutes.HISTORY) {
                    HistoryScreen(
                        projects = projects,
                        onOpenProject = { projectId ->
                            val project = projects.firstOrNull { it.id == projectId }
                            if (project?.status == ProjectStatus.COMPLETED.name && project.clipCount > 0) {
                                navController.navigate(StudioRoutes.rankedClips(projectId))
                            } else {
                                navController.navigate(StudioRoutes.analysis(projectId))
                            }
                        },
                        onRenameProject = viewModel::renameProject,
                        onDeleteProject = viewModel::deleteProject
                    )
                }

                composable(StudioRoutes.SETTINGS) {
                    SettingsScreen(
                        preferences = preferences,
                        userEmail = userEmail,
                        cloudProjectCount = cloudProjectCount,
                        cloudClipCount = cloudClipCount,
                        isSyncingCloud = isSyncingCloud,
                        onSyncNow = viewModel::syncAllToCloud,
                        onSignOut = {
                            signOutFromStudio(context = context, scope = scope)
                        },
                        onUpdatePreferences = viewModel::updatePreferences,
                        onClearAllHistory = viewModel::clearAllHistory
                    )
                }
            }
        }
    }
}
