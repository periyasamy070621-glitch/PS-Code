package com.example.viewmodel

import android.util.Log
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAssistantRepository
import com.example.data.CodeStudioRepository
import com.example.data.ExecutionRepository
import com.example.data.PreferencesRepository
import com.example.editor.SyntaxHighlighter
import com.example.model.AiChatMessage
import com.example.model.AiQuickAction
import com.example.model.AiRole
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.ConsoleEntry
import com.example.model.ConsoleLevel
import com.example.model.ProjectNode
import com.example.model.ProjectVersion
import com.example.model.PythonRunRequest
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val VM_TAG = "IdeViewModel"

enum class BottomPanelTab {
    PREVIEW,
    CONSOLE
}

enum class SaveStatus {
    SAVED,
    SAVING,
    UNSAVED,
    ERROR
}

data class IdeWorkspaceState(
    val selectedProjectId: String? = null,
    val openTabIds: List<String> = emptyList(),
    val activeFileId: String? = null,
    val editorBuffers: Map<String, TextFieldValue> = emptyMap(),
    val dirtyFileIds: Set<String> = emptySet(),
    val undoStacks: Map<String, List<String>> = emptyMap(),
    val redoStacks: Map<String, List<String>> = emptyMap(),
    val saveStatus: SaveStatus = SaveStatus.SAVED,
    val statusBanner: String? = null,
    val showFindReplace: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val isBottomPanelExpanded: Boolean = false,
    val bottomPanelTab: BottomPanelTab = BottomPanelTab.PREVIEW,
    val isRunningCode: Boolean = false,
    val webPreviewHtml: String? = null,
    val webPreviewNonce: Int = 0,
    val pythonRunRequest: PythonRunRequest? = null,
    val stdinText: String = "",
    val consoleEntries: List<ConsoleEntry> = emptyList(),
    val requiresSandboxConfig: Boolean = false,
    val aiMessages: List<AiChatMessage> = emptyList(),
    val aiStreamingText: String? = null,
    val isAiBusy: Boolean = false
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class IdeViewModel(
    private val repository: CodeStudioRepository,
    private val executionRepository: ExecutionRepository,
    private val aiRepository: AiAssistantRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _state = MutableStateFlow(IdeWorkspaceState())
    val state: StateFlow<IdeWorkspaceState> = _state.asStateFlow()

    val localPrefs = preferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = com.example.data.LocalIdePreferences()
    )

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            Log.w(VM_TAG, "Profile stream error", fsErr ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val projectsState: StateFlow<UiState<List<CodeProject>>> = repository.observeProjects(currentUserId)
        .map<List<CodeProject>, UiState<List<CodeProject>>> { projects ->
            ensureSelectedProject(projects)
            UiState.Success(projects)
        }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(VM_TAG, "Error observing projects", root)
            emit(UiState.Error(root.message ?: "Failed to load projects"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val selectedProjectFlow = _state.map { it.selectedProjectId }

    val projectFilesState: StateFlow<UiState<List<ProjectNode>>> = selectedProjectFlow
        .flatMapLatest { projectId ->
            if (projectId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeProjectFiles(currentUserId, projectId)
                    .map<List<ProjectNode>, UiState<List<ProjectNode>>> { nodes ->
                        syncIncomingFiles(nodes)
                        UiState.Success(nodes)
                    }
                    .catch { error ->
                        val fsErr = unwrapFirestoreError(error)
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(VM_TAG, "Error observing files", root)
                        emit(UiState.Error(root.message ?: "Failed to load files"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val versionsState: StateFlow<UiState<List<ProjectVersion>>> = selectedProjectFlow
        .flatMapLatest { projectId ->
            if (projectId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeVersions(currentUserId, projectId)
                    .map<List<ProjectVersion>, UiState<List<ProjectVersion>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = unwrapFirestoreError(error)
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(VM_TAG, "Error observing versions", root)
                        emit(UiState.Error(root.message ?: "Failed to load version history"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private var autoSaveJob: Job? = null
    private var aiJob: Job? = null

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                val result = repository.ensureUserProfileAndStarterProjects(user)
                if (result.isFailure) {
                    _state.update {
                        it.copy(statusBanner = result.exceptionOrNull()?.message ?: "Profile sync failed")
                    }
                }
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun ensureSelectedProject(projects: List<CodeProject>) {
        val currentId = _state.value.selectedProjectId
        if (currentId == null || projects.none { it.id == currentId }) {
            val next = projects.firstOrNull()?.id
            if (next != currentId) {
                _state.update {
                    it.copy(
                        selectedProjectId = next,
                        openTabIds = emptyList(),
                        activeFileId = null,
                        editorBuffers = emptyMap(),
                        dirtyFileIds = emptySet(),
                        webPreviewHtml = null
                    )
                }
            }
        }
    }

    private fun syncIncomingFiles(nodes: List<ProjectNode>) {
        _state.update { current ->
            val validFileIds = nodes.filter { !it.folder }.map { it.id }.toSet()
            val updatedBuffers = current.editorBuffers.toMutableMap()
            nodes.filter { !it.folder }.forEach { node ->
                if (node.id !in current.dirtyFileIds) {
                    val existing = updatedBuffers[node.id]
                    if (existing == null || existing.text != node.content) {
                        updatedBuffers[node.id] = TextFieldValue(
                            text = node.content,
                            selection = existing?.selection ?: TextRange(0)
                        )
                    }
                }
            }
            val cleanedTabs = current.openTabIds.filter { it in validFileIds }.toMutableList()
            var nextActive = current.activeFileId?.takeIf { it in validFileIds }
            if (cleanedTabs.isEmpty() && validFileIds.isNotEmpty()) {
                val starter = nodes.firstOrNull { !it.folder && it.name.equals("index.html", true) }
                    ?: nodes.firstOrNull { !it.folder && it.name.equals("App.jsx", true) }
                    ?: nodes.firstOrNull { !it.folder }
                if (starter != null) {
                    cleanedTabs.add(starter.id)
                    nextActive = starter.id
                }
            } else if (nextActive == null) {
                nextActive = cleanedTabs.firstOrNull()
            }
            current.copy(
                openTabIds = cleanedTabs,
                activeFileId = nextActive,
                editorBuffers = updatedBuffers
            )
        }
    }

    fun selectProject(projectId: String) {
        if (_state.value.selectedProjectId == projectId) return
        autoSaveJob?.cancel()
        _state.update {
            it.copy(
                selectedProjectId = projectId,
                openTabIds = emptyList(),
                activeFileId = null,
                editorBuffers = emptyMap(),
                dirtyFileIds = emptySet(),
                undoStacks = emptyMap(),
                redoStacks = emptyMap(),
                webPreviewHtml = null,
                consoleEntries = emptyList(),
                saveStatus = SaveStatus.SAVED
            )
        }
    }

    fun openCompilerWorkspace(language: CodeLanguage, projects: List<CodeProject>) {
        val exactTitleMatch = projects.firstOrNull {
            it.name.equals(language.compilerTitle, ignoreCase = true)
        }
        val languageMatch = projects.firstOrNull {
            it.primaryLanguage.equals(language.name, ignoreCase = true)
        }
        val target = exactTitleMatch ?: languageMatch
        if (target != null) {
            selectProject(target.id)
            _state.update { it.copy(statusBanner = "Opened ${language.compilerTitle}") }
        } else {
            createProject(
                name = language.compilerTitle,
                description = "${language.displayName} workspace",
                language = language
            )
        }
    }

    fun openFileTab(fileId: String) {
        _state.update { current ->
            val tabs = if (fileId in current.openTabIds) current.openTabIds else current.openTabIds + fileId
            current.copy(openTabIds = tabs, activeFileId = fileId)
        }
    }

    fun closeTab(fileId: String) {
        _state.update { current ->
            val newTabs = current.openTabIds.filterNot { it == fileId }
            val newActive = if (current.activeFileId == fileId) newTabs.lastOrNull() else current.activeFileId
            current.copy(openTabIds = newTabs, activeFileId = newActive)
        }
    }

    fun onCodeChanged(fileId: String, incoming: TextFieldValue, autoIndent: Boolean = true) {
        val currentState = _state.value
        val previous = currentState.editorBuffers[fileId] ?: TextFieldValue("")

        var finalValue = incoming
        if (autoIndent && incoming.text != previous.text) {
            val indented = SyntaxHighlighter.applyAutoIndentOnNewline(
                previous.text,
                incoming.text,
                incoming.selection.start
            )
            if (indented != null) {
                finalValue = TextFieldValue(indented.first, TextRange(indented.second))
            }
        }

        val textChanged = finalValue.text != previous.text
        _state.update { state ->
            val undo = if (textChanged) {
                (state.undoStacks[fileId].orEmpty() + previous.text).takeLast(40)
            } else {
                state.undoStacks[fileId].orEmpty()
            }
            val redo = if (textChanged) emptyList() else state.redoStacks[fileId].orEmpty()
            state.copy(
                editorBuffers = state.editorBuffers + (fileId to finalValue),
                dirtyFileIds = if (textChanged) state.dirtyFileIds + fileId else state.dirtyFileIds,
                undoStacks = state.undoStacks + (fileId to undo),
                redoStacks = state.redoStacks + (fileId to redo),
                saveStatus = if (textChanged) SaveStatus.UNSAVED else state.saveStatus
            )
        }

        if (textChanged) {
            scheduleAutoSave(fileId, finalValue.text)
        }
    }

    fun insertSnippetAtCursor(fileId: String, snippet: String) {
        val current = _state.value.editorBuffers[fileId] ?: TextFieldValue("")
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        val newText = buildString {
            append(current.text.substring(0, start))
            append(snippet)
            append(current.text.substring(end))
        }
        val newCursor = start + snippet.length
        onCodeChanged(fileId, TextFieldValue(newText, TextRange(newCursor)), autoIndent = false)
    }

    fun replaceAutocompleteToken(fileId: String, suggestion: String) {
        val current = _state.value.editorBuffers[fileId] ?: return
        val cursor = current.selection.start.coerceIn(0, current.text.length)
        val prefixStart = (cursor - 1 downTo 0)
            .takeWhile { idx ->
                val c = current.text[idx]
                c.isLetterOrDigit() || c == '_' || c == '<' || c == '#' || c == '@'
            }
            .lastOrNull() ?: cursor
        val updated = buildString {
            append(current.text.substring(0, prefixStart))
            append(suggestion)
            append(current.text.substring(cursor))
        }
        val nextCursor = prefixStart + suggestion.length
        onCodeChanged(fileId, TextFieldValue(updated, TextRange(nextCursor)), autoIndent = false)
    }

    fun undoActiveFile() {
        val fileId = _state.value.activeFileId ?: return
        val undoStack = _state.value.undoStacks[fileId].orEmpty()
        if (undoStack.isEmpty()) return
        val currentText = _state.value.editorBuffers[fileId]?.text.orEmpty()
        val restored = undoStack.last()
        _state.update { state ->
            state.copy(
                editorBuffers = state.editorBuffers + (fileId to TextFieldValue(restored, TextRange(restored.length))),
                undoStacks = state.undoStacks + (fileId to undoStack.dropLast(1)),
                redoStacks = state.redoStacks + (fileId to (state.redoStacks[fileId].orEmpty() + currentText).takeLast(40)),
                dirtyFileIds = state.dirtyFileIds + fileId,
                saveStatus = SaveStatus.UNSAVED
            )
        }
        scheduleAutoSave(fileId, restored)
    }

    fun redoActiveFile() {
        val fileId = _state.value.activeFileId ?: return
        val redoStack = _state.value.redoStacks[fileId].orEmpty()
        if (redoStack.isEmpty()) return
        val currentText = _state.value.editorBuffers[fileId]?.text.orEmpty()
        val restored = redoStack.last()
        _state.update { state ->
            state.copy(
                editorBuffers = state.editorBuffers + (fileId to TextFieldValue(restored, TextRange(restored.length))),
                redoStacks = state.redoStacks + (fileId to redoStack.dropLast(1)),
                undoStacks = state.undoStacks + (fileId to (state.undoStacks[fileId].orEmpty() + currentText).takeLast(40)),
                dirtyFileIds = state.dirtyFileIds + fileId,
                saveStatus = SaveStatus.UNSAVED
            )
        }
        scheduleAutoSave(fileId, restored)
    }

    fun formatActiveFile(files: List<ProjectNode>) {
        val fileId = _state.value.activeFileId ?: return
        val node = files.firstOrNull { it.id == fileId } ?: return
        val current = _state.value.editorBuffers[fileId] ?: return
        val formatted = SyntaxHighlighter.formatCode(current.text, node.resolvedLanguage())
        if (formatted != current.text) {
            onCodeChanged(fileId, TextFieldValue(formatted, TextRange(formatted.length)), autoIndent = false)
            _state.update { it.copy(statusBanner = "Formatted ${node.name}") }
        }
    }

    private fun scheduleAutoSave(fileId: String, content: String) {
        val projectId = _state.value.selectedProjectId ?: return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1400L)
            persistFileContent(projectId, fileId, content)
        }
    }

    fun saveAllDirtyFiles() {
        val projectId = _state.value.selectedProjectId ?: return
        val dirtyIds = _state.value.dirtyFileIds.toList()
        if (dirtyIds.isEmpty()) {
            _state.update { it.copy(statusBanner = "All changes synced to cloud.") }
            return
        }
        viewModelScope.launch {
            dirtyIds.forEach { fileId ->
                val text = _state.value.editorBuffers[fileId]?.text ?: return@forEach
                persistFileContent(projectId, fileId, text)
            }
        }
    }

    private suspend fun persistFileContent(projectId: String, fileId: String, content: String) {
        _state.update { it.copy(saveStatus = SaveStatus.SAVING) }
        val result = repository.updateFileContent(currentUserId, projectId, fileId, content)
        _state.update { state ->
            if (result.isSuccess) {
                state.copy(
                    dirtyFileIds = state.dirtyFileIds - fileId,
                    saveStatus = if ((state.dirtyFileIds - fileId).isEmpty()) SaveStatus.SAVED else SaveStatus.UNSAVED
                )
            } else {
                state.copy(
                    saveStatus = SaveStatus.ERROR,
                    statusBanner = result.exceptionOrNull()?.localizedMessage ?: "Cloud save failed"
                )
            }
        }
    }

    fun toggleFindReplace() {
        _state.update { it.copy(showFindReplace = !it.showFindReplace) }
    }

    fun updateFindQuery(query: String) {
        _state.update { it.copy(findQuery = query) }
    }

    fun updateReplaceQuery(query: String) {
        _state.update { it.copy(replaceQuery = query) }
    }

    fun replaceNextInActiveFile() {
        val fileId = _state.value.activeFileId ?: return
        val find = _state.value.findQuery
        if (find.isEmpty()) return
        val current = _state.value.editorBuffers[fileId] ?: return
        val start = current.selection.end.coerceIn(0, current.text.length)
        val matchIdx = current.text.indexOf(find, startIndex = start, ignoreCase = false)
            .let { if (it == -1) current.text.indexOf(find, startIndex = 0, ignoreCase = false) else it }
        if (matchIdx == -1) {
            _state.update { it.copy(statusBanner = "No matches for '$find'") }
            return
        }
        val replace = _state.value.replaceQuery
        val updated = current.text.replaceRange(matchIdx, matchIdx + find.length, replace)
        onCodeChanged(fileId, TextFieldValue(updated, TextRange(matchIdx + replace.length)), autoIndent = false)
    }

    fun replaceAllInActiveFile() {
        val fileId = _state.value.activeFileId ?: return
        val find = _state.value.findQuery
        if (find.isEmpty()) return
        val current = _state.value.editorBuffers[fileId] ?: return
        val count = Regex.escape(find).toRegex().findAll(current.text).count()
        if (count == 0) {
            _state.update { it.copy(statusBanner = "No matches found.") }
            return
        }
        val updated = current.text.replace(find, _state.value.replaceQuery)
        onCodeChanged(fileId, TextFieldValue(updated, TextRange(0)), autoIndent = false)
        _state.update { it.copy(statusBanner = "Replaced $count occurrence(s).") }
    }

    fun onStdinChanged(text: String) {
        _state.update { it.copy(stdinText = text) }
    }

    fun runActiveProject(nodes: List<ProjectNode>) {
        val effectiveNodes = nodes.map { node ->
            val buffered = _state.value.editorBuffers[node.id]?.text
            if (buffered != null && !node.folder) node.copy(content = buffered) else node
        }
        val activeFile = effectiveNodes.firstOrNull { it.id == _state.value.activeFileId && !it.folder }
            ?: effectiveNodes.firstOrNull { !it.folder }
            ?: run {
                _state.update { it.copy(statusBanner = "Create a file first before running.") }
                return
            }

        val lang = activeFile.resolvedLanguage()
        val endpointUrl = userProfile.value?.sandboxEndpointUrl?.takeIf { it.isNotBlank() }
            ?: localPrefs.value.sandboxEndpointUrl

        if (lang == CodeLanguage.PYTHON && endpointUrl.isBlank()) {
            val nextNonce = (_state.value.pythonRunRequest?.nonce ?: 0) + 1
            _state.update {
                it.copy(
                    isRunningCode = true,
                    isBottomPanelExpanded = true,
                    bottomPanelTab = BottomPanelTab.CONSOLE,
                    requiresSandboxConfig = false,
                    pythonRunRequest = PythonRunRequest(
                        nonce = nextNonce,
                        fileName = activeFile.name,
                        code = activeFile.content
                    )
                )
            }
            appendConsole(ConsoleLevel.INFO, "Running ${activeFile.name} (Python 3)...")
            return
        }

        val useWebPreview = isWebPreviewContext(lang, effectiveNodes)
        _state.update {
            it.copy(
                isRunningCode = true,
                isBottomPanelExpanded = true,
                bottomPanelTab = if (useWebPreview) BottomPanelTab.PREVIEW else BottomPanelTab.CONSOLE,
                requiresSandboxConfig = false
            )
        }
        appendConsole(ConsoleLevel.INFO, "Running ${activeFile.name} (${lang.displayName})...")

        val stdinSnapshot = _state.value.stdinText
        viewModelScope.launch {
            val result = executionRepository.executeCode(lang, activeFile, effectiveNodes, endpointUrl, stdinSnapshot)
            _state.update { state ->
                state.copy(
                    isRunningCode = false,
                    webPreviewHtml = result.htmlDocument ?: state.webPreviewHtml,
                    webPreviewNonce = if (result.htmlDocument != null) state.webPreviewNonce + 1 else state.webPreviewNonce,
                    requiresSandboxConfig = result.requiresSandboxConfig
                )
            }
            if (result.stdout.isNotBlank()) {
                appendConsole(ConsoleLevel.STDOUT, result.stdout.trimEnd())
            }
            if (result.stderr.isNotBlank()) {
                appendConsole(ConsoleLevel.ERROR, result.stderr.trimEnd())
            }
            appendConsole(ConsoleLevel.INFO, "Finished in ${result.executionTimeMs} ms.")
        }
    }

    fun onPythonStatus(message: String) {
        if (message.isNotBlank()) {
            appendConsole(ConsoleLevel.INFO, message)
        }
    }

    fun onPythonStdout(text: String) {
        appendConsole(ConsoleLevel.STDOUT, text)
    }

    fun onPythonStderr(text: String) {
        if (text.isNotBlank()) {
            appendConsole(ConsoleLevel.ERROR, text)
        }
    }

    fun onPythonFinished(nonce: Int, elapsedMs: Long) {
        val currentNonce = _state.value.pythonRunRequest?.nonce
        if (currentNonce != null && nonce != currentNonce) return
        _state.update { it.copy(isRunningCode = false) }
        appendConsole(ConsoleLevel.INFO, "Finished in $elapsedMs ms.")
    }

    fun cancelRunningCode() {
        _state.update { it.copy(isRunningCode = false) }
    }

    fun appendConsole(level: ConsoleLevel, message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = ConsoleEntry(
            id = UUID.randomUUID().toString(),
            timestampLabel = time,
            level = level,
            message = message
        )
        _state.update { state ->
            state.copy(consoleEntries = (state.consoleEntries + entry).takeLast(200))
        }
    }

    fun clearConsole() {
        _state.update { it.copy(consoleEntries = emptyList()) }
    }

    fun setBottomPanelExpanded(expanded: Boolean) {
        _state.update { it.copy(isBottomPanelExpanded = expanded) }
    }

    fun selectBottomPanelTab(tab: BottomPanelTab) {
        _state.update { it.copy(bottomPanelTab = tab, isBottomPanelExpanded = true) }
    }

    fun createProject(name: String, description: String, language: CodeLanguage) {
        viewModelScope.launch {
            val result = repository.createProject(currentUserId, name, description, language)
            result.onSuccess { newId ->
                selectProject(newId)
                _state.update { it.copy(statusBanner = "Created project '$name'") }
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Could not create project") }
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val result = repository.deleteProject(currentUserId, projectId)
            result.onSuccess {
                _state.update { it.copy(statusBanner = "Project deleted") }
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Delete failed") }
            }
        }
    }

    fun isWebPreviewContext(lang: CodeLanguage, nodes: List<ProjectNode>): Boolean {
        return when (lang) {
            CodeLanguage.HTML, CodeLanguage.CSS, CodeLanguage.REACT -> true
            CodeLanguage.JAVASCRIPT -> nodes.any {
                !it.folder && (it.resolvedLanguage() == CodeLanguage.HTML || it.resolvedLanguage() == CodeLanguage.REACT)
            }
            else -> false
        }
    }

    fun createFileOrFolder(parentId: String, name: String, isFolder: Boolean) {
        val projectId = _state.value.selectedProjectId ?: return
        val resolvedLang = CodeLanguage.inferFromFileName(name)
        val language = if (isFolder) "FOLDER" else resolvedLang.name
        val starter = when {
            isFolder -> ""
            resolvedLang in listOf(CodeLanguage.PYTHON, CodeLanguage.R, CodeLanguage.RUBY) -> "# Created in PS Code\n"
            resolvedLang == CodeLanguage.SQL -> "-- Created in PS Code\n"
            resolvedLang == CodeLanguage.HTML -> "<!-- Created in PS Code -->\n"
            else -> "// Created in PS Code\n"
        }
        viewModelScope.launch {
            val result = repository.createNode(
                userId = currentUserId,
                projectId = projectId,
                parentId = parentId,
                name = name,
                folder = isFolder,
                language = language,
                content = starter
            )
            result.onSuccess { newId ->
                if (!isFolder) openFileTab(newId)
                _state.update { it.copy(statusBanner = "Created '$name'") }
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Creation failed") }
            }
        }
    }

    fun renameNode(node: ProjectNode, newName: String) {
        val projectId = _state.value.selectedProjectId ?: return
        viewModelScope.launch {
            val result = repository.renameNode(currentUserId, projectId, node.id, newName, node.folder)
            result.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Rename failed") }
            }
        }
    }

    fun deleteNode(node: ProjectNode, allNodes: List<ProjectNode>) {
        val projectId = _state.value.selectedProjectId ?: return
        viewModelScope.launch {
            val result = repository.deleteNode(currentUserId, projectId, node.id, allNodes)
            result.onSuccess {
                closeTab(node.id)
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Delete failed") }
            }
        }
    }

    fun saveVersionSnapshot(label: String, summary: String, nodes: List<ProjectNode>) {
        val projectId = _state.value.selectedProjectId ?: return
        val merged = nodes.map { node ->
            val buffered = _state.value.editorBuffers[node.id]?.text
            if (buffered != null && !node.folder) node.copy(content = buffered) else node
        }
        viewModelScope.launch {
            val result = repository.saveVersionSnapshot(currentUserId, projectId, label, summary, merged)
            result.onSuccess {
                _state.update { it.copy(statusBanner = "Saved snapshot '$label'") }
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Snapshot failed") }
            }
        }
    }

    fun restoreVersion(version: ProjectVersion) {
        val projectId = _state.value.selectedProjectId ?: return
        viewModelScope.launch {
            _state.update { it.copy(dirtyFileIds = emptySet(), openTabIds = emptyList(), activeFileId = null) }
            val result = repository.restoreVersionSnapshot(currentUserId, projectId, version)
            result.onSuccess {
                _state.update { it.copy(statusBanner = "Restored '${version.label}'") }
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Restore failed") }
            }
        }
    }

    fun exportProjectJson(project: CodeProject, nodes: List<ProjectNode>): String {
        val merged = nodes.map { node ->
            val buffered = _state.value.editorBuffers[node.id]?.text
            if (buffered != null && !node.folder) node.copy(content = buffered) else node
        }
        return repository.exportProjectBundleJson(project, merged)
    }

    fun importProjectJson(jsonText: String) {
        viewModelScope.launch {
            val result = repository.importProjectBundleJson(currentUserId, jsonText)
            result.onSuccess { newId ->
                selectProject(newId)
                _state.update { it.copy(statusBanner = "Imported project bundle!") }
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Invalid project JSON") }
            }
        }
    }

    fun updatePreferences(isDarkTheme: Boolean, fontSize: Int, sandboxUrl: String) {
        viewModelScope.launch {
            preferencesRepository.savePreferences(isDarkTheme, fontSize, sandboxUrl)
            val themeString = if (isDarkTheme) "dark" else "light"
            val result = repository.updateUserPreferences(currentUserId, themeString, fontSize, sandboxUrl)
            result.onSuccess {
                _state.update { it.copy(statusBanner = "Settings saved") }
            }.onFailure { err ->
                _state.update { it.copy(statusBanner = err.localizedMessage ?: "Cloud preference sync failed") }
            }
        }
    }

    fun triggerAiQuickAction(action: AiQuickAction, nodes: List<ProjectNode>) {
        sendAiPrompt(action.instruction, nodes)
    }

    fun askAiToFixLastError(nodes: List<ProjectNode>) {
        val lastErr = _state.value.consoleEntries.lastOrNull { it.level == ConsoleLevel.ERROR }?.message
        val prompt = if (lastErr != null) {
            "Fix this runtime error in my code and explain why it happened:\n$lastErr"
        } else {
            "Review my active file for bugs or syntax issues and provide a clean fix."
        }
        sendAiPrompt(prompt, nodes)
    }

    fun sendAiPrompt(promptText: String, nodes: List<ProjectNode>) {
        val trimmed = promptText.trim()
        if (trimmed.isEmpty() || _state.value.isAiBusy) return

        val activeNode = nodes.firstOrNull { it.id == _state.value.activeFileId && !it.folder }
        val activeCode = activeNode?.let { _state.value.editorBuffers[it.id]?.text ?: it.content }
        val lastErr = _state.value.consoleEntries.lastOrNull { it.level == ConsoleLevel.ERROR }?.message
        val historySnapshot = _state.value.aiMessages

        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            role = AiRole.USER,
            text = trimmed
        )

        _state.update {
            it.copy(
                aiMessages = it.aiMessages + userMsg,
                aiStreamingText = "",
                isAiBusy = true
            )
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            var latestText = ""
            try {
                aiRepository.streamAssist(
                    promptText = trimmed,
                    activeFileName = activeNode?.name,
                    activeLanguage = activeNode?.resolvedLanguage(),
                    activeCode = activeCode,
                    lastError = lastErr,
                    history = historySnapshot
                ).collect { chunked ->
                    latestText = chunked
                    _state.update { it.copy(aiStreamingText = chunked) }
                }

                val assistantMsg = AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = AiRole.ASSISTANT,
                    text = latestText
                )
                _state.update {
                    it.copy(
                        aiMessages = it.aiMessages + assistantMsg,
                        aiStreamingText = null,
                        isAiBusy = false
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Gemini AI request timed out", e)
                appendAiError("Gemini timed out. Please check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Gemini AI failed", e)
                appendAiError(e.localizedMessage ?: "Gemini AI failed to respond.")
            }
        }
    }

    private fun appendAiError(message: String) {
        _state.update {
            it.copy(
                aiMessages = it.aiMessages + AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = AiRole.ASSISTANT,
                    text = message,
                    isError = true
                ),
                aiStreamingText = null,
                isAiBusy = false
            )
        }
    }

    fun applyAiCodeToEditor(markdown: String) {
        val extracted = AiAssistantRepository.extractFirstCodeBlock(markdown) ?: markdown
        val fileId = _state.value.activeFileId ?: run {
            _state.update { it.copy(statusBanner = "Open a file tab first to apply code.") }
            return
        }
        onCodeChanged(fileId, TextFieldValue(extracted, TextRange(0)), autoIndent = false)
        _state.update { it.copy(statusBanner = "Applied AI code to editor.") }
    }

    fun clearAiChat() {
        aiJob?.cancel()
        _state.update { it.copy(aiMessages = emptyList(), aiStreamingText = null, isAiBusy = false) }
    }

    fun clearStatusBanner() {
        _state.update { it.copy(statusBanner = null) }
    }
}
