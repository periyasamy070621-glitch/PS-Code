package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.AiAssistantRepository
import com.example.data.CodeStudioRepository
import com.example.data.ExecutionRepository
import com.example.data.LocalIdePreferences
import com.example.data.PreferencesRepository
import com.example.model.CodeProject
import com.example.model.ProjectNode
import com.example.model.UiState
import com.example.ui.components.AiAssistantPanel
import com.example.ui.components.BottomOutputPanel
import com.example.ui.components.CodeEditorPane
import com.example.ui.components.CreateNodeDialog
import com.example.ui.components.ExplorerDrawer
import com.example.ui.components.IdeSettingsDialog
import com.example.ui.components.NewProjectDialog
import com.example.ui.components.RenameNodeDialog
import com.example.ui.components.TopIdeBar
import com.example.ui.components.UserProfileDialog
import com.example.ui.components.VersionHistoryDialog
import com.example.ui.theme.CodeStudioTheme
import com.example.viewmodel.IdeViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun CodeStudioApp(auth: FirebaseAuth? = null) {
    val context = LocalContext.current
    val preferencesRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    val localPrefs by preferencesRepo.preferencesFlow.collectAsState(initial = LocalIdePreferences())
    val resolvedAuth = remember(auth, context) {
        auth ?: if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth else null
    }

    CodeStudioTheme(darkTheme = localPrefs.isDarkTheme) {
        if (resolvedAuth == null) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Firebase Configuration Missing",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "This APK was built without app/google-services.json. Add GOOGLE_SERVICES_JSON to GitHub Secrets (or include app/google-services.json) and rebuild to enable Google Sign-In, Cloud Sync, and Gemini AI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            return@CodeStudioTheme
        }

        val currentUser by resolvedAuth.authStateFlow().collectAsStateWithLifecycle(initialValue = resolvedAuth.currentUser)
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            key(user.uid) {
                val ideViewModel: IdeViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            IdeViewModel(
                                repository = CodeStudioRepository(db),
                                executionRepository = ExecutionRepository(),
                                aiRepository = AiAssistantRepository(),
                                preferencesRepository = PreferencesRepository(app),
                                currentUserId = user.uid
                            )
                        }
                    }
                )
                IdeWorkspaceScreen(
                    viewModel = ideViewModel,
                    userDisplayName = user.displayName ?: "Developer",
                    userEmail = user.email.orEmpty(),
                    userPhotoUrl = user.photoUrl?.toString().orEmpty()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IdeWorkspaceScreen(
    viewModel: IdeViewModel,
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val filesState by viewModel.projectFilesState.collectAsStateWithLifecycle()
    val versionsState by viewModel.versionsState.collectAsStateWithLifecycle()

    val isDark = profile?.preferredTheme?.let { it != "light" } ?: localPrefs.isDarkTheme
    val fontSize = (profile?.editorFontSize?.toInt() ?: localPrefs.editorFontSizeSp).coerceIn(10, 28)
    val sandboxUrl = profile?.sandboxEndpointUrl?.takeIf { it.isNotBlank() } ?: localPrefs.sandboxEndpointUrl

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val files = (filesState as? UiState.Success)?.data.orEmpty()
    val versions = (versionsState as? UiState.Success)?.data.orEmpty()
    val activeProject: CodeProject? = projects.firstOrNull { it.id == state.selectedProjectId }

    val openTabs = remember(state.openTabIds, files) {
        state.openTabIds.mapNotNull { tabId -> files.firstOrNull { it.id == tabId && !it.folder } }
    }
    val activeFile = remember(state.activeFileId, files) {
        files.firstOrNull { it.id == state.activeFileId && !it.folder }
    }
    val activeBuffer = state.activeFileId?.let { state.editorBuffers[it] }

    var showNewProjectDialog by remember { mutableStateOf(false) }
    var createNodeTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // parentId, isFolder
    var renameTarget by remember { mutableStateOf<ProjectNode?>(null) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showAiPanel by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { content ->
                if (!content.isNullOrBlank()) {
                    viewModel.importProjectJson(content)
                }
            }
        }
    }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)

    BackHandler(enabled = drawerState.isOpen || showAiPanel || state.isBottomPanelExpanded) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            showAiPanel -> showAiPanel = false
            state.isBottomPanelExpanded -> viewModel.setBottomPanelExpanded(false)
        }
    }

    CodeStudioTheme(darkTheme = isDark) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 840.dp

            val workspaceContent: @Composable (showExplorerToggle: Boolean) -> Unit = { showExplorerToggle ->
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopIdeBar(
                            activeProject = activeProject,
                            saveStatus = state.saveStatus,
                            isRunning = state.isRunningCode,
                            showExplorerToggle = showExplorerToggle,
                            userPhotoUrl = profile?.photoUrl?.takeIf { it.isNotBlank() } ?: userPhotoUrl,
                            userDisplayName = profile?.displayName ?: userDisplayName,
                            canUndo = !state.undoStacks[state.activeFileId].isNullOrEmpty(),
                            canRedo = !state.redoStacks[state.activeFileId].isNullOrEmpty(),
                            onToggleExplorer = { scope.launch { drawerState.open() } },
                            onRunClick = { viewModel.runActiveProject(files) },
                            onSaveClick = { viewModel.saveAllDirtyFiles() },
                            onUndoClick = { viewModel.undoActiveFile() },
                            onRedoClick = { viewModel.redoActiveFile() },
                            onFindReplaceClick = { viewModel.toggleFindReplace() },
                            onAiClick = { showAiPanel = !showAiPanel },
                            onHistoryClick = { showHistoryDialog = true },
                            onSettingsClick = { showSettingsDialog = true },
                            onProfileClick = { showProfileDialog = true }
                        )
                    },
                    modifier = Modifier.imePadding()
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isExpandedScreen) {
                            ExplorerDrawer(
                                projects = projects,
                                activeProject = activeProject,
                                files = files,
                                activeFileId = state.activeFileId,
                                onSelectProject = { viewModel.selectProject(it) },
                                onSelectCompiler = { lang -> viewModel.openCompilerWorkspace(lang, projects) },
                                onNewProjectClick = { showNewProjectDialog = true },
                                onDeleteProjectClick = { viewModel.deleteProject(it.id) },
                                onOpenFile = { viewModel.openFileTab(it) },
                                onNewFileClick = { parentId -> createNodeTarget = parentId to false },
                                onNewFolderClick = { parentId -> createNodeTarget = parentId to true },
                                onRenameNodeClick = { renameTarget = it },
                                onDeleteNodeClick = { viewModel.deleteNode(it, files) },
                                onOpenHistoryClick = { showHistoryDialog = true },
                                onExportProjectClick = {
                                    activeProject?.let { proj ->
                                        val bundle = viewModel.exportProjectJson(proj, files)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_SUBJECT, "${proj.name}.codestudio.json")
                                            putExtra(Intent.EXTRA_TEXT, bundle)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Export Project Bundle"))
                                    }
                                },
                                onImportProjectClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                                modifier = Modifier.width(260.dp)
                            )
                            VerticalDivider(color = MaterialTheme.colorScheme.outline)
                        }

                        // Central Editor + Bottom Output Column
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            if (projectsState is UiState.Loading) {
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else if (projectsState is UiState.Error) {
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                    ) {
                                        Text(
                                            text = (projectsState as UiState.Error).message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            } else {
                                CodeEditorPane(
                                    openTabs = openTabs,
                                    activeFile = activeFile,
                                    buffer = activeBuffer,
                                    dirtyFileIds = state.dirtyFileIds,
                                    fontSizeSp = fontSize,
                                    showFindReplace = state.showFindReplace,
                                    findQuery = state.findQuery,
                                    replaceQuery = state.replaceQuery,
                                    onSelectTab = { viewModel.openFileTab(it) },
                                    onCloseTab = { viewModel.closeTab(it) },
                                    onCodeChange = { id, value -> viewModel.onCodeChanged(id, value) },
                                    onInsertSnippet = { id, snippet -> viewModel.insertSnippetAtCursor(id, snippet) },
                                    onSelectAutocomplete = { id, sug -> viewModel.replaceAutocompleteToken(id, sug) },
                                    onFormatCode = { viewModel.formatActiveFile(files) },
                                    onFindQueryChange = { viewModel.updateFindQuery(it) },
                                    onReplaceQueryChange = { viewModel.updateReplaceQuery(it) },
                                    onReplaceNext = { viewModel.replaceNextInActiveFile() },
                                    onReplaceAll = { viewModel.replaceAllInActiveFile() },
                                    onCloseFindReplace = { viewModel.toggleFindReplace() },
                                    onOpenExplorer = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            BottomOutputPanel(
                                isExpanded = state.isBottomPanelExpanded,
                                activeTab = state.bottomPanelTab,
                                activeLanguage = activeFile?.resolvedLanguage(),
                                isWebPreviewContext = activeFile?.let {
                                    viewModel.isWebPreviewContext(it.resolvedLanguage(), files)
                                } ?: false,
                                isRunningCode = state.isRunningCode,
                                webPreviewHtml = state.webPreviewHtml,
                                webPreviewNonce = state.webPreviewNonce,
                                pythonRunRequest = state.pythonRunRequest,
                                stdinText = state.stdinText,
                                consoleEntries = state.consoleEntries,
                                requiresSandboxConfig = state.requiresSandboxConfig,
                                onToggleExpanded = { viewModel.setBottomPanelExpanded(!state.isBottomPanelExpanded) },
                                onSelectTab = { viewModel.selectBottomPanelTab(it) },
                                onRefreshPreview = { viewModel.runActiveProject(files) },
                                onClearConsole = { viewModel.clearConsole() },
                                onStdinChange = { viewModel.onStdinChanged(it) },
                                onWebConsoleMessage = { lvl, msg -> viewModel.appendConsole(lvl, msg) },
                                onPythonStatus = { viewModel.onPythonStatus(it) },
                                onPythonStdout = { viewModel.onPythonStdout(it) },
                                onPythonStderr = { viewModel.onPythonStderr(it) },
                                onPythonFinished = { nonce, elapsed -> viewModel.onPythonFinished(nonce, elapsed) },
                                onCancelRun = { viewModel.cancelRunningCode() },
                                onAskAiToFix = {
                                    showAiPanel = true
                                    viewModel.askAiToFixLastError(files)
                                },
                                onOpenSettings = { showSettingsDialog = true }
                            )
                        }

                        // Docked Right AI Pane on wide tablets/foldables
                        if (isExpandedScreen && showAiPanel) {
                            VerticalDivider(color = MaterialTheme.colorScheme.outline)
                            AiAssistantPanel(
                                activeFile = activeFile,
                                messages = state.aiMessages,
                                streamingText = state.aiStreamingText,
                                isBusy = state.isAiBusy,
                                showCloseButton = true,
                                onQuickAction = { viewModel.triggerAiQuickAction(it, files) },
                                onSendPrompt = { viewModel.sendAiPrompt(it, files) },
                                onApplyCode = { viewModel.applyAiCodeToEditor(it) },
                                onClearChat = { viewModel.clearAiChat() },
                                onClose = { showAiPanel = false },
                                modifier = Modifier.width(340.dp)
                            )
                        }
                    }
                }
            }

            if (isExpandedScreen) {
                workspaceContent(false)
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                            ExplorerDrawer(
                                projects = projects,
                                activeProject = activeProject,
                                files = files,
                                activeFileId = state.activeFileId,
                                onSelectProject = {
                                    viewModel.selectProject(it)
                                    scope.launch { drawerState.close() }
                                },
                                onSelectCompiler = { lang ->
                                    viewModel.openCompilerWorkspace(lang, projects)
                                    scope.launch { drawerState.close() }
                                },
                                onNewProjectClick = { showNewProjectDialog = true },
                                onDeleteProjectClick = { viewModel.deleteProject(it.id) },
                                onOpenFile = {
                                    viewModel.openFileTab(it)
                                    scope.launch { drawerState.close() }
                                },
                                onNewFileClick = { parentId -> createNodeTarget = parentId to false },
                                onNewFolderClick = { parentId -> createNodeTarget = parentId to true },
                                onRenameNodeClick = { renameTarget = it },
                                onDeleteNodeClick = { viewModel.deleteNode(it, files) },
                                onOpenHistoryClick = {
                                    scope.launch { drawerState.close() }
                                    showHistoryDialog = true
                                },
                                onExportProjectClick = {
                                    activeProject?.let { proj ->
                                        val bundle = viewModel.exportProjectJson(proj, files)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_SUBJECT, "${proj.name}.codestudio.json")
                                            putExtra(Intent.EXTRA_TEXT, bundle)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Export Project Bundle"))
                                    }
                                },
                                onImportProjectClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }
                            )
                        }
                    }
                ) {
                    workspaceContent(true)
                }

                // Compact-screen Modal Bottom Sheet for Gemini AI Assistant
                if (showAiPanel) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { showAiPanel = false },
                        sheetState = sheetState,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AiAssistantPanel(
                            activeFile = activeFile,
                            messages = state.aiMessages,
                            streamingText = state.aiStreamingText,
                            isBusy = state.isAiBusy,
                            showCloseButton = true,
                            onQuickAction = { viewModel.triggerAiQuickAction(it, files) },
                            onSendPrompt = { viewModel.sendAiPrompt(it, files) },
                            onApplyCode = { viewModel.applyAiCodeToEditor(it) },
                            onClearChat = { viewModel.clearAiChat() },
                            onClose = { showAiPanel = false },
                            modifier = Modifier.fillMaxHeight(0.86f)
                        )
                    }
                }
            }
        }

        // Dialogs
        if (showNewProjectDialog) {
            NewProjectDialog(
                onDismiss = { showNewProjectDialog = false },
                onCreate = { name, desc, lang ->
                    showNewProjectDialog = false
                    viewModel.createProject(name, desc, lang)
                }
            )
        }

        createNodeTarget?.let { (parentId, isFolder) ->
            CreateNodeDialog(
                isFolder = isFolder,
                onDismiss = { createNodeTarget = null },
                onCreate = { nodeName ->
                    createNodeTarget = null
                    viewModel.createFileOrFolder(parentId, nodeName, isFolder)
                }
            )
        }

        renameTarget?.let { node ->
            RenameNodeDialog(
                node = node,
                onDismiss = { renameTarget = null },
                onRename = { newName ->
                    renameTarget = null
                    viewModel.renameNode(node, newName)
                }
            )
        }

        if (showHistoryDialog) {
            VersionHistoryDialog(
                versions = versions,
                onDismiss = { showHistoryDialog = false },
                onCreateSnapshot = { label, summary -> viewModel.saveVersionSnapshot(label, summary, files) },
                onRestoreVersion = { ver ->
                    showHistoryDialog = false
                    viewModel.restoreVersion(ver)
                }
            )
        }

        if (showSettingsDialog) {
            IdeSettingsDialog(
                isDarkTheme = isDark,
                fontSizeSp = fontSize,
                sandboxEndpointUrl = sandboxUrl,
                onDismiss = { showSettingsDialog = false },
                onSaveSettings = { darkChoice, sizeChoice, urlChoice ->
                    showSettingsDialog = false
                    viewModel.updatePreferences(darkChoice, sizeChoice, urlChoice)
                }
            )
        }

        if (showProfileDialog) {
            UserProfileDialog(
                profile = profile,
                fallbackName = userDisplayName,
                fallbackEmail = userEmail,
                fallbackPhotoUrl = userPhotoUrl,
                onDismiss = { showProfileDialog = false },
                onSignOut = {
                    showProfileDialog = false
                    signOut(credentialManager, scope)
                }
            )
        }
    }
}
