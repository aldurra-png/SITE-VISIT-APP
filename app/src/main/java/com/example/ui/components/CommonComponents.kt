package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.OfficeEngineerProfile
import com.example.data.ProjectEntity
import com.example.data.ReportStatus
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ltr
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg

@Composable
fun ReportStatusBadge(status: ReportStatus, strings: AppStrings) {
    val (bg, fg, label) = when (status) {
        ReportStatus.SAMPLE -> Triple(AmberWarningBg, AmberWarning, strings.sampleBadge)
        ReportStatus.ISSUED -> Triple(StatusGreenBg, StatusGreen, strings.issuedBadge)
        ReportStatus.DRAFT -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, strings.draftBadge)
    }
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (status == ReportStatus.ISSUED) {
                Icon(Icons.Outlined.CheckCircle, null, Modifier.size(14.dp), tint = fg)
            } else if (status == ReportStatus.SAMPLE) {
                Icon(Icons.Outlined.WarningAmber, null, Modifier.size(14.dp), tint = fg)
            } else {
                Icon(Icons.Outlined.Description, null, Modifier.size(14.dp), tint = fg)
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun EmptyStateBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectPickerSheet(
    projects: List<ProjectEntity>,
    activeProjectId: String?,
    strings: AppStrings,
    onSelect: (ProjectEntity) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.switchProject, style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { onDismiss(); onCreateNew() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(strings.createProject)
                }
            }
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(projects.filter { !it.archived }, key = { it.id }) { proj ->
                    val isSelected = proj.id == activeProjectId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(proj); onDismiss() },
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                ltr(proj.projectCode),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                proj.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (proj.location.isNotBlank()) {
                                Text(
                                    proj.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectEditorDialog(
    initial: ProjectEntity?,
    strings: AppStrings,
    onSave: (code: String, name: String, location: String, plot: String, owner: String, contractor: String, consultant: String, engineer: String, desc: String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf(initial?.projectCode ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var plot by remember { mutableStateOf(initial?.plotNumber ?: "") }
    var owner by remember { mutableStateOf(initial?.ownerName ?: "") }
    var contractor by remember { mutableStateOf(initial?.mainContractor ?: "") }
    var consultant by remember { mutableStateOf(initial?.consultantName ?: "Al Durra Engineering Consultants") }
    var engineer by remember { mutableStateOf(initial?.assignedEngineer ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.createProject else strings.editProject) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it; showError = false },
                    label = { Text(if (strings.isAr) "كود المشروع *" else "Project code *") },
                    singleLine = true,
                    isError = showError && code.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("project_code_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; showError = false },
                    label = { Text(if (strings.isAr) "اسم المشروع *" else "Project name *") },
                    singleLine = true,
                    isError = showError && name.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("project_name_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text(if (strings.isAr) "الموقع (اختياري)" else "Location (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = plot,
                    onValueChange = { plot = it },
                    label = { Text(if (strings.isAr) "رقم القطعة (اختياري)" else "Plot number (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text(if (strings.isAr) "المالك (اختياري)" else "Owner (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contractor,
                    onValueChange = { contractor = it },
                    label = { Text(if (strings.isAr) "المقاول الرئيسي (اختياري)" else "Main contractor (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = consultant,
                    onValueChange = { consultant = it },
                    label = { Text(if (strings.isAr) "الاستشاري (اختياري)" else "Consultant (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = engineer,
                    onValueChange = { engineer = it },
                    label = { Text(if (strings.isAr) "المهندس المسؤول (اختياري)" else "Assigned engineer (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(if (strings.isAr) "وصف مختصر (اختياري)" else "Description (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (code.isBlank() || name.isBlank()) showError = true
                    else onSave(code.trim(), name.trim(), location.trim(), plot.trim(), owner.trim(), contractor.trim(), consultant.trim(), engineer.trim(), desc.trim())
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("project_save_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(strings.cancel) }
        }
    )
}

@Composable
fun OfficeProfileDialog(
    initial: OfficeEngineerProfile,
    strings: AppStrings,
    onPickLogo: () -> Unit,
    onOpenSignature: () -> Unit,
    onSave: (OfficeEngineerProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var engName by remember { mutableStateOf(initial.engineerName) }
    var engTitle by remember { mutableStateOf(initial.engineerTitle) }
    var compEn by remember { mutableStateOf(initial.companyNameEn) }
    var compAr by remember { mutableStateOf(initial.companyNameAr) }
    var contact by remember { mutableStateOf(initial.companyContact) }
    var footer by remember { mutableStateOf(initial.companyFooter) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.officeProfile) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = engName, onValueChange = { engName = it }, label = { Text(if (strings.isAr) "اسم المهندس" else "Engineer name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = engTitle, onValueChange = { engTitle = it }, label = { Text(if (strings.isAr) "المسمى الوظيفي" else "Engineer title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = compEn, onValueChange = { compEn = it }, label = { Text(if (strings.isAr) "اسم المكتب (EN)" else "Company name (EN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = compAr, onValueChange = { compAr = it }, label = { Text(if (strings.isAr) "اسم المكتب (AR)" else "Company name (AR)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text(if (strings.isAr) "بيانات التواصل (اختياري)" else "Contact details (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text(if (strings.isAr) "تذييل PDF (اختياري)" else "PDF footer line (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPickLogo, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(if (strings.isAr) "اختيار شعار" else "Pick logo")
                    }
                    OutlinedButton(onClick = onOpenSignature, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(if (strings.isAr) "توقيع" else "Signature")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            engineerName = engName.trim(),
                            engineerTitle = engTitle.trim(),
                            companyNameEn = compEn.trim(),
                            companyNameAr = compAr.trim(),
                            companyContact = contact.trim(),
                            companyFooter = footer.trim()
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(strings.cancel) }
        }
    )
}

@Composable
fun SignaturePadDialog(
    strings: AppStrings,
    onSaveBitmap: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 260)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (strings.isAr) "توقيع المهندس" else "Engineer signature") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (strings.isAr) "ارسم توقيعك باليد. يُستخدم فقط عند موافقتك الصريحة عند إصدار التقرير."
                    else "Draw your signature below. It is only included in a PDF when explicitly confirmed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset -> currentStroke = listOf(offset) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                },
                                onDragEnd = {
                                    if (currentStroke.size > 1) strokes.add(currentStroke)
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    ComposeCanvas(modifier = Modifier.matchParentSize()) {
                        (strokes + listOf(currentStroke)).forEach { pts ->
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(
                                    path,
                                    color = Color(0xFF102338),
                                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
                TextButton(
                    onClick = { strokes.clear(); currentStroke = emptyList() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(if (strings.isAr) "مسح" else "Clear") }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bmp = Bitmap.createBitmap(
                        canvasSize.width.coerceAtLeast(300),
                        canvasSize.height.coerceAtLeast(160),
                        Bitmap.Config.ARGB_8888
                    )
                    val c = Canvas(bmp)
                    c.drawColor(AndroidColor.TRANSPARENT)
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFF102338.toInt()
                        strokeWidth = 6f
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    strokes.forEach { pts ->
                        for (i in 0 until pts.size - 1) {
                            c.drawLine(pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y, p)
                        }
                    }
                    onSaveBitmap(bmp)
                },
                enabled = strokes.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(strings.cancel) }
        }
    )
}
