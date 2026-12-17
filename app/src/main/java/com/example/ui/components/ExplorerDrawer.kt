package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.ProjectNode

@Composable
fun ExplorerDrawer(
    projects: List<CodeProject>,
    activeProject: CodeProject?,
    files: List<ProjectNode>,
    activeFileId: String?,
    onSelectProject: (String) -> Unit,
    onSelectCompiler: (CodeLanguage) -> Unit,
    onNewProjectClick: () -> Unit,
    onDeleteProjectClick: (CodeProject) -> Unit,
    onOpenFile: (String) -> Unit,
    onNewFileClick: (parentFolderId: String) -> Unit,
    onNewFolderClick: (parentFolderId: String) -> Unit,
    onRenameNodeClick: (ProjectNode) -> Unit,
    onDeleteNodeClick: (ProjectNode) -> Unit,
    onOpenHistoryClick: () -> Unit,
    onExportProjectClick: () -> Unit,
    onImportProjectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var projectMenuOpen by remember { mutableStateOf(false) }
    var compilersExpanded by remember { mutableStateOf(true) }
    var filesExpanded by remember { mutableStateOf(true) }
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "EXPLORER",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = { onNewFileClick("") },
                        enabled = activeProject != null,
                        modifier = Modifier.testTag("new_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.NoteAdd,
                            contentDescription = "New File",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onNewFolderClick("") },
                        enabled = activeProject != null,
                        modifier = Modifier.testTag("new_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = "New Folder",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Project Switcher Card
            Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { projectMenuOpen = true }
                        .testTag("drawer_project_switcher")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeProject?.name ?: "No Project Selected",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeProject?.resolvedLanguage()?.compilerTitle ?: "Choose a compiler below",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = "Switch project",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                DropdownMenu(
                    expanded = projectMenuOpen,
                    onDismissRequest = { projectMenuOpen = false }
                ) {
                    projects.forEach { proj ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(proj.resolvedLanguage().badgeColorHex))
                                    )
                                    Text(
                                        text = proj.name,
                                        fontWeight = if (proj.id == activeProject?.id) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            },
                            trailingIcon = {
                                if (projects.size > 1) {
                                    IconButton(
                                        onClick = {
                                            projectMenuOpen = false
                                            onDeleteProjectClick(proj)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete project ${proj.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            onClick = {
                                projectMenuOpen = false
                                onSelectProject(proj.id)
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("New Project...") },
                        leadingIcon = { Icon(Icons.Default.Add, null) },
                        onClick = {
                            projectMenuOpen = false
                            onNewProjectClick()
                        }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            val flattenedTree = remember(files, expandedFolders.toMap()) {
                buildFlattenedTree(files, expandedFolders)
            }
            val activeLang = activeProject?.resolvedLanguage()

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                // Compilers & Editors Section (All 18)
                item(key = "section_compilers_header") {
                    DrawerSectionHeader(
                        title = "COMPILERS & EDITORS (${CodeLanguage.ideCatalog.size})",
                        expanded = compilersExpanded,
                        onToggle = { compilersExpanded = !compilersExpanded },
                        modifier = Modifier.testTag("compilers_section_header")
                    )
                }

                if (compilersExpanded) {
                    items(CodeLanguage.ideCatalog, key = { "compiler_${it.name}" }) { lang ->
                        val isSelected = activeLang == lang
                        CompilerCatalogRow(
                            language = lang,
                            isSelected = isSelected,
                            onClick = { onSelectCompiler(lang) }
                        )
                    }
                }

                item(key = "section_divider") {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                // Workspace Files Section
                item(key = "section_files_header") {
                    DrawerSectionHeader(
                        title = "WORKSPACE FILES (${files.count { !it.folder }})",
                        expanded = filesExpanded,
                        onToggle = { filesExpanded = !filesExpanded },
                        modifier = Modifier.testTag("files_section_header")
                    )
                }

                if (filesExpanded) {
                    if (flattenedTree.isEmpty()) {
                        item(key = "empty_files_hint") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "No files yet. Tap + above to create one.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(flattenedTree, key = { it.node.id }) { item ->
                            ExplorerTreeRow(
                                node = item.node,
                                depth = item.depth,
                                isExpanded = expandedFolders[item.node.id] ?: true,
                                isSelected = item.node.id == activeFileId,
                                onClick = {
                                    if (item.node.folder) {
                                        val curr = expandedFolders[item.node.id] ?: true
                                        expandedFolders[item.node.id] = !curr
                                    } else {
                                        onOpenFile(item.node.id)
                                    }
                                },
                                onNewFileInside = { onNewFileClick(item.node.id) },
                                onNewFolderInside = { onNewFolderClick(item.node.id) },
                                onRename = { onRenameNodeClick(item.node) },
                                onDelete = { onDeleteNodeClick(item.node) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Workspace Actions Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenHistoryClick,
                    enabled = activeProject != null,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("history_drawer_button")
                ) {
                    Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Version History", style = MaterialTheme.typography.labelMedium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onImportProjectClick,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("import_project_button")
                    ) {
                        Icon(Icons.Default.FileUpload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onExportProjectClick,
                        enabled = activeProject != null,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_project_button")
                    ) {
                        Icon(Icons.Default.FileDownload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Code,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun CompilerCatalogRow(
    language: CodeLanguage,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val badgeColor = Color(language.badgeColorHex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("compiler_item_${language.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = badgeColor.copy(alpha = 0.18f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
            modifier = Modifier.width(46.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Text(
                    text = ".${language.extension}",
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = language.compilerTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Active compiler",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private data class TreeRowItem(val node: ProjectNode, val depth: Int)

private fun buildFlattenedTree(
    nodes: List<ProjectNode>,
    expandedFolders: Map<String, Boolean>
): List<TreeRowItem> {
    val byParent = nodes.groupBy { it.parentId }
    val result = mutableListOf<TreeRowItem>()

    fun traverse(parentId: String, depth: Int) {
        val children = byParent[parentId].orEmpty()
            .sortedWith(compareByDescending<ProjectNode> { it.folder }.thenBy { it.name.lowercase() })
        children.forEach { node ->
            result.add(TreeRowItem(node, depth))
            if (node.folder && (expandedFolders[node.id] ?: true)) {
                traverse(node.id, depth + 1)
            }
        }
    }

    // Root nodes + any orphan nodes whose parentId doesn't exist
    val allIds = nodes.map { it.id }.toSet()
    val roots = nodes.filter { it.parentId.isBlank() || it.parentId !in allIds }
        .sortedWith(compareByDescending<ProjectNode> { it.folder }.thenBy { it.name.lowercase() })

    roots.forEach { root ->
        result.add(TreeRowItem(root, 0))
        if (root.folder && (expandedFolders[root.id] ?: true)) {
            traverse(root.id, 1)
        }
    }
    return result
}

@Composable
private fun ExplorerTreeRow(
    node: ProjectNode,
    depth: Int,
    isExpanded: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onNewFileInside: () -> Unit,
    onNewFolderInside: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(start = (12 + depth * 16).dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (node.folder) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                contentDescription = "Folder",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(node.resolvedLanguage().badgeColorHex))
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(Modifier.width(8.dp))
        Text(
            text = node.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Box {
            IconButton(
                onClick = { menuOpen = true }
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Options for ${node.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                if (node.folder) {
                    DropdownMenuItem(
                        text = { Text("New File Inside") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, null) },
                        onClick = {
                            menuOpen = false
                            onNewFileInside()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("New Folder Inside") },
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, null) },
                        onClick = {
                            menuOpen = false
                            onNewFolderInside()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                    onClick = {
                        menuOpen = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.DeleteOutline,
                            null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}
