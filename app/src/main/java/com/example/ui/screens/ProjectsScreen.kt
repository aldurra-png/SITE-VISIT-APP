package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ProjectEntity
import com.example.ui.components.EmptyStateBox
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ltr

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    activeProjectId: String?,
    strings: AppStrings,
    onSelectActive: (String) -> Unit,
    onCreateProject: () -> Unit,
    onEditProject: (ProjectEntity) -> Unit,
    onToggleArchive: (String, Boolean) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }

    val filtered = remember(projects, query, showArchived) {
        projects.filter { p ->
            (showArchived || !p.archived) &&
                (query.isBlank() || p.projectCode.contains(query, true) || p.name.contains(query, true) || p.location.contains(query, true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.projects, style = MaterialTheme.typography.headlineMedium)
            Button(
                onClick = onCreateProject,
                modifier = Modifier.heightIn(min = 48.dp).testTag("create_project_button")
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp))
                Text(strings.createProject)
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.search) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
        )
        Spacer(Modifier.height(8.dp))
        FilterChip(
            selected = showArchived,
            onClick = { showArchived = !showArchived },
            label = { Text(strings.showArchived) },
            modifier = Modifier.heightIn(min = 48.dp)
        )
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateBox(
                icon = Icons.Outlined.Business,
                title = strings.projects,
                body = strings.noProjectsYet,
                actionLabel = strings.createProject,
                onAction = onCreateProject
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.id }) { proj ->
                    val isActive = proj.id == activeProjectId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectActive(proj.id) },
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            if (isActive) 1.5.dp else 1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(ltr(proj.projectCode), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    if (isActive) {
                                        Text(
                                            if (strings.isAr) "• نشط" else "• Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (proj.archived) {
                                        Text(
                                            if (strings.isAr) "• مؤرشف" else "• Archived",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(proj.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                if (proj.location.isNotBlank()) {
                                    Text(proj.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val parties = listOfNotNull(
                                    proj.ownerName.takeIf { it.isNotBlank() },
                                    proj.mainContractor.takeIf { it.isNotBlank() }
                                )
                                if (parties.isNotEmpty()) {
                                    Text(parties.joinToString(" • "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { onEditProject(proj) }) {
                                Icon(Icons.Outlined.Edit, contentDescription = strings.editProject, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { onToggleArchive(proj.id, !proj.archived) }) {
                                Icon(
                                    if (proj.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                    contentDescription = if (proj.archived) strings.unarchive else strings.archive,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
