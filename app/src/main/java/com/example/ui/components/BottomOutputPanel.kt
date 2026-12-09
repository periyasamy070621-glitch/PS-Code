package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.ConsoleEntry
import com.example.model.ConsoleLevel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSyntaxColors
import com.example.viewmodel.BottomPanelTab

@Composable
fun BottomOutputPanel(
    isExpanded: Boolean,
    activeTab: BottomPanelTab,
    webPreviewHtml: String?,
    webPreviewNonce: Int,
    consoleEntries: List<ConsoleEntry>,
    requiresSandboxConfig: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectTab: (BottomPanelTab) -> Unit,
    onRefreshPreview: () -> Unit,
    onClearConsole: () -> Unit,
    onWebConsoleMessage: (ConsoleLevel, String) -> Unit,
    onAskAiToFix: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val syntaxColors = LocalSyntaxColors.current
    val hasErrors = consoleEntries.any { it.level == ConsoleLevel.ERROR }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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

            AnimatedVisibility(visible = isExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .background(syntaxColors.terminalBackground)
                ) {
                    when (activeTab) {
                        BottomPanelTab.PREVIEW -> {
                            if (webPreviewHtml == null) {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Tap Run on an HTML, CSS, or JavaScript file to launch the sandboxed live preview.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                                                text = "Connect an isolated FastAPI or Piston v2 Sandbox URL to execute Python/C/C++/Java.",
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

                                if (consoleEntries.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().padding(20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Console output and runtime errors will appear here.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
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
                        // Keep preview strictly sandboxed to the generated document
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
                webView.loadDataWithBaseURL(null, htmlDocument, "text/html", "UTF-8", null)
            }
        }
    )
}
