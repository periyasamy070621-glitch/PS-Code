package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.CodeLanguage
import com.example.model.ConsoleEntry
import com.example.model.ConsoleLevel
import com.example.model.PythonRunRequest
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSyntaxColors
import com.example.viewmodel.BottomPanelTab
import org.json.JSONObject

private data class PendingConsolePrompt(
    val message: String,
    val result: JsPromptResult
)

@Composable
fun BottomOutputPanel(
    isExpanded: Boolean,
    activeTab: BottomPanelTab,
    activeLanguage: CodeLanguage?,
    isWebPreviewContext: Boolean = activeLanguage?.isWebPreviewable == true,
    isRunningCode: Boolean,
    webPreviewHtml: String?,
    webPreviewNonce: Int,
    pythonRunRequest: PythonRunRequest?,
    stdinText: String,
    consoleEntries: List<ConsoleEntry>,
    requiresSandboxConfig: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectTab: (BottomPanelTab) -> Unit,
    onRefreshPreview: () -> Unit,
    onClearConsole: () -> Unit,
    onStdinChange: (String) -> Unit,
    onWebConsoleMessage: (ConsoleLevel, String) -> Unit,
    onPythonStatus: (String) -> Unit,
    onPythonStdout: (String) -> Unit,
    onPythonStderr: (String) -> Unit,
    onPythonFinished: (Int, Long) -> Unit,
    onCancelRun: () -> Unit,
    onAskAiToFix: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val syntaxColors = LocalSyntaxColors.current
    val hasErrors = consoleEntries.any { it.level == ConsoleLevel.ERROR }
    val consoleListState = rememberLazyListState()

    var pendingPrompt by remember { mutableStateOf<PendingConsolePrompt?>(null) }
    var promptInputText by remember { mutableStateOf("") }
    var showStdinBox by remember { mutableStateOf(false) }

    // Cancel any open prompt if a new Python run starts or panel is disposed
    LaunchedEffect(pythonRunRequest?.nonce) {
        pendingPrompt?.result?.cancel()
        pendingPrompt = null
        promptInputText = ""
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingPrompt?.result?.cancel()
            pendingPrompt = null
        }
    }

    LaunchedEffect(consoleEntries.size) {
        if (consoleEntries.isNotEmpty()) {
            consoleListState.animateScrollToItem(consoleEntries.lastIndex)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Keep the headless sandboxed Pyodide WebView mounted once Python runs
            // so the runtime stays cached across Preview/Console tab switches.
            if (pythonRunRequest != null) {
                SandboxedPythonRunner(
                    runRequest = pythonRunRequest,
                    onStatus = onPythonStatus,
                    onStdout = onPythonStdout,
                    onStderr = onPythonStderr,
                    onFinished = onPythonFinished,
                    onInputPrompt = { msg, res ->
                        promptInputText = ""
                        pendingPrompt = PendingConsolePrompt(msg, res)
                        if (!isExpanded || activeTab != BottomPanelTab.CONSOLE) {
                            onSelectTab(BottomPanelTab.CONSOLE)
                        }
                    },
                    modifier = Modifier
                        .size(1.dp)
                        .alpha(0f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Header bar with Preview / Console tabs + Collapse toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PanelTabPill(
                    label = "Preview",
                    icon = Icons.Default.Language,
                    selected = activeTab == BottomPanelTab.PREVIEW && isExpanded,
                    onClick = { onSelectTab(BottomPanelTab.PREVIEW) },
                    modifier = Modifier.testTag("preview_tab_button")
                )
                PanelTabPill(
                    label = if (consoleEntries.isEmpty()) "Console" else "Console (${consoleEntries.size})",
                    icon = Icons.Default.Terminal,
                    selected = activeTab == BottomPanelTab.CONSOLE && isExpanded,
                    onClick = { onSelectTab(BottomPanelTab.CONSOLE) },
                    modifier = Modifier.testTag("console_tab_button")
                )

                Spacer(Modifier.weight(1f))

                if (isExpanded && activeTab == BottomPanelTab.PREVIEW) {
                    IconButton(onClick = onRefreshPreview, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Live Preview",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (isExpanded && activeTab == BottomPanelTab.CONSOLE) {
                    val supportsStdin = activeLanguage != null &&
                        !isWebPreviewContext &&
                        activeLanguage != CodeLanguage.PYTHON &&
                        activeLanguage != CodeLanguage.SQL &&
                        activeLanguage != CodeLanguage.JSON
                    if (supportsStdin) {
                        IconButton(
                            onClick = { showStdinBox = !showStdinBox },
                            modifier = Modifier.testTag("toggle_stdin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Input,
                                contentDescription = "Toggle Stdin Input",
                                tint = if (showStdinBox || stdinText.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (hasErrors) {
                        OutlinedButton(
                            onClick = onAskAiToFix,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Fix with AI", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = onClearConsole, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.ClearAll,
                            contentDescription = "Clear Console",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("toggle_bottom_panel_button")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = if (isExpanded) "Collapse Output Panel" else "Expand Output Panel",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (isRunningCode) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .background(syntaxColors.terminalBackground)
                ) {
                    when (activeTab) {
                        BottomPanelTab.PREVIEW -> {
                            if (webPreviewHtml == null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    val msg = if (activeLanguage != null && !isWebPreviewContext) {
                                        "${activeLanguage.compilerTitle} executes in the Console tab with live output."
                                    } else {
                                        "Tap Run on an HTML/CSS or React file to launch the live preview."
                                    }
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (activeLanguage != null && !isWebPreviewContext) {
                                        Spacer(Modifier.height(12.dp))
                                        Button(onClick = { onSelectTab(BottomPanelTab.CONSOLE) }) {
                                            Icon(Icons.Default.Terminal, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open Console")
                                        }
                                    }
                                }
                            } else {
                                SandboxedWebPreview(
                                    htmlDocument = webPreviewHtml,
                                    nonce = webPreviewNonce,
                                    onConsole = onWebConsoleMessage,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        BottomPanelTab.CONSOLE -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (showStdinBox) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = stdinText,
                                            onValueChange = onStdinChange,
                                            label = { Text("Program Stdin (optional input before Run)") },
                                            placeholder = { Text("Optional lines sent to stdin before Run") },
                                            textStyle = TextStyle(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp
                                            ),
                                            maxLines = 3,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(8.dp)
                                        )
                                    }
                                }

                                if (requiresSandboxConfig) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Connect a custom Sandbox URL in Settings if you prefer a self-hosted runner.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Button(
                                                onClick = onOpenSettings,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary
                                                ),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Default.Settings, null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Settings", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }

                                if (consoleEntries.isEmpty() && pendingPrompt == null) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Tap Run to execute code. Output and interactive input() prompts will appear here.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        state = consoleListState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentPadding = PaddingValues(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(consoleEntries, key = { it.id }) { entry ->
                                            val textColor = when (entry.level) {
                                                ConsoleLevel.ERROR -> MaterialTheme.colorScheme.error
                                                ConsoleLevel.WARN -> MaterialTheme.colorScheme.tertiary
                                                ConsoleLevel.STDOUT -> MaterialTheme.colorScheme.secondary
                                                ConsoleLevel.INFO -> MaterialTheme.colorScheme.primary
                                                ConsoleLevel.LOG -> MaterialTheme.colorScheme.onBackground
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "[${entry.timestampLabel}]",
                                                    style = TextStyle(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                )
                                                Text(
                                                    text = entry.message,
                                                    style = TextStyle(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 12.sp,
                                                        color = textColor
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Live interactive Python input() bar
                                pendingPrompt?.let { activePrompt ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = promptInputText,
                                                onValueChange = { promptInputText = it },
                                                label = {
                                                    Text(
                                                        text = activePrompt.message.ifBlank { "Enter input" },
                                                        maxLines = 1
                                                    )
                                                },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 13.sp
                                                ),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                                keyboardActions = KeyboardActions(
                                                    onSend = {
                                                        val valueToSend = promptInputText
                                                        pendingPrompt = null
                                                        promptInputText = ""
                                                        activePrompt.result.confirm(valueToSend)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("console_input_field")
                                            )
                                            IconButton(
                                                onClick = {
                                                    val valueToSend = promptInputText
                                                    pendingPrompt = null
                                                    promptInputText = ""
                                                    activePrompt.result.confirm(valueToSend)
                                                },
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .testTag("console_input_send_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                                    contentDescription = "Send Input",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    pendingPrompt = null
                                                    promptInputText = ""
                                                    activePrompt.result.cancel()
                                                    onCancelRun()
                                                },
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Cancel Input",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelTabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedWebPreview(
    htmlDocument: String,
    nonce: Int,
    onConsole: (ConsoleLevel, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestCallback by rememberUpdatedState(onConsole)
    var lastLoadedKey by remember { mutableStateOf("") }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                }
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        return true
                    }
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onConsoleMessage(level: String, message: String) {
                            val parsed = when (level.uppercase()) {
                                "ERROR" -> ConsoleLevel.ERROR
                                "WARN" -> ConsoleLevel.WARN
                                else -> ConsoleLevel.LOG
                            }
                            post { latestCallback(parsed, message) }
                        }
                    },
                    "CodeStudioBridge"
                )
            }
        },
        update = { webView ->
            val currentKey = "$nonce:${htmlDocument.hashCode()}"
            if (currentKey != lastLoadedKey) {
                lastLoadedKey = currentKey
                webView.loadDataWithBaseURL("https://pscode.local/", htmlDocument, "text/html", "UTF-8", null)
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedPythonRunner(
    runRequest: PythonRunRequest,
    onStatus: (String) -> Unit,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
    onFinished: (Int, Long) -> Unit,
    onInputPrompt: (String, JsPromptResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestStatus by rememberUpdatedState(onStatus)
    val latestStdout by rememberUpdatedState(onStdout)
    val latestStderr by rememberUpdatedState(onStderr)
    val latestFinished by rememberUpdatedState(onFinished)
    val latestPrompt by rememberUpdatedState(onInputPrompt)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPageReady by remember { mutableStateOf(false) }
    var lastDispatchedNonce by remember { mutableIntStateOf(0) }

    val bootstrapHtml = remember { buildPyodideRunnerHtml() }
    val harnessCode = remember { buildPythonHarnessCode() }

    LaunchedEffect(runRequest.nonce, isPageReady, webViewRef) {
        val webView = webViewRef ?: return@LaunchedEffect
        if (isPageReady && runRequest.nonce != lastDispatchedNonce) {
            lastDispatchedNonce = runRequest.nonce
            val quotedCode = JSONObject.quote(runRequest.code)
            val quotedFile = JSONObject.quote(runRequest.fileName)
            val quotedHarness = JSONObject.quote(harnessCode)
            webView.evaluateJavascript(
                "window.runUserPython($quotedCode, $quotedFile, ${runRequest.nonce}, $quotedHarness);",
                null
            )
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    allowFileAccess = false
                    allowContentAccess = false
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onJsPrompt(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        defaultValue: String?,
                        result: JsPromptResult?
                    ): Boolean {
                        if (result == null) return false
                        post { latestPrompt(message.orEmpty(), result) }
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        isPageReady = true
                    }
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onStatus(msg: String) {
                            post { latestStatus(msg) }
                        }

                        @JavascriptInterface
                        fun onStdout(text: String) {
                            post { latestStdout(text) }
                        }

                        @JavascriptInterface
                        fun onStderr(text: String) {
                            post { latestStderr(text) }
                        }

                        @JavascriptInterface
                        fun onFinished(nonce: Int, elapsedMs: Long) {
                            post { latestFinished(nonce, elapsedMs) }
                        }
                    },
                    "CodeStudioPyBridge"
                )
                loadDataWithBaseURL(
                    "https://cdn.jsdelivr.net/",
                    bootstrapHtml,
                    "text/html",
                    "UTF-8",
                    null
                )
                webViewRef = this
            }
        }
    )
}

private fun buildPyodideRunnerHtml(): String = """<!DOCTYPE html>
<html>
<head>
  <meta charset="UTF-8" />
  <script src="https://cdn.jsdelivr.net/pyodide/v0.26.4/full/pyodide.js"></script>
</head>
<body>
<script>
  (function() {
    var pyodideInstance = null;
    var initPromise = null;
    var activeNonce = 0;

    async function ensurePyodide() {
      if (pyodideInstance) return pyodideInstance;
      if (!initPromise) {
        CodeStudioPyBridge.onStatus("Loading Python 3 runtime (first run only)...");
        if (typeof loadPyodide !== "function") {
          throw new Error("Python runtime failed to load. Check internet connection or configure a Sandbox Runner URL in Settings.");
        }
        initPromise = loadPyodide({
          indexURL: "https://cdn.jsdelivr.net/pyodide/v0.26.4/full/"
        }).then(function(py) {
          pyodideInstance = py;
          return py;
        });
      }
      return await initPromise;
    }

    window.runUserPython = async function(code, fileName, nonce, harness) {
      activeNonce = nonce;
      var start = Date.now();
      try {
        var py = await ensurePyodide();
        if (activeNonce !== nonce) return;
        py.globals.set("__ps_user_code__", code);
        py.globals.set("__ps_file_name__", fileName || "main.py");
        await py.runPythonAsync(harness);
        CodeStudioPyBridge.onFinished(nonce, Date.now() - start);
      } catch (err) {
        initPromise = null;
        var msg = (err && err.message) ? err.message : String(err);
        CodeStudioPyBridge.onStderr(msg);
        CodeStudioPyBridge.onFinished(nonce, Date.now() - start);
      }
    };
  })();
</script>
</body>
</html>"""

private fun buildPythonHarnessCode(): String = """import builtins, js, sys, traceback

class _PsStream:
    def __init__(self, is_err=False):
        self.is_err = is_err
        self.buf = ""
    def write(self, s):
        if not s:
            return 0
        self.buf += str(s)
        while "\n" in self.buf:
            line, self.buf = self.buf.split("\n", 1)
            if self.is_err:
                js.CodeStudioPyBridge.onStderr(line)
            else:
                js.CodeStudioPyBridge.onStdout(line)
        return len(s)
    def flush(self):
        if self.buf:
            if self.is_err:
                js.CodeStudioPyBridge.onStderr(self.buf)
            else:
                js.CodeStudioPyBridge.onStdout(self.buf)
            self.buf = ""

_ps_out = _PsStream(False)
_ps_err = _PsStream(True)
_old_out, _old_err = sys.stdout, sys.stderr
_old_input = builtins.input
sys.stdout = _ps_out
sys.stderr = _ps_err

def _ps_input(prompt=""):
    p = str(prompt) if prompt is not None else ""
    if p:
        _ps_out.write(p)
        _ps_out.flush()
    val = js.window.prompt(p if p else "Enter input:")
    if val is None:
        raise EOFError("Input cancelled by user")
    _ps_out.write(val + "\n")
    return val

builtins.input = _ps_input

try:
    _ns = {"__name__": "__main__"}
    exec(compile(__ps_user_code__, __ps_file_name__, "exec"), _ns)
except SystemExit:
    pass
except Exception:
    traceback.print_exc()
finally:
    _ps_out.flush()
    _ps_err.flush()
    sys.stdout = _old_out
    sys.stderr = _old_err
    builtins.input = _old_input"""
