package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Developer",
    val email: String = "",
    val photoUrl: String = "",
    val preferredTheme: String = "dark",
    val editorFontSize: Long = 14L,
    val sandboxEndpointUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CodeProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Untitled Project",
    val description: String = "",
    val primaryLanguage: String = CodeLanguage.HTML.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedLanguage(): CodeLanguage = CodeLanguage.fromNameSafe(primaryLanguage)
}

@Keep
@IgnoreExtraProperties
data class ProjectNode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val parentId: String = "",
    val name: String = "untitled.txt",
    val folder: Boolean = false,
    val language: String = CodeLanguage.PYTHON.name,
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedLanguage(): CodeLanguage = CodeLanguage.fromNameSafe(language)
}

@Keep
@IgnoreExtraProperties
data class ProjectVersion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val label: String = "Snapshot",
    val summary: String = "",
    val snapshotPayload: String = "[]",
    val fileCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ConsoleLevel {
    INFO,
    LOG,
    WARN,
    ERROR,
    STDOUT
}

data class ConsoleEntry(
    val id: String,
    val timestampLabel: String,
    val level: ConsoleLevel,
    val message: String
)

data class ExecutionResult(
    val stdout: String = "",
    val stderr: String = "",
    val executionTimeMs: Long = 0L,
    val htmlDocument: String? = null,
    val requiresSandboxConfig: Boolean = false
)

data class PythonRunRequest(
    val nonce: Int,
    val fileName: String,
    val code: String
)

enum class AiRole {
    USER,
    ASSISTANT
}

data class AiChatMessage(
    val id: String,
    val role: AiRole,
    val text: String,
    val isError: Boolean = false
)

enum class AiQuickAction(val label: String, val instruction: String) {
    EXPLAIN("Explain", "Explain what this code does step by step in clear, beginner-friendly terms."),
    FIND_BUGS("Find Bugs", "Analyze this code carefully for bugs, edge cases, or potential runtime errors and list how to fix them."),
    FIX_ERRORS("Fix Errors", "Fix any syntax or logic errors in this code and provide the complete corrected code inside a fenced code block."),
    OPTIMIZE("Optimize", "Optimize this code for readability and performance and return the improved code inside a fenced code block."),
    CONVERT_PYTHON("To Python", "Convert this code into clean, idiomatic Python inside a fenced python code block."),
    GENERATE_UI("Web UI", "Generate a modern, responsive HTML + CSS snippet for this idea inside a fenced html code block.")
}
