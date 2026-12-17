package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.CodeLanguage
import com.example.model.ProjectNode
import com.example.model.ProjectVersion
import com.example.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, language: CodeLanguage) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedLanguage by remember { mutableStateOf(CodeLanguage.HTML) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New PS Code Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Project Name") },
                    placeholder = { Text("e.g. Portfolio App") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(200) },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Primary Language",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CodeLanguage.ideCatalog.forEach { lang ->
                        FilterChip(
                            selected = selectedLanguage == lang,
                            onClick = { selectedLanguage = lang },
                            label = { Text(lang.compilerTitle) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, description, selectedLanguage) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_new_project_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreateNodeDialog(
    isFolder: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isFolder) "New Folder" else "New File") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(120) },
                label = { Text(if (isFolder) "Folder name" else "File name (e.g. main.py, app.js)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_node_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_new_node_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RenameNodeDialog(
    node: ProjectNode,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var name by remember(node.id) { mutableStateOf(node.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename ${if (node.folder) "Folder" else "File"}") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(120) },
                label = { Text("New name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onRename(name) },
                enabled = name.isNotBlank()
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun VersionHistoryDialog(
    versions: List<ProjectVersion>,
    onDismiss: () -> Unit,
    onCreateSnapshot: (label: String, summary: String) -> Unit,
    onRestoreVersion: (ProjectVersion) -> Unit
) {
    var label by remember { mutableStateOf("v${versions.size + 1}.0 Snapshot") }
    var summary by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Project Version History") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(100) },
                    label = { Text("Snapshot Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it.take(200) },
                    label = { Text("Change note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onCreateSnapshot(label, summary)
                        summary = ""
                    },
                    enabled = label.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_snapshot_button")
                ) {
                    Icon(Icons.Default.BookmarkAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Current Snapshot")
                }

                HorizontalDivider()

                if (versions.isEmpty()) {
                    Text(
                        text = "No snapshots saved yet. Save a version above to restore anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(versions, key = { it.id }) { ver ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ver.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val timeStr = ver.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
                                        Text(
                                            text = "${ver.fileCount} files • $timeStr",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (ver.summary.isNotBlank()) {
                                            Text(
                                                text = ver.summary,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onRestoreVersion(ver) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Restore, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Restore", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun IdeSettingsDialog(
    isDarkTheme: Boolean,
    fontSizeSp: Int,
    sandboxEndpointUrl: String,
    onDismiss: () -> Unit,
    onSaveSettings: (isDark: Boolean, fontSize: Int, sandboxUrl: String) -> Unit
) {
    var dark by remember(isDarkTheme) { mutableStateOf(isDarkTheme) }
    var fontSlider by remember(fontSizeSp) { mutableFloatStateOf(fontSizeSp.toFloat()) }
    var endpoint by remember(sandboxEndpointUrl) { mutableStateOf(sandboxEndpointUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("IDE Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Dark Theme", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "VS Code-inspired #0D1117 palette",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = dark,
                        onCheckedChange = { dark = it },
                        modifier = Modifier.testTag("theme_switch")
                    )
                }

                Column {
                    Text(
                        text = "Editor Font Size: ${fontSlider.toInt()} sp",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = fontSlider,
                        onValueChange = { fontSlider = it },
                        valueRange = 11f..22f,
                        steps = 10
                    )
                }

                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it.take(300) },
                    label = { Text("Custom Sandbox API URL (Optional)") },
                    placeholder = { Text("https://your-runner.example.com/execute") },
                    supportingText = {
                        Text("Optional: Leave blank to use the built-in Python 3, SQL, HTML/React, and cloud compiler engines for all 18 languages, or enter your own FastAPI / Piston endpoint.")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sandbox_url_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveSettings(dark, fontSlider.toInt(), endpoint) },
                modifier = Modifier.testTag("save_settings_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun UserProfileDialog(
    profile: UserProfile?,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhotoUrl: String,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    val name = profile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName
    val email = profile?.email?.takeIf { it.isNotBlank() } ?: fallbackEmail
    val photo = profile?.photoUrl?.takeIf { it.isNotBlank() } ?: fallbackPhotoUrl

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Developer Account") },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (photo.isNotBlank()) {
                    AsyncImage(
                        model = photo,
                        contentDescription = "Profile photo",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (email.isNotBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Cloud Firestore Sync Active",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sign Out")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
