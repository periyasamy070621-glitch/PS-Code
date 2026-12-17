package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.ProjectNode
import com.example.model.ProjectVersion
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class CodeStudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(expectedUserId: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(current == expectedUserId) { "Signed-in user mismatch; refusing cross-user operation." }
        return current
    }

    suspend fun ensureUserProfileAndStarterProjects(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val userPath = "users/$uid"
        return try {
            requireUid(uid)
            val userRef = db.collection("users").document(uid)
            val existingUser = userRef.get().await()
            val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "PS Code Developer").take(100)
            val safeEmail = user.email.orEmpty().take(200)
            val safePhoto = user.photoUrl?.toString().orEmpty().take(500)

            if (!existingUser.exists()) {
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "preferredTheme" to "dark",
                    "editorFontSize" to 14L,
                    "sandboxEndpointUrl" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(profilePayload).await()
            } else {
                userRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "email" to safeEmail,
                        "photoUrl" to safePhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Seed starter workspaces only when user has no projects yet
            val existingProjects = userRef.collection("projects").limit(1).get().await()
            if (existingProjects.isEmpty) {
                seedStarterWorkspaces(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterWorkspaces(uid: String) {
        val projectsRef = db.collection("users").document(uid).collection("projects")

        // 1. Web Portfolio Starter (HTML + CSS + JS)
        val webProjectRef = projectsRef.document()
        webProjectRef.set(
            mapOf(
                "userId" to uid,
                "name" to "Starter Web Studio",
                "description" to "Interactive HTML, CSS, and JavaScript live preview workspace",
                "primaryLanguage" to CodeLanguage.HTML.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        listOf(
            Triple(CodeLanguage.HTML.starterFileName, CodeLanguage.HTML.name, CodeLanguage.HTML.starterCode),
            Triple(CodeLanguage.CSS.starterFileName, CodeLanguage.CSS.name, CodeLanguage.CSS.starterCode),
            Triple("app.js", CodeLanguage.JAVASCRIPT.name, WEB_STARTER_JS)
        ).forEach { (fileName, lang, content) ->
            webProjectRef.collection("files").document().set(
                mapOf(
                    "userId" to uid,
                    "projectId" to webProjectRef.id,
                    "parentId" to "",
                    "name" to fileName,
                    "folder" to false,
                    "language" to lang,
                    "content" to content,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // 2. Python Starter
        val pyProjectRef = projectsRef.document()
        pyProjectRef.set(
            mapOf(
                "userId" to uid,
                "name" to "Python Algorithms",
                "description" to "Starter Python workspace ready for sandbox execution & Gemini AI",
                "primaryLanguage" to CodeLanguage.PYTHON.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        pyProjectRef.collection("files").document().set(
            mapOf(
                "userId" to uid,
                "projectId" to pyProjectRef.id,
                "parentId" to "",
                "name" to CodeLanguage.PYTHON.starterFileName,
                "folder" to false,
                "language" to CodeLanguage.PYTHON.name,
                "content" to CodeLanguage.PYTHON.starterCode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        requireUid(userId)
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    unwrapAndLog(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun updateUserPreferences(
        userId: String,
        preferredTheme: String,
        editorFontSize: Int,
        sandboxEndpointUrl: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            requireUid(userId)
            val theme = if (preferredTheme == "light") "light" else "dark"
            val fontSize = editorFontSize.coerceIn(10, 28).toLong()
            val url = sandboxEndpointUrl.trim().take(300)
            db.collection("users").document(userId).update(
                mapOf(
                    "preferredTheme" to theme,
                    "editorFontSize" to fontSize,
                    "sandboxEndpointUrl" to url,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeProjects(userId: String): Flow<List<CodeProject>> = flow {
        requireUid(userId)
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CodeProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createProject(
        userId: String,
        name: String,
        description: String,
        primaryLanguage: CodeLanguage
    ): Result<String> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Project name cannot be empty."))
        val path = "users/$userId/projects"
        return try {
            requireUid(userId)
            val projRef = db.collection("users").document(userId).collection("projects").document()
            projRef.set(
                mapOf(
                    "userId" to userId,
                    "name" to cleanName,
                    "description" to description.trim().take(300),
                    "primaryLanguage" to primaryLanguage.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            when (primaryLanguage) {
                CodeLanguage.HTML -> {
                    listOf(
                        Triple(CodeLanguage.HTML.starterFileName, CodeLanguage.HTML.name, CodeLanguage.HTML.starterCode),
                        Triple(CodeLanguage.CSS.starterFileName, CodeLanguage.CSS.name, CodeLanguage.CSS.starterCode),
                        Triple("app.js", CodeLanguage.JAVASCRIPT.name, WEB_STARTER_JS)
                    ).forEach { (fileName, langName, content) ->
                        projRef.collection("files").document().set(
                            mapOf(
                                "userId" to userId,
                                "projectId" to projRef.id,
                                "parentId" to "",
                                "name" to fileName,
                                "folder" to false,
                                "language" to langName,
                                "content" to content,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                CodeLanguage.REACT -> {
                    listOf(CodeLanguage.REACT, CodeLanguage.CSS).forEach { lang ->
                        projRef.collection("files").document().set(
                            mapOf(
                                "userId" to userId,
                                "projectId" to projRef.id,
                                "parentId" to "",
                                "name" to lang.starterFileName,
                                "folder" to false,
                                "language" to lang.name,
                                "content" to lang.starterCode,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                else -> {
                    projRef.collection("files").document().set(
                        mapOf(
                            "userId" to userId,
                            "projectId" to projRef.id,
                            "parentId" to "",
                            "name" to primaryLanguage.starterFileName,
                            "folder" to false,
                            "language" to primaryLanguage.name,
                            "content" to primaryLanguage.starterCode,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(projRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            requireUid(userId)
            require(projectId.isNotBlank())
            val projRef = db.collection("users").document(userId).collection("projects").document(projectId)
            // Clean up subcollections first
            val files = projRef.collection("files").get().await()
            for (doc in files.documents) {
                doc.reference.delete().await()
            }
            val versions = projRef.collection("versions").get().await()
            for (doc in versions.documents) {
                doc.reference.delete().await()
            }
            projRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeProjectFiles(userId: String, projectId: String): Flow<List<ProjectNode>> = flow {
        requireUid(userId)
        require(projectId.isNotBlank())
        val path = "users/$userId/projects/$projectId/files"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("files")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProjectNode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<ProjectNode> { it.folder }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createNode(
        userId: String,
        projectId: String,
        parentId: String,
        name: String,
        folder: Boolean,
        language: String,
        content: String
    ): Result<String> {
        val cleanName = name.trim().take(120)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty."))
        val path = "users/$userId/projects/$projectId/files"
        return try {
            requireUid(userId)
            val nodeRef = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("files").document()
            nodeRef.set(
                mapOf(
                    "userId" to userId,
                    "projectId" to projectId,
                    "parentId" to parentId.take(128),
                    "name" to cleanName,
                    "folder" to folder,
                    "language" to if (folder) "FOLDER" else language,
                    "content" to if (folder) "" else content.take(300_000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(nodeRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFileContent(
        userId: String,
        projectId: String,
        fileId: String,
        content: String
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/files/$fileId"
        return try {
            requireUid(userId)
            require(fileId.isNotBlank())
            val projRef = db.collection("users").document(userId)
                .collection("projects").document(projectId)
            projRef.collection("files").document(fileId).update(
                mapOf(
                    "content" to content.take(300_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            projRef.update(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameNode(
        userId: String,
        projectId: String,
        fileId: String,
        newName: String,
        isFolder: Boolean
    ): Result<Unit> {
        val cleanName = newName.trim().take(120)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty."))
        val path = "users/$userId/projects/$projectId/files/$fileId"
        return try {
            requireUid(userId)
            val newLang = if (isFolder) "FOLDER" else CodeLanguage.inferFromFileName(cleanName).name
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("files").document(fileId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "language" to newLang,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNode(
        userId: String,
        projectId: String,
        fileId: String,
        allNodes: List<ProjectNode>
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/files/$fileId"
        return try {
            requireUid(userId)
            val filesRef = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("files")

            // Collect target plus nested children if folder
            val toDelete = mutableListOf(fileId)
            var idx = 0
            while (idx < toDelete.size) {
                val currentId = toDelete[idx]
                allNodes.filter { it.parentId == currentId }.forEach { child ->
                    if (child.id !in toDelete) toDelete.add(child.id)
                }
                idx++
            }
            for (id in toDelete) {
                filesRef.document(id).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeVersions(userId: String, projectId: String): Flow<List<ProjectVersion>> = flow {
        requireUid(userId)
        require(projectId.isNotBlank())
        val path = "users/$userId/projects/$projectId/versions"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("versions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProjectVersion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveVersionSnapshot(
        userId: String,
        projectId: String,
        label: String,
        summary: String,
        nodes: List<ProjectNode>
    ): Result<Unit> {
        val cleanLabel = label.trim().take(100).ifEmpty { "Snapshot" }
        val path = "users/$userId/projects/$projectId/versions"
        return try {
            requireUid(userId)
            val jsonArray = JSONArray()
            nodes.forEach { node ->
                jsonArray.put(
                    JSONObject().apply {
                        put("id", node.id)
                        put("parentId", node.parentId)
                        put("name", node.name)
                        put("folder", node.folder)
                        put("language", node.language)
                        put("content", node.content)
                    }
                )
            }
            val payloadStr = jsonArray.toString().take(599_000)
            val versionRef = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("versions").document()
            versionRef.set(
                mapOf(
                    "userId" to userId,
                    "projectId" to projectId,
                    "label" to cleanLabel,
                    "summary" to summary.trim().take(300),
                    "snapshotPayload" to payloadStr,
                    "fileCount" to nodes.count { !it.folder }.toLong(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreVersionSnapshot(
        userId: String,
        projectId: String,
        version: ProjectVersion
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId/files"
        return try {
            requireUid(userId)
            val array = JSONArray(version.snapshotPayload)
            val filesRef = db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("files")

            val existing = filesRef.get().await()
            for (doc in existing.documents) {
                doc.reference.delete().await()
            }

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val targetId = obj.optString("id").takeIf { it.isNotBlank() && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                val docRef = if (targetId != null) filesRef.document(targetId) else filesRef.document()
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "projectId" to projectId,
                        "parentId" to obj.optString("parentId", ""),
                        "name" to obj.optString("name", "untitled.txt").take(120),
                        "folder" to obj.optBoolean("folder", false),
                        "language" to obj.optString("language", CodeLanguage.PYTHON.name),
                        "content" to obj.optString("content", "").take(300_000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun exportProjectBundleJson(project: CodeProject, nodes: List<ProjectNode>): String {
        val filesArr = JSONArray()
        nodes.forEach { node ->
            filesArr.put(
                JSONObject().apply {
                    put("id", node.id)
                    put("parentId", node.parentId)
                    put("name", node.name)
                    put("folder", node.folder)
                    put("language", node.language)
                    put("content", node.content)
                }
            )
        }
        return JSONObject().apply {
            put("format", "codestudio-project-v1")
            put("name", project.name)
            put("description", project.description)
            put("primaryLanguage", project.primaryLanguage)
            put("files", filesArr)
        }.toString(2)
    }

    suspend fun importProjectBundleJson(userId: String, jsonString: String): Result<String> {
        val path = "users/$userId/projects"
        return try {
            requireUid(userId)
            val root = JSONObject(jsonString)
            val name = root.optString("name", "Imported Project").trim().take(80).ifEmpty { "Imported Project" }
            val description = root.optString("description", "Imported bundle").trim().take(300)
            val primaryLang = CodeLanguage.fromNameSafe(root.optString("primaryLanguage", "HTML")).name
            val filesArr = root.optJSONArray("files") ?: JSONArray()

            val projRef = db.collection("users").document(userId).collection("projects").document()
            projRef.set(
                mapOf(
                    "userId" to userId,
                    "name" to name,
                    "description" to description,
                    "primaryLanguage" to primaryLang,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            for (i in 0 until filesArr.length()) {
                val obj = filesArr.getJSONObject(i)
                val nodeName = obj.optString("name", "file_$i.txt").trim().take(120).ifEmpty { "file_$i.txt" }
                val isFolder = obj.optBoolean("folder", false)
                val lang = if (isFolder) "FOLDER" else CodeLanguage.fromNameSafe(obj.optString("language")).name
                projRef.collection("files").document().set(
                    mapOf(
                        "userId" to userId,
                        "projectId" to projRef.id,
                        "parentId" to obj.optString("parentId", ""),
                        "name" to nodeName,
                        "folder" to isFolder,
                        "language" to lang,
                        "content" to obj.optString("content", "").take(300_000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(projRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    companion object {
        private val WEB_STARTER_JS = """
            const btn = document.getElementById("demoBtn");
            const out = document.getElementById("output");
            let clicks = 0;

            if (btn && out) {
              btn.addEventListener("click", () => {
                clicks += 1;
                out.textContent = "Action executed " + clicks + " time(s)!";
                console.log("Demo button clicked:", clicks);
              });
            }
        """.trimIndent()
    }
}
