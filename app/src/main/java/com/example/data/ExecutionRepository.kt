package com.example.data

import android.database.sqlite.SQLiteDatabase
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
            .readTimeout(28, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private fun buildConsoleBridgeScript(): String = """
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
<head><meta charset="UTF-8"><title>PS Code Preview</title></head>
<body><div id="app"></div></body>
</html>"""

        val consoleBridgeScript = buildConsoleBridgeScript()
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

    fun buildReactPreviewDocument(
        files: List<ProjectNode>,
        activeFile: ProjectNode?
    ): String {
        val cssContents = files.filter { !it.folder && it.resolvedLanguage() == CodeLanguage.CSS }
            .joinToString("\n\n") { it.content }

        val jsxNodes = buildList {
            if (activeFile != null && activeFile.resolvedLanguage() == CodeLanguage.REACT) {
                add(activeFile)
            }
            files.filter {
                !it.folder &&
                    it.resolvedLanguage() == CodeLanguage.REACT &&
                    it.id != activeFile?.id
            }.forEach { add(it) }
            files.filter {
                !it.folder &&
                    it.resolvedLanguage() == CodeLanguage.JAVASCRIPT &&
                    it.id != activeFile?.id
            }.forEach { add(it) }
        }

        val combinedRawJsx = jsxNodes.joinToString("\n\n") { it.content }
        val normalizedJsx = normalizeReactSource(combinedRawJsx)
        val hasExplicitRender = normalizedJsx.contains("createRoot") || normalizedJsx.contains("ReactDOM.render")
        val mountSnippet = if (hasExplicitRender) {
            ""
        } else {
            """
            |if (typeof App !== 'undefined') {
            |  const __rootEl = document.getElementById('root');
            |  if (window.ReactDOM && ReactDOM.createRoot) {
            |    ReactDOM.createRoot(__rootEl).render(React.createElement(App));
            |  } else if (window.ReactDOM && ReactDOM.render) {
            |    ReactDOM.render(React.createElement(App), __rootEl);
            |  }
            |}
            """.trimMargin()
        }

        val consoleBridgeScript = buildConsoleBridgeScript()

        return """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>PS Code React Live</title>
  $consoleBridgeScript
  <script crossorigin src="https://unpkg.com/react@18/umd/react.production.min.js"></script>
  <script crossorigin src="https://unpkg.com/react-dom@18/umd/react-dom.production.min.js"></script>
  <script src="https://unpkg.com/@babel/standalone/babel.min.js"></script>
  <style>
    $cssContents
    #ps-react-error {
      display: none;
      margin: 12px;
      padding: 12px;
      border-radius: 8px;
      background: #2d1215;
      color: #ffb4ab;
      border: 1px solid #f85149;
      font-family: monospace;
      font-size: 13px;
      white-space: pre-wrap;
    }
  </style>
</head>
<body>
  <div id="root"></div>
  <pre id="ps-react-error"></pre>
  <script type="text/plain" id="ps-jsx-source">
const { useState, useEffect, useRef, useMemo, useCallback, useContext, useReducer, Fragment } = React;
$normalizedJsx
$mountSnippet
  </script>
  <script>
    (function() {
      var errEl = document.getElementById('ps-react-error');
      function showErr(msg) {
        errEl.style.display = 'block';
        errEl.textContent = msg;
        console.error(msg);
      }
      if (!window.React || !window.ReactDOM || !window.Babel) {
        showErr('React runtime failed to load. Check internet connection.');
        return;
      }
      try {
        var source = document.getElementById('ps-jsx-source').textContent;
        var compiled = Babel.transform(source, { presets: ['react'] }).code;
        (new Function(compiled))();
      } catch (err) {
        showErr((err && err.message) ? err.message : String(err));
      }
    })();
  </script>
</body>
</html>"""
    }

    private fun normalizeReactSource(source: String): String {
        return source
            .replace(Regex("""^\s*import\s+[^;\n]+;?\s*$""", RegexOption.MULTILINE), "")
            .replace(Regex("""^\s*export\s+default\s+function\b""", RegexOption.MULTILINE), "function")
            .replace(Regex("""^\s*export\s+default\s+class\b""", RegexOption.MULTILINE), "class")
            .replace(Regex("""^\s*export\s+default\s+[A-Za-z0-9_]+\s*;?\s*$""", RegexOption.MULTILINE), "")
            .replace(Regex("""^\s*export\s+(?=(const|let|var|function|class)\b)""", RegexOption.MULTILINE), "")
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
        val hasReactFile = allFiles.any { !it.folder && it.resolvedLanguage() == CodeLanguage.REACT }
        val hasHtmlFile = allFiles.any { !it.folder && it.resolvedLanguage() == CodeLanguage.HTML }

        when (language) {
            CodeLanguage.REACT -> {
                val doc = buildReactPreviewDocument(allFiles, activeFile)
                ExecutionResult(
                    stdout = "React 18 JSX preview rendered (${allFiles.count { !it.folder }} workspace files).",
                    executionTimeMs = System.currentTimeMillis() - start,
                    htmlDocument = doc
                )
            }

            CodeLanguage.HTML, CodeLanguage.CSS -> {
                val doc = if (hasReactFile && !hasHtmlFile) {
                    buildReactPreviewDocument(allFiles, activeFile)
                } else {
                    buildHtmlPreviewDocument(allFiles, activeFile)
                }
                ExecutionResult(
                    stdout = "Web preview rendered (${allFiles.count { !it.folder }} workspace files).",
                    executionTimeMs = System.currentTimeMillis() - start,
                    htmlDocument = doc
                )
            }

            CodeLanguage.JAVASCRIPT -> {
                when {
                    hasReactFile -> {
                        val doc = buildReactPreviewDocument(allFiles, activeFile)
                        ExecutionResult(
                            stdout = "React preview rendered (${allFiles.count { !it.folder }} workspace files).",
                            executionTimeMs = System.currentTimeMillis() - start,
                            htmlDocument = doc
                        )
                    }
                    hasHtmlFile -> {
                        val doc = buildHtmlPreviewDocument(allFiles, activeFile)
                        ExecutionResult(
                            stdout = "Web preview rendered (${allFiles.count { !it.folder }} workspace files).",
                            executionTimeMs = System.currentTimeMillis() - start,
                            htmlDocument = doc
                        )
                    }
                    sandboxEndpointUrl.isNotBlank() -> {
                        executeRemoteSandbox(sandboxEndpointUrl, language, activeFile, stdin, start)
                    }
                    else -> {
                        executeWithJudge0(language, activeFile.content, stdin, start)
                    }
                }
            }

            CodeLanguage.JSON -> validateJsonLocally(activeFile.content, start)

            CodeLanguage.SQL -> {
                if (sandboxEndpointUrl.isNotBlank()) {
                    executeRemoteSandbox(sandboxEndpointUrl, language, activeFile, stdin, start)
                } else {
                    executeSqlLocally(activeFile.content, start)
                }
            }

            CodeLanguage.PYTHON,
            CodeLanguage.R,
            CodeLanguage.JAVA,
            CodeLanguage.C,
            CodeLanguage.CPP,
            CodeLanguage.CSHARP,
            CodeLanguage.TYPESCRIPT,
            CodeLanguage.GO,
            CodeLanguage.RUST,
            CodeLanguage.SCALA,
            CodeLanguage.DART,
            CodeLanguage.RUBY,
            CodeLanguage.PHP,
            CodeLanguage.SWIFT -> {
                if (sandboxEndpointUrl.isNotBlank()) {
                    executeRemoteSandbox(sandboxEndpointUrl, language, activeFile, stdin, start)
                } else {
                    executeWithJudge0(language, activeFile.content, stdin, start)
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

    fun executeSqlLocally(code: String, startMs: Long = System.currentTimeMillis()): ExecutionResult {
        val statements = splitSqlStatements(code)
        if (statements.isEmpty()) {
            return ExecutionResult(
                stderr = "No SQL statements found.",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        }

        val db = SQLiteDatabase.create(null)
        return try {
            val outputParts = mutableListOf<String>()
            var executedUpdates = 0

            for (rawStmt in statements) {
                val stmt = stripLeadingSqlComments(rawStmt).trim()
                if (stmt.isEmpty()) continue
                val upper = stmt.uppercase()
                val isQuery = upper.startsWith("SELECT") ||
                    upper.startsWith("PRAGMA") ||
                    upper.startsWith("WITH") ||
                    upper.startsWith("EXPLAIN")

                if (isQuery) {
                    db.rawQuery(stmt, null).use { cursor ->
                        val colCount = cursor.columnCount
                        if (colCount > 0) {
                            val headers = (0 until colCount).map { cursor.getColumnName(it) }
                            val rows = mutableListOf<List<String>>()
                            while (cursor.moveToNext()) {
                                val row = (0 until colCount).map { idx ->
                                    if (cursor.isNull(idx)) "NULL" else cursor.getString(idx).orEmpty()
                                }
                                rows.add(row)
                            }
                            outputParts.add(formatSqlTable(headers, rows))
                        } else {
                            outputParts.add("Query executed (0 columns returned).")
                        }
                    }
                } else {
                    db.execSQL(stmt)
                    executedUpdates++
                }
            }

            if (outputParts.isEmpty() && executedUpdates > 0) {
                outputParts.add("Executed $executedUpdates SQL statement(s) successfully.")
            } else if (executedUpdates > 0) {
                outputParts.add(0, "Executed $executedUpdates DDL/DML statement(s).")
            }

            ExecutionResult(
                stdout = outputParts.joinToString("\n\n"),
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        } catch (e: Exception) {
            ExecutionResult(
                stderr = "SQLite Error: ${e.localizedMessage ?: e.javaClass.simpleName}",
                executionTimeMs = System.currentTimeMillis() - startMs
            )
        } finally {
            runCatching { db.close() }
        }
    }

    private fun splitSqlStatements(sql: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        var inSingleQuote = false
        var inDoubleQuote = false
        var inLineComment = false
        var inBlockComment = false

        while (i < sql.length) {
            val c = sql[i]
            val next = if (i + 1 < sql.length) sql[i + 1] else '\u0000'

            when {
                inLineComment -> {
                    current.append(c)
                    if (c == '\n') inLineComment = false
                }
                inBlockComment -> {
                    current.append(c)
                    if (c == '*' && next == '/') {
                        current.append(next)
                        i++
                        inBlockComment = false
                    }
                }
                inSingleQuote -> {
                    current.append(c)
                    if (c == '\'' && next == '\'') {
                        current.append(next)
                        i++
                    } else if (c == '\'') {
                        inSingleQuote = false
                    }
                }
                inDoubleQuote -> {
                    current.append(c)
                    if (c == '"' && next == '"') {
                        current.append(next)
                        i++
                    } else if (c == '"') {
                        inDoubleQuote = false
                    }
                }
                c == '-' && next == '-' -> {
                    current.append("--")
                    i++
                    inLineComment = true
                }
                c == '/' && next == '*' -> {
                    current.append("/*")
                    i++
                    inBlockComment = true
                }
                c == '\'' -> {
                    current.append(c)
                    inSingleQuote = true
                }
                c == '"' -> {
                    current.append(c)
                    inDoubleQuote = true
                }
                c == ';' -> {
                    val piece = current.toString().trim()
                    if (piece.isNotBlank()) result.add(piece)
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }

        val tail = current.toString().trim()
        if (tail.isNotBlank()) result.add(tail)
        return result
    }

    private fun stripLeadingSqlComments(stmt: String): String {
        var text = stmt.trimStart()
        while (true) {
            text = when {
                text.startsWith("--") -> text.substringAfter('\n', "").trimStart()
                text.startsWith("/*") -> text.substringAfter("*/", "").trimStart()
                else -> return text
            }
        }
    }

    private fun formatSqlTable(headers: List<String>, rows: List<List<String>>): String {
        val widths = headers.indices.map { col ->
            val maxRow = rows.maxOfOrNull { it.getOrNull(col)?.length ?: 0 } ?: 0
            maxOf(headers[col].length, maxRow)
        }
        val sb = StringBuilder()
        sb.appendLine(headers.indices.joinToString(" | ") { idx -> headers[idx].padEnd(widths[idx]) })
        sb.appendLine(widths.joinToString("-+-") { w -> "-".repeat(w) })
        if (rows.isEmpty()) {
            sb.append("(0 rows)")
        } else {
            rows.forEach { row ->
                sb.appendLine(headers.indices.joinToString(" | ") { idx -> (row.getOrNull(idx) ?: "").padEnd(widths[idx]) })
            }
            sb.append("(${rows.size} row${if (rows.size == 1) "" else "s"})")
        }
        return sb.toString()
    }

    private fun executeWithJudge0(
        language: CodeLanguage,
        code: String,
        stdin: String,
        startMs: Long
    ): ExecutionResult {
        val languageId = language.judge0LanguageId ?: return ExecutionResult(
            stderr = "${language.displayName} is not mapped to a compiler runtime.",
            executionTimeMs = System.currentTimeMillis() - startMs
        )

        return try {
            val payload = JSONObject().apply {
                put("language_id", languageId)
                put("source_code", code)
                if (stdin.isNotEmpty()) {
                    put("stdin", stdin)
                }
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("https://ce.judge0.com/submissions?base64_encoded=false&wait=true")
                .header("User-Agent", USER_AGENT)
                .post(body)
                .build()

            var resultJson: JSONObject? = null
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return fallbackIfSupported(
                        language = language,
                        code = code,
                        stdin = stdin,
                        startMs = startMs,
                        reason = "Judge0 HTTP ${response.code}: ${raw.take(300)}"
                    )
                }
                resultJson = JSONObject(raw)
            }

            var current = resultJson ?: return ExecutionResult(
                stderr = "Empty response from compiler service.",
                executionTimeMs = System.currentTimeMillis() - startMs
            )

            // Poll if submission is still In Queue (1) or Processing (2)
            val token = current.optString("token")
            var attempts = 0
            while (token.isNotBlank() && (current.optJSONObject("status")?.optInt("id") ?: 0) in 1..2 && attempts < 10) {
                Thread.sleep(650L)
                attempts++
                val pollReq = Request.Builder()
                    .url("https://ce.judge0.com/submissions/$token?base64_encoded=false")
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()
                httpClient.newCall(pollReq).execute().use { pollResp ->
                    if (pollResp.isSuccessful) {
                        current = JSONObject(pollResp.body?.string().orEmpty())
                    }
                }
            }

            val elapsed = System.currentTimeMillis() - startMs
            val statusObj = current.optJSONObject("status")
            val statusId = statusObj?.optInt("id") ?: 0
            val statusDesc = statusObj?.optString("description").orEmpty()
            val stdout = current.optString("stdout").takeIf { it != "null" }.orEmpty()
            val compileErr = current.optString("compile_output").takeIf { it != "null" }.orEmpty().trim()
            val stderr = current.optString("stderr").takeIf { it != "null" }.orEmpty().trim()
            val message = current.optString("message").takeIf { it != "null" }.orEmpty().trim()

            val combinedErr = buildList {
                if (compileErr.isNotBlank()) add(compileErr)
                if (stderr.isNotBlank()) add(stderr)
                if (message.isNotBlank()) add(message)
                if (statusId > 3 && compileErr.isBlank() && stderr.isBlank() && message.isBlank() && statusDesc.isNotBlank()) {
                    add("Execution status: $statusDesc")
                }
            }.joinToString("\n")

            ExecutionResult(
                stdout = stdout,
                stderr = combinedErr,
                executionTimeMs = elapsed
            )
        } catch (e: Exception) {
            fallbackIfSupported(
                language = language,
                code = code,
                stdin = stdin,
                startMs = startMs,
                reason = e.localizedMessage ?: e.javaClass.simpleName
            )
        }
    }

    private fun fallbackIfSupported(
        language: CodeLanguage,
        code: String,
        stdin: String,
        startMs: Long,
        reason: String
    ): ExecutionResult {
        if (language in listOf(CodeLanguage.PYTHON, CodeLanguage.JAVA, CodeLanguage.C, CodeLanguage.CPP, CodeLanguage.PHP)) {
            return executeWithWandbox(language, code, stdin, startMs)
        }
        return ExecutionResult(
            stderr = "Compiler execution failed ($reason). Check internet connection or configure a custom Sandbox URL in Settings.",
            executionTimeMs = System.currentTimeMillis() - startMs
        )
    }

    private fun resolveWandboxCompiler(language: CodeLanguage): String {
        val langKey = when (language) {
            CodeLanguage.PYTHON -> "Python"
            CodeLanguage.JAVA -> "Java"
            CodeLanguage.C -> "C"
            CodeLanguage.CPP -> "C++"
            CodeLanguage.PHP -> "PHP"
            else -> return ""
        }
        cachedWandboxCompilers[langKey]?.let { return it }

        val discovered = runCatching {
            val req = Request.Builder()
                .url("https://wandbox.org/api/list.json")
                .header("User-Agent", USER_AGENT)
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
                        "PHP" -> name.startsWith("php-") && !name.contains("head")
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
            CodeLanguage.PHP -> "php-8.3.12"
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
                .header("User-Agent", USER_AGENT)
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
                .header("User-Agent", USER_AGENT)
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

    companion object {
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) PSCode/1.0"
    }
}
