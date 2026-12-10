package com.example.data

import com.example.model.CodeLanguage
import com.example.model.ExecutionResult
import com.example.model.ProjectNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ExecutionRepository {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun buildHtmlPreviewDocument(
        files: List<ProjectNode>,
        activeFile: ProjectNode?
    ): String {
        val htmlNode = when {
            activeFile != null && activeFile.resolvedLanguage() == CodeLanguage.HTML -> activeFile
            else -> files.firstOrNull { !it.folder && it.resolvedLanguage() == CodeLanguage.HTML }
        }
        val cssContents = files.filter { !it.folder && it.resolvedLanguage() == CodeLanguage.CSS }
            .joinToString("\n\n") { it.content }
        val jsContents = files.filter { !it.folder && it.resolvedLanguage() == CodeLanguage.JAVASCRIPT }
            .joinToString("\n\n") { it.content }

        val rawHtml = htmlNode?.content?.takeIf { it.isNotBlank() } ?: """<!DOCTYPE html>
<html>
<head><meta charset="UTF-8"><title>CodeStudio Preview</title></head>
<body><div id="app"></div></body>
</html>"""

        val consoleBridgeScript = """
<script>
(function() {
  if (window.__codeStudioPatched) return;
  window.__codeStudioPatched = true;
  function send(level, args) {
    try {
      var text = Array.prototype.slice.call(args).map(function(a) {
        if (typeof a === 'object') {
          try { return JSON.stringify(a); } catch (e) { return String(a); }
        }
        return String(a);
      }).join(' ');
      if (window.CodeStudioBridge && window.CodeStudioBridge.onConsoleMessage) {
        window.CodeStudioBridge.onConsoleMessage(level, text);
      }
    } catch (err) {}
  }
  var origLog = console.log, origWarn = console.warn, origErr = console.error;
  console.log = function() { send('LOG', arguments); origLog.apply(console, arguments); };
  console.warn = function() { send('WARN', arguments); origWarn.apply(console, arguments); };
  console.error = function() { send('ERROR', arguments); origErr.apply(console, arguments); };
  window.addEventListener('error', function(e) {
    send('ERROR', [e.message + ' (line ' + e.lineno + ')']);
  });
})();
</script>
""".trimIndent()

        val styleTag = if (cssContents.isNotBlank()) "<style>\n$cssContents\n</style>" else ""
        val scriptTag = if (jsContents.isNotBlank()) "<script>\n$jsContents\n</script>" else ""

        var doc = rawHtml
        doc = if (doc.contains("</head>", ignoreCase = true)) {
            doc.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$consoleBridgeScript\n$styleTag\n</head>")
        } else {
            "$consoleBridgeScript\n$styleTag\n$doc"
        }

        doc = if (doc.contains("</body>", ignoreCase = true)) {
            doc.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "$scriptTag\n</body>")
        } else {
            "$doc\n$scriptTag"
        }
        return doc
    }

    @Volatile
    private var cachedWandboxCompilers: Map<String, String> = emptyMap()

    suspend fun executeCode(
        language: CodeLanguage,
        activeFile: ProjectNode,
        allFiles: List<ProjectNode>,
        sandboxEndpointUrl: String,
        stdin: String = ""
    ): ExecutionResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        when (language) {
            CodeLanguage.HTML, CodeLanguage.CSS, CodeLanguage.JAVASCRIPT -> {
                val doc = buildHtmlPreviewDocument(allFiles, activeFile)
                ExecutionResult(
                    stdout = "Web preview rendered (${allFiles.count { !it.folder }} workspace files).",
                    executionTimeMs = System.currentTimeMillis() - start,
                    htmlDocument = doc
                )
            }

            CodeLanguage.JSON -> validateJsonLocally(activeFile.content, start)

            CodeLanguage.SQL -> {
                if (sandboxEndpointUrl.isNotBlank()) {
                    executeRemoteSandbox(sandboxEndpointUrl, language, activeFile, stdin, start)
                } else {
                    validateSqlLocally(activeFile.content, start)
                }
            }

            CodeLanguage.PYTHON, CodeLanguage.JAVA, CodeLanguage.C, CodeLanguage.CPP -> {
                if (sandboxEndpointUrl.isNotBlank()) {
                    executeRemoteSandbox(sandboxEndpointUrl, language, activeFile, stdin, start)
                } else {
                    executeWithWandbox(language, activeFile.content, stdin, start)
                }
            }
        }
    }

    private fun validateJsonLocally(code: String, startMs: Long): ExecutionResult {
        val trimmed = code.trim()
        return try {
            val formatted = when {
                trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
                else -> JSONObject(trimmed).toString(2)
            }
            ExecutionResult(
                stdout = "Valid JSON (${formatted.lines().size} lines formatted).",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        } catch (e: JSONException) {
            ExecutionResult(
                stderr = "JSON Syntax Error: ${e.message}",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        }
    }

    private fun validateSqlLocally(code: String, startMs: Long): ExecutionResult {
        val statements = code.split(";").map { it.trim() }.filter { it.isNotBlank() }
        if (statements.isEmpty()) {
            return ExecutionResult(
                stderr = "No SQL statements found.",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        }
        val validStarters = listOf("SELECT", "INSERT", "UPDATE", "DELETE", "CREATE", "ALTER", "DROP", "WITH", "PRAGMA")
        val invalid = statements.filter { stmt ->
            validStarters.none { kw -> stmt.uppercase().startsWith(kw) }
        }
        return if (invalid.isEmpty()) {
            ExecutionResult(
                stdout = "Parsed ${statements.size} SQL statement(s) cleanly. Configure a Sandbox Runner API URL in Settings to run against a remote SQLite/PostgreSQL sandbox.",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        } else {
            ExecutionResult(
                stderr = "Unrecognized SQL clause near: ${invalid.first().take(60)}",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        }
    }

    private fun resolveWandboxCompiler(language: CodeLanguage): String {
        val langKey = when (language) {
            CodeLanguage.PYTHON -> "Python"
            CodeLanguage.JAVA -> "Java"
            CodeLanguage.C -> "C"
            CodeLanguage.CPP -> "C++"
            else -> return ""
        }
        cachedWandboxCompilers[langKey]?.let { return it }

        val discovered = runCatching {
            val req = Request.Builder()
                .url("https://wandbox.org/api/list.json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyMap()
                val arr = JSONArray(resp.body?.string().orEmpty())
                val bestByLang = mutableMapOf<String, String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val lang = obj.optString("language")
                    val name = obj.optString("name")
                    if (lang.isBlank() || name.isBlank()) continue
                    val isPreferred = when (lang) {
                        "Python" -> name.startsWith("cpython-") && !name.contains("head")
                        "Java" -> name.startsWith("openjdk-") && !name.contains("head")
                        "C" -> name.startsWith("gcc-") && !name.contains("head")
                        "C++" -> name.startsWith("gcc-") && !name.contains("head")
                        else -> false
                    }
                    if (!bestByLang.containsKey(lang) || isPreferred) {
                        bestByLang[lang] = name
                    }
                }
                bestByLang
            }
        }.getOrDefault(emptyMap())

        if (discovered.isNotEmpty()) {
            cachedWandboxCompilers = discovered
            discovered[langKey]?.let { return it }
        }

        return when (language) {
            CodeLanguage.PYTHON -> "cpython-3.12.7"
            CodeLanguage.JAVA -> "openjdk-jdk-22+36"
            CodeLanguage.C -> "gcc-13.2.0-c"
            CodeLanguage.CPP -> "gcc-13.2.0"
            else -> ""
        }
    }

    private fun executeWithWandbox(
        language: CodeLanguage,
        code: String,
        stdin: String,
        startMs: Long
    ): ExecutionResult {
        return try {
            val compiler = resolveWandboxCompiler(language)
            val payload = JSONObject().apply {
                put("compiler", compiler)
                put("code", code)
                if (stdin.isNotEmpty()) {
                    put("stdin", stdin)
                }
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("https://wandbox.org/api/compile.json")
                .post(body)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val elapsed = System.currentTimeMillis() - startMs
                if (!response.isSuccessful) {
                    return ExecutionResult(
                        stderr = "Runner HTTP ${response.code}: ${raw.take(400)}",
                        executionTimeMs = elapsed
                    )
                }
                val json = JSONObject(raw)
                val compilerErr = json.optString("compiler_error").trim()
                val programOut = json.optString("program_output")
                val programErr = json.optString("program_error")
                val combinedErr = listOf(compilerErr, programErr)
                    .filter { it.isNotBlank() }
                    .joinToString("\n")

                ExecutionResult(
                    stdout = programOut,
                    stderr = combinedErr,
                    executionTimeMs = elapsed
                )
            }
        } catch (e: Exception) {
            ExecutionResult(
                stderr = "Execution failed: ${e.localizedMessage ?: e.javaClass.simpleName}. Check internet connection or configure a custom Sandbox URL in Settings.",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        }
    }

    private fun executeRemoteSandbox(
        endpointUrl: String,
        language: CodeLanguage,
        activeFile: ProjectNode,
        stdin: String,
        startMs: Long
    ): ExecutionResult {
        val normalizedUrl = endpointUrl.trim()
        if (!normalizedUrl.startsWith("https://") && !normalizedUrl.startsWith("http://10.0.2.2") && !normalizedUrl.startsWith("http://127.0.0.1")) {
            return ExecutionResult(
                stderr = "Security policy: Sandbox Runner URL must use HTTPS (or local 10.0.2.2 / 127.0.0.1 during development).",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        }

        return try {
            val payload = JSONObject().apply {
                put("language", language.sandboxName)
                put("version", "*")
                put("code", activeFile.content)
                if (stdin.isNotEmpty()) {
                    put("stdin", stdin)
                }
                put(
                    "files",
                    JSONArray().put(
                        JSONObject().apply {
                            put("name", activeFile.name)
                            put("content", activeFile.content)
                        }
                    )
                )
                put("run_timeout", 5000)
                put("compile_timeout", 10000)
            }

            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(normalizedUrl)
                .post(body)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val elapsed = System.currentTimeMillis() - startMs
                if (!response.isSuccessful) {
                    return ExecutionResult(
                        stderr = "Sandbox HTTP ${response.code}: ${raw.take(500)}",
                        executionTimeMs = elapsed
                    )
                }
                val json = JSONObject(raw)
                // Support both Piston v2 (`run: { stdout, stderr }`) and FastAPI (`{ stdout, stderr, output, error }`)
                val runObj = json.optJSONObject("run")
                val stdout = runObj?.optString("stdout").takeIf { !it.isNullOrBlank() }
                    ?: json.optString("stdout").takeIf { it.isNotBlank() }
                    ?: json.optString("output", "")
                val stderr = runObj?.optString("stderr").takeIf { !it.isNullOrBlank() }
                    ?: json.optString("stderr").takeIf { it.isNotBlank() }
                    ?: json.optString("error", "")

                ExecutionResult(
                    stdout = stdout,
                    stderr = stderr,
                    executionTimeMs = elapsed
                )
            }
        } catch (e: Exception) {
            ExecutionResult(
                stderr = "Sandbox connection failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        }
    }
}
