package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DocType
import com.example.data.ProjectEntity
import com.example.data.ReportEntity
import com.example.data.ReportStatus
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.ReportStatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ltr

@Composable
fun ReportsScreen(
    reports: List<ReportEntity>,
    projects: List<ProjectEntity>,
    strings: AppStrings,
    onOpenReport: (String) -> Unit,
    onPreviewPdf: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onCreateRevision: (String) -> Unit,
    onDeleteDraft: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<DocType?>(null) }
    var filterStatus by remember { mutableStateOf<ReportStatus?>(null) }

    val filtered = remember(reports, projects, query, filterType, filterStatus) {
        reports.filter { r ->
            val proj = projects.firstOrNull { it.id == r.projectId }
            (filterType == null || r.docType == filterType!!.name) &&
                (filterStatus == null || r.status == filterStatus!!.name) &&
                (query.isBlank() ||
                    r.referenceCode.contains(query, true) ||
                    r.eventDateIso.contains(query, true) ||
                    (proj?.projectCode?.contains(query, true) == true) ||
                    (proj?.name?.contains(query, true) == true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(strings.reports, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.search) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("reports_search_input")
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterType == DocType.SVR,
                onClick = { filterType = if (filterType == DocType.SVR) null else DocType.SVR },
                label = { Text("SVR") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = filterType == DocType.MOM,
                onClick = { filterType = if (filterType == DocType.MOM) null else DocType.MOM },
                label = { Text("MOM") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = filterStatus == ReportStatus.DRAFT,
                onClick = { filterStatus = if (filterStatus == ReportStatus.DRAFT) null else ReportStatus.DRAFT },
                label = { Text(strings.draftBadge) },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = filterStatus == ReportStatus.ISSUED,
                onClick = { filterStatus = if (filterStatus == ReportStatus.ISSUED) null else ReportStatus.ISSUED },
                label = { Text(strings.issuedBadge) },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = filterStatus == ReportStatus.SAMPLE,
                onClick = { filterStatus = if (filterStatus == ReportStatus.SAMPLE) null else ReportStatus.SAMPLE },
                label = { Text(strings.sampleBadge) },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateBox(
                icon = Icons.Outlined.Description,
                title = strings.reports,
                body = if (strings.isAr) "لا توجد تقارير تطابق البحث." else "No reports match your search or filters."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.id }) { report ->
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
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ltr(report.referenceCode), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${strings.docTypeLabel(DocType.valueOf(report.docType))} • ${proj?.name.orEmpty()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                ReportStatusBadge(status, strings)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${ltr(report.eventDateDubai)} • ${ltr(report.outputLanguage)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    IconButton(onClick = { onPreviewPdf(report.id) }) {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = strings.previewPdfAction, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onDuplicate(report.id) }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = strings.duplicate, modifier = Modifier.size(20.dp))
                                    }
                                    if (status == ReportStatus.ISSUED) {
                                        IconButton(onClick = { onCreateRevision(report.id) }) {
                                            Icon(Icons.Outlined.History, contentDescription = strings.createRevision, modifier = Modifier.size(20.dp))
                                        }
                                    } else {
                                        IconButton(onClick = { onDeleteDraft(report.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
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
