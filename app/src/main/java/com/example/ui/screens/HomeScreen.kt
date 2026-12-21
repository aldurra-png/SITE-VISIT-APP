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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DocType
import com.example.data.ProjectEntity
import com.example.data.ReportEntity
import com.example.data.ReportStatus
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.ProjectPickerSheet
import com.example.ui.components.ReportStatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ltr
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg

@Composable
fun HomeScreen(
    projects: List<ProjectEntity>,
    reports: List<ReportEntity>,
    activeProjectId: String?,
    isSampleSandbox: Boolean,
    strings: AppStrings,
    onSelectProject: (String) -> Unit,
    onCreateProjectClick: () -> Unit,
    onStartReport: (projectId: String, docType: DocType) -> Unit,
    onOpenReport: (String) -> Unit
) {
    val activeProjects = remember(projects) { projects.filter { !it.archived } }
    val activeProject = remember(activeProjects, activeProjectId) {
        activeProjects.firstOrNull { it.id == activeProjectId } ?: activeProjects.firstOrNull()
    }
    val latestDraft = remember(reports) {
        reports.firstOrNull { it.status == ReportStatus.DRAFT.name || it.status == ReportStatus.SAMPLE.name }
    }
    var showPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isSampleSandbox) {
            item {
                Surface(
                    color = AmberWarningBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.sampleNoticeBanner,
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberWarning,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Active project card with quick switch
        item {
            if (activeProject == null) {
                EmptyStateBox(
                    icon = Icons.Outlined.Business,
                    title = strings.activeProject,
                    body = strings.noProjectsYet,
                    actionLabel = strings.createProject,
                    onAction = onCreateProjectClick
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.activeProject,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { showPicker = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("switch_project_button")
                            ) {
                                Icon(Icons.Outlined.SwapHoriz, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(strings.switchProject)
                            }
                        }
                        Text(
                            text = ltr(activeProject.projectCode),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = activeProject.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (activeProject.location.isNotBlank()) {
                            Text(
                                text = activeProject.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Two primary actions: New site visit & Meeting minutes
        if (activeProject != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { onStartReport(activeProject.id, DocType.SVR) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 72.dp)
                            .testTag("new_svr_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.AddAPhoto, null, Modifier.size(22.dp))
                            Text(strings.newSiteVisit, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    OutlinedButton(
                        onClick = { onStartReport(activeProject.id, DocType.MOM) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 72.dp)
                            .testTag("new_mom_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Groups, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.secondary)
                            Text(strings.newMeetingMinutes, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Resume latest draft shortcut
        if (latestDraft != null) {
            item {
                val status = ReportStatus.entries.firstOrNull { it.name == latestDraft.status } ?: ReportStatus.DRAFT
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenReport(latestDraft.id) }
                        .testTag("resume_draft_card"),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.EditNote, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.secondary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.resumeDraft, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Text(ltr(latestDraft.referenceCode), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${strings.docTypeLabel(DocType.valueOf(latestDraft.docType))} • ${ltr(latestDraft.eventDateDubai)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ReportStatusBadge(status, strings)
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }

        item {
            Text(
                text = strings.recentDocuments,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (reports.isEmpty()) {
            item {
                EmptyStateBox(
                    icon = Icons.Outlined.Description,
                    title = if (strings.isAr) "لا توجد تقارير بعد" else "No documents yet",
                    body = if (strings.isAr) "ابدأ زيارة موقع أو محضر اجتماع من الأزرار بالأعلى." else "Start a site visit report or meeting minutes using the buttons above."
                )
            }
        } else {
            items(reports.take(10), key = { it.id }) { report ->
                val proj = projects.firstOrNull { it.id == report.projectId }
                val status = ReportStatus.entries.firstOrNull { it.name == report.status } ?: ReportStatus.DRAFT
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenReport(report.id) },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(ltr(report.referenceCode), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    ltr(report.outputLanguage),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                "${strings.docTypeLabel(DocType.valueOf(report.docType))}" + (proj?.let { " • ${it.name}" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(ltr(report.eventDateDubai), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        ReportStatusBadge(status, strings)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showPicker) {
        ProjectPickerSheet(
            projects = projects,
            activeProjectId = activeProject?.id,
            strings = strings,
            onSelect = { onSelectProject(it.id) },
            onCreateNew = onCreateProjectClick,
            onDismiss = { showPicker = false }
        )
    }
}
