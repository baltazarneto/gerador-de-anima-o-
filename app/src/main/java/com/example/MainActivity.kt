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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiAnimationService
import com.example.data.ProjectRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.performGoogleSignOut
import com.example.ui.AuthScreen
import com.example.ui.LibraryScreen
import com.example.ui.PlayerEditorScreen
import com.example.ui.StudioHomeScreen
import com.example.ui.theme.KinoBg
import com.example.ui.theme.KinoCoral
import com.example.ui.theme.KinoCyan
import com.example.ui.theme.KinoFlowTheme
import com.example.ui.theme.KinoSurface
import com.example.ui.theme.KinoTextSecondary
import com.example.viewmodel.KinoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class StudioTab {
    STUDIO, LIBRARY
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Edge-to-edge layout
        enableEdgeToEdge()

        setContent {
            KinoFlowTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = KinoBg) {
                    KinoAppRoot()
                }
            }
        }
    }
}

@Composable
private fun KinoAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedStudioShell(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    currentUserId: String,
    displayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KinoViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KinoViewModel(
                    repository = ProjectRepository(db),
                    aiService = AiAnimationService(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val sceneRefineState by viewModel.sceneRefineState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by rememberSaveable { mutableStateOf(StudioTab.STUDIO) }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Full-bleed player & editor takes over cleanly when a project is open
    val playerProject = activeProject
    if (playerProject != null) {
        PlayerEditorScreen(
            project = playerProject,
            exportState = exportState,
            sceneRefineState = sceneRefineState,
            onBack = { viewModel.closePlayer() },
            onToggleAspectRatio = { ratio -> viewModel.updateProjectMetaAndPersist(aspectRatio = ratio) },
            onSaveScene = { idx, scene -> viewModel.updateSceneAndPersist(idx, scene) },
            onRefineSceneWithAi = { idx, instruction, onDone ->
                viewModel.refineSceneWithAi(idx, instruction, onDone)
            },
            onClearRefineState = { viewModel.clearSceneRefineState() },
            onStartExport = { fps -> viewModel.startExport(context, playerProject, fps) },
            onCancelOrDismissExport = { viewModel.cancelExportOrDismiss() }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Scaffold(
                containerColor = KinoBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(containerColor = KinoSurface) {
                        NavigationRailItem(
                            selected = activeTab == StudioTab.STUDIO,
                            onClick = { activeTab = StudioTab.STUDIO },
                            icon = {
                                Icon(
                                    if (activeTab == StudioTab.STUDIO) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = KinoCyan,
                                selectedTextColor = KinoCyan,
                                indicatorColor = KinoCyan.copy(alpha = 0.16f),
                                unselectedIconColor = KinoTextSecondary,
                                unselectedTextColor = KinoTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_studio")
                        )
                        NavigationRailItem(
                            selected = activeTab == StudioTab.LIBRARY,
                            onClick = { activeTab = StudioTab.LIBRARY },
                            icon = {
                                Icon(
                                    if (activeTab == StudioTab.LIBRARY) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary,
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_library)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = KinoCoral,
                                selectedTextColor = KinoCoral,
                                indicatorColor = KinoCoral.copy(alpha = 0.16f),
                                unselectedIconColor = KinoTextSecondary,
                                unselectedTextColor = KinoTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_library")
                        )
                    }
                    when (activeTab) {
                        StudioTab.STUDIO -> StudioHomeScreen(
                            userDisplayName = displayName,
                            generationState = generationState,
                            onGenerate = { prompt, ratio, style, count ->
                                viewModel.generateAnimation(prompt, ratio, style, count) {}
                            },
                            onClearError = { viewModel.clearGenerationError() },
                            onOpenTemplate = { viewModel.openProject(it) },
                            onSaveTemplate = { viewModel.duplicateTemplateToCloud(it, openImmediately = true) },
                            modifier = Modifier.weight(1f)
                        )
                        StudioTab.LIBRARY -> LibraryScreen(
                            projectsState = projectsState,
                            onOpenProject = { viewModel.openProject(it) },
                            onDeleteProject = { viewModel.deleteProject(it) },
                            onGoToStudio = { activeTab = StudioTab.STUDIO },
                            onSignOut = { performGoogleSignOut(credentialManager, scope) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = KinoBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(containerColor = KinoSurface) {
                        NavigationBarItem(
                            selected = activeTab == StudioTab.STUDIO,
                            onClick = { activeTab = StudioTab.STUDIO },
                            icon = {
                                Icon(
                                    if (activeTab == StudioTab.STUDIO) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = KinoCyan,
                                selectedTextColor = Color.White,
                                indicatorColor = KinoCyan.copy(alpha = 0.18f),
                                unselectedIconColor = KinoTextSecondary,
                                unselectedTextColor = KinoTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_studio")
                        )
                        NavigationBarItem(
                            selected = activeTab == StudioTab.LIBRARY,
                            onClick = { activeTab = StudioTab.LIBRARY },
                            icon = {
                                Icon(
                                    if (activeTab == StudioTab.LIBRARY) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary,
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_library)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = KinoCoral,
                                selectedTextColor = Color.White,
                                indicatorColor = KinoCoral.copy(alpha = 0.18f),
                                unselectedIconColor = KinoTextSecondary,
                                unselectedTextColor = KinoTextSecondary
                            ),
                            modifier = Modifier.testTag("nav_library")
                        )
                    }
                }
            ) { innerPadding ->
                when (activeTab) {
                    StudioTab.STUDIO -> StudioHomeScreen(
                        userDisplayName = displayName,
                        generationState = generationState,
                        onGenerate = { prompt, ratio, style, count ->
                            viewModel.generateAnimation(prompt, ratio, style, count) {}
                        },
                        onClearError = { viewModel.clearGenerationError() },
                        onOpenTemplate = { viewModel.openProject(it) },
                        onSaveTemplate = { viewModel.duplicateTemplateToCloud(it, openImmediately = true) },
                        modifier = Modifier.padding(innerPadding)
                    )
                    StudioTab.LIBRARY -> LibraryScreen(
                        projectsState = projectsState,
                        onOpenProject = { viewModel.openProject(it) },
                        onDeleteProject = { viewModel.deleteProject(it) },
                        onGoToStudio = { activeTab = StudioTab.STUDIO },
                        onSignOut = { performGoogleSignOut(credentialManager, scope) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
