package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.ai.AiWritingGuard
import com.example.data.AttendeeEntity
import com.example.data.DocType
import com.example.data.ItemPriority
import com.example.data.ItemStatus
import com.example.data.ItemType
import com.example.data.MediaEntity
import com.example.data.OutputLanguage
import com.example.data.ReportBundle
import com.example.data.ReportEntity
import com.example.data.ReportItemEntity
import com.example.data.ReportStatus
import com.example.data.SiteTrades
import com.example.data.TemplateEntity
import com.example.ui.components.ReportStatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ltr
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import org.json.JSONArray
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportEditorScreen(
    bundle: ReportBundle,
    templates: List<TemplateEntity>,
    openProjectItems: List<ReportItemEntity>,
    autosaveLabel: String?,
    hasSignature: Boolean,
    strings: AppStrings,
    onBack: () -> Unit,
    onUpdateHeader: ((ReportEntity) -> ReportEntity) -> Unit,
    onSwitchLanguageOfferTranslate: (OutputLanguage) -> Unit,
    onAddManualItem: (ItemType, String, String, String, String, String, String, String, String?, ItemStatus) -> Unit,
    onSaveItem: (ReportItemEntity) -> Unit,
    onDeleteItem: (ReportItemEntity) -> Unit,
    onDuplicateItem: (ReportItemEntity) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onSplitItem: (ReportItemEntity, String, String) -> Unit,
    onMergeWithNext: (ReportItemEntity) -> Unit,
    onAddFromTemplate: (TemplateEntity) -> Unit,
    onRequestOpenItems: () -> Unit,
    onLinkOpenItem: (ReportItemEntity) -> Unit,
    onAddAttendee: (String, String, String) -> Unit,
    onDeleteAttendee: (AttendeeEntity) -> Unit,
    onLaunchCameraForReport: (itemId: String?) -> Unit,
    onLaunchPickerForReport: (itemId: String?) -> Unit,
    onOpenPhotoAnnotation: (MediaEntity) -> Unit,
    onOpenVoiceWorkbench: () -> Unit,
    onPreviewPdf: () -> Unit,
    onIssueReport: (includeSignature: Boolean) -> Unit,
    onCreateRevision: () -> Unit
) {
    BackHandler(onBack = onBack)

    val report = bundle.report
    val isIssued = report.status == ReportStatus.ISSUED.name
    val isMom = report.docType == DocType.MOM.name
    val outLang = OutputLanguage.entries.firstOrNull { it.name == report.outputLanguage } ?: OutputLanguage.EN
    val isOutAr = outLang == OutputLanguage.AR
    val status = ReportStatus.entries.firstOrNull { it.name == report.status } ?: ReportStatus.DRAFT

    var editingItem by remember { mutableStateOf<ReportItemEntity?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showLinkOpenSheet by remember { mutableStateOf(false) }
    var showAddAttendeeDialog by remember { mutableStateOf(false) }
    var showIssueDialog by remember { mutableStateOf(false) }
    var showPhotoSourceForItem by remember { mutableStateOf<Pair<Boolean, String?>>(false to null) }
    var showTranslateDialog by remember { mutableStateOf<OutputLanguage?>(null) }
    var showSplitDialog by remember { mutableStateOf<ReportItemEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = strings.close)
                    }
                },
                title = {
                    Column {
                        Text(ltr(report.referenceCode), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.docTypeLabel(DocType.valueOf(report.docType)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (autosaveLabel != null) {
                                Text(
                                    "• " + if (autosaveLabel == "saving") strings.savingLabel else strings.savedLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (!isIssued) {
                        IconButton(onClick = { showIssueDialog = true }, modifier = Modifier.testTag("editor_issue_button")) {
                            Icon(Icons.Outlined.Verified, contentDescription = strings.issueReport, tint = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        TextButton(onClick = onCreateRevision, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(strings.createRevision)
                        }
                    }
                }
            )
        },
        bottomBar = {
            // Sticky one-hand bottom bar
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isIssued) {
                        BottomBarAction(Icons.Outlined.AddAPhoto, strings.photoAction, "editor_photo_button") {
                            showPhotoSourceForItem = true to null
                        }
                        BottomBarAction(Icons.Outlined.Mic, strings.voiceAction, "editor_voice_button") {
                            onOpenVoiceWorkbench()
                        }
                        BottomBarAction(Icons.Outlined.Add, strings.addNoteAction, "editor_add_note_button") {
                            showAddSheet = true
                        }
                    }
                    Button(
                        onClick = onPreviewPdf,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("editor_preview_pdf_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.previewPdfAction)
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header badges + independent EN / AR output language switcher
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ReportStatusBadge(status, strings)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = outLang == OutputLanguage.EN,
                                    onClick = {
                                        if (!isIssued && outLang != OutputLanguage.EN) showTranslateDialog = OutputLanguage.EN
                                    },
                                    label = { Text("EN") },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("report_lang_en_chip")
                                )
                                FilterChip(
                                    selected = outLang == OutputLanguage.AR,
                                    onClick = {
                                        if (!isIssued && outLang != OutputLanguage.AR) showTranslateDialog = OutputLanguage.AR
                                    },
                                    label = { Text("العربية") },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("report_lang_ar_chip")
                                )
                            }
                        }

                        if (report.translationNeedsReview) {
                            Surface(color = AmberWarningBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.Translate, null, Modifier.size(16.dp), tint = AmberWarning)
                                    Text(
                                        if (strings.isAr) "مسودة مترجمة — راجع جميع البنود والأرقام قبل الإصدار."
                                        else "Translated draft — verify wording and numbers before issuing.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberWarning
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = report.eventDateDubai,
                            onValueChange = { v -> onUpdateHeader { it.copy(eventDateDubai = v) } },
                            enabled = !isIssued,
                            label = { Text(if (strings.isAr) "التاريخ والوقت (دبي)" else "Date & time (Dubai)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = report.location,
                            onValueChange = { v -> onUpdateHeader { it.copy(location = v) } },
                            enabled = !isIssued,
                            label = { Text(if (strings.isAr) "الموقع" else "Location") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = report.purpose,
                            onValueChange = { v -> onUpdateHeader { it.copy(purpose = v) } },
                            enabled = !isIssued,
                            label = { Text(if (strings.isAr) "الغرض" else "Purpose") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = if (isOutAr) report.summaryAr else report.summaryEn,
                            onValueChange = { v ->
                                onUpdateHeader {
                                    if (isOutAr) it.copy(summaryAr = v) else it.copy(summaryEn = v)
                                }
                            },
                            enabled = !isIssued,
                            label = { Text(if (strings.isAr) "ملخص تنفيذي قصير (${outLang.name})" else "Executive summary (${outLang.name})") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (isMom) {
                            OutlinedTextField(
                                value = report.nextMeetingDate,
                                onValueChange = { v -> onUpdateHeader { it.copy(nextMeetingDate = v) } },
                                enabled = !isIssued,
                                label = { Text(if (strings.isAr) "الاجتماع القادم (اختياري)" else "Next meeting (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Quick utility row (Templates & Link open item)
            if (!isIssued) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isMom) {
                            OutlinedButton(
                                onClick = { showTemplatesSheet = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("editor_templates_button")
                            ) {
                                Icon(Icons.Outlined.BookmarkBorder, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.templatesAction)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onRequestOpenItems()
                                showLinkOpenSheet = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("editor_link_open_button")
                        ) {
                            Icon(Icons.Outlined.Link, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isAr) "ربط بند مفتوح" else "Link open item")
                        }
                    }
                }
            }

            // MOM Attendees section
            if (isMom) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (strings.isAr) "الحضور (${bundle.attendees.size})" else "Attendees (${bundle.attendees.size})", style = MaterialTheme.typography.titleSmall)
                                if (!isIssued) {
                                    TextButton(onClick = { showAddAttendeeDialog = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Icon(Icons.Outlined.PersonAdd, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (strings.isAr) "إضافة" else "Add")
                                    }
                                }
                            }
                            bundle.attendees.forEach { att ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(att.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(listOf(att.company, att.role).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (!isIssued) {
                                        IconButton(onClick = { onDeleteAttendee(att) }) {
                                            Icon(Icons.Outlined.DeleteOutline, strings.delete, Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Items heading
            item {
                Text(
                    if (isMom) {
                        if (strings.isAr) "بنود الاجتماع (${bundle.items.size})" else "Meeting items (${bundle.items.size})"
                    } else {
                        if (strings.isAr) "الملاحظات (${bundle.items.size})" else "Observations (${bundle.items.size})"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            itemsIndexed(bundle.items, key = { _, it -> it.id }) { idx, item ->
                val photos = bundle.media.filter { it.itemId == item.id }
                val itemType = ItemType.entries.firstOrNull { it.name == item.itemType } ?: ItemType.OBSERVATION
                val itemStatus = ItemStatus.entries.firstOrNull { it.name == item.status } ?: ItemStatus.OPEN
                val rawFlags = runCatching {
                    val arr = JSONArray(item.reviewFlagsJson)
                    (0 until arr.length()).map { arr.getString(it) }
                }.getOrDefault(emptyList())

                val title = (if (isOutAr) item.titleAr.ifBlank { item.titleEn } else item.titleEn.ifBlank { item.titleAr })
                    .ifBlank { if (isOutAr) "بند ${item.stableNumber}" else "Item ${item.stableNumber}" }
                val body = if (isOutAr) item.bodyAr.ifBlank { item.bodyEn } else item.bodyEn.ifBlank { item.bodyAr }
                val action = if (isOutAr) item.actionAr.ifBlank { item.actionEn } else item.actionEn.ifBlank { item.actionAr }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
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
                            Text(
                                "${item.stableNumber}.  $title",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (item.aiApproved) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = "Approved", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = if (itemType == ItemType.PENDING_PROPOSAL) AmberWarningBg else MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    strings.itemTypeLabel(itemType),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (itemType == ItemType.PENDING_PROPOSAL) AmberWarning else MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(strings.itemStatusLabel(itemStatus), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (item.trade.isNotBlank()) {
                                Text("• ${strings.tradeLabel(item.trade)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (!item.linkedFromRefLabel.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.Link, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    (if (strings.isAr) "متابعة للبند: " else "Follow-up: ") + ltr(item.linkedFromRefLabel),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (body.isNotBlank()) {
                            Text(body, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (action.isNotBlank()) {
                            Text(
                                (if (strings.isAr) "الإجراء: " else "Action: ") + action,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (item.responsibleParty.isNotBlank() || item.dueText.isNotBlank()) {
                            Text(
                                listOfNotNull(
                                    item.responsibleParty.takeIf { it.isNotBlank() },
                                    item.confirmedDate.ifBlank { item.dueText }.takeIf { it.isNotBlank() }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (rawFlags.isNotEmpty() && !isIssued) {
                            Surface(color = AmberWarningBg, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    AiWritingGuard.formatFlagsForDisplay(rawFlags, strings.isAr).forEach { flagText ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.WarningAmber, null, Modifier.size(14.dp), tint = AmberWarning)
                                            Text(flagText, style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                                        }
                                    }
                                }
                            }
                        }

                        // Photos strip
                        if (photos.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(photos, key = { _, m -> m.id }) { _, media ->
                                    val displayPath = media.annotatedLocalPath?.takeIf { File(it).exists() } ?: media.thumbnailPath
                                    AsyncImage(
                                        model = File(displayPath),
                                        contentDescription = media.captionEn.ifBlank { "Site photo" },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { if (!isIssued) onOpenPhotoAnnotation(media) }
                                    )
                                }
                            }
                        }

                        if (!isIssued) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row {
                                    IconButton(onClick = { editingItem = item }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit item", Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { showPhotoSourceForItem = true to item.id }) {
                                        Icon(Icons.Outlined.AddAPhoto, contentDescription = strings.photoAction, Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDuplicateItem(item) }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate item", Modifier.size(18.dp))
                                    }
                                    if (isMom) {
                                        IconButton(onClick = { showSplitDialog = item }) {
                                            Icon(Icons.Outlined.CallSplit, contentDescription = "Split item", Modifier.size(18.dp))
                                        }
                                        if (idx < bundle.items.lastIndex) {
                                            IconButton(onClick = { onMergeWithNext(item) }) {
                                                Icon(Icons.Outlined.MergeType, contentDescription = "Merge next", Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                                Row {
                                    if (idx > 0) {
                                        IconButton(onClick = { onMoveItem(idx, idx - 1) }) {
                                            Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", Modifier.size(18.dp))
                                        }
                                    }
                                    if (idx < bundle.items.lastIndex) {
                                        IconButton(onClick = { onMoveItem(idx, idx + 1) }) {
                                            Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { onDeleteItem(item) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    // Photo source picker modal (Camera vs Photo Picker)
    if (showPhotoSourceForItem.first) {
        val targetItemId = showPhotoSourceForItem.second
        AlertDialog(
            onDismissRequest = { showPhotoSourceForItem = false to null },
            title = { Text(if (strings.isAr) "إضافة صورة" else "Add photo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showPhotoSourceForItem = false to null; onLaunchCameraForReport(targetItemId) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.AddAPhoto, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (strings.isAr) "التقاط بالكاميرا" else "Take photo")
                    }
                    OutlinedButton(
                        onClick = { showPhotoSourceForItem = false to null; onLaunchPickerForReport(targetItemId) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (strings.isAr) "اختيار من المعرض (بدون إذن تخزين)" else "Choose from gallery")
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showPhotoSourceForItem = false to null }) { Text(strings.cancel) } }
        )
    }

    // Add manual item sheet
    if (showAddSheet) {
        ItemEditorSheet(
            isMom = isMom,
            isOutAr = isOutAr,
            existing = null,
            strings = strings,
            onSave = { type, title, trade, loc, body, action, resp, due, prio, st, _ ->
                onAddManualItem(type, title, trade, loc, body, action, resp, due, prio, st)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false }
        )
    }

    // Edit existing item sheet
    editingItem?.let { item ->
        ItemEditorSheet(
            isMom = isMom,
            isOutAr = isOutAr,
            existing = item,
            strings = strings,
            onSave = { type, title, trade, loc, body, action, resp, due, prio, st, approved ->
                val updated = item.copy(
                    itemType = type.name,
                    trade = trade,
                    titleEn = if (!isOutAr) title else item.titleEn,
                    titleAr = if (isOutAr) title else item.titleAr,
                    locationEn = if (!isOutAr) loc else item.locationEn,
                    locationAr = if (isOutAr) loc else item.locationAr,
                    bodyEn = if (!isOutAr) body else item.bodyEn,
                    bodyAr = if (isOutAr) body else item.bodyAr,
                    actionEn = if (!isOutAr) action else item.actionEn,
                    actionAr = if (isOutAr) action else item.actionAr,
                    responsibleParty = resp,
                    dueText = due,
                    priority = prio,
                    status = st.name,
                    aiApproved = approved
                )
                onSaveItem(updated)
                editingItem = null
            },
            onDismiss = { editingItem = null }
        )
    }

    // Templates sheet
    if (showTemplatesSheet) {
        ModalBottomSheet(onDismissRequest = { showTemplatesSheet = false }) {
            Column(modifier = Modifier.padding(16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.templatesAction, style = MaterialTheme.typography.titleLarge)
                templates.forEach { tpl ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            onAddFromTemplate(tpl)
                            showTemplatesSheet = false
                        },
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(strings.tradeLabel(tpl.trade), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(if (strings.isAr) tpl.titleAr else tpl.titleEn, style = MaterialTheme.typography.titleSmall)
                            Text(if (strings.isAr) tpl.observationAr else tpl.observationEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // Link previous open item sheet
    if (showLinkOpenSheet) {
        ModalBottomSheet(onDismissRequest = { showLinkOpenSheet = false }) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .padding(bottom = 24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    if (strings.isAr) "ربط بند مفتوح من تقرير سابق" else "Link open item from prior report",
                    style = MaterialTheme.typography.titleLarge
                )
                if (openProjectItems.isEmpty()) {
                    Text(
                        if (strings.isAr) "لا توجد بنود مفتوحة في تقارير سابقة لهذا المشروع."
                        else "No open items found in previous reports for this project.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    openProjectItems.forEach { prior ->
                        val pTitle = (if (isOutAr) prior.titleAr.ifBlank { prior.titleEn } else prior.titleEn.ifBlank { prior.titleAr })
                            .ifBlank { "Item #${prior.stableNumber}" }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onLinkOpenItem(prior)
                                    showLinkOpenSheet = false
                                },
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(pTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                val pBody = if (isOutAr) prior.bodyAr.ifBlank { prior.bodyEn } else prior.bodyEn.ifBlank { prior.bodyAr }
                                if (pBody.isNotBlank()) {
                                    Text(pBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                                if (prior.responsibleParty.isNotBlank()) {
                                    Text(prior.responsibleParty, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add attendee dialog
    if (showAddAttendeeDialog) {
        var name by remember { mutableStateOf("") }
        var company by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAttendeeDialog = false },
            title = { Text(if (strings.isAr) "إضافة حاضر" else "Add attendee") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (strings.isAr) "الاسم *" else "Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text(if (strings.isAr) "الجهة / الشركة" else "Company") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text(if (strings.isAr) "الدور" else "Role") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onAddAttendee(name, company, role); showAddAttendeeDialog = false }, enabled = name.isNotBlank()) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAddAttendeeDialog = false }) { Text(strings.cancel) } }
        )
    }

    // Translate prompt on language switch
    showTranslateDialog?.let { target ->
        AlertDialog(
            onDismissRequest = { showTranslateDialog = null },
            title = { Text(if (strings.isAr) "تغيير لغة التقرير" else "Switch report language") },
            text = {
                Text(
                    if (strings.isAr) "هل ترغب في إنشاء مسودة مترجمة عبر Gemini من النص الحالي (مع الحفاظ على تعديلات اللغة الأخرى وطلب المراجعة) أم التبديل فقط؟"
                    else "Create a translated draft via Gemini from existing items (preserving edits in both languages and requiring review), or switch without translating?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showTranslateDialog = null
                    onSwitchLanguageOfferTranslate(target)
                }) { Text(if (strings.isAr) "ترجمة كمسودة" else "Translate draft") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTranslateDialog = null
                    onUpdateHeader { it.copy(outputLanguage = target.name) }
                }) { Text(if (strings.isAr) "تبديل فقط" else "Switch only") }
            }
        )
    }

    // MOM Split item dialog
    showSplitDialog?.let { item ->
        val src = if (isOutAr) item.bodyAr.ifBlank { item.bodyEn } else item.bodyEn.ifBlank { item.bodyAr }
        val mid = (src.length / 2).coerceAtLeast(0)
        var p1 by remember { mutableStateOf(src.take(mid).trim()) }
        var p2 by remember { mutableStateOf(src.drop(mid).trim()) }
        AlertDialog(
            onDismissRequest = { showSplitDialog = null },
            title = { Text(if (strings.isAr) "تقسيم البند" else "Split item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = p1, onValueChange = { p1 = it }, label = { Text("Part 1") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = p2, onValueChange = { p2 = it }, label = { Text("Part 2") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onSplitItem(item, p1, p2); showSplitDialog = null }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showSplitDialog = null }) { Text(strings.cancel) } }
        )
    }

    // Issue report confirmation dialog
    if (showIssueDialog) {
        var includeSig by remember { mutableStateOf(false) }
        val flaggedCount = bundle.items.count { it.reviewFlagsJson != "[]" && !it.aiApproved }
        AlertDialog(
            onDismissRequest = { showIssueDialog = false },
            title = { Text(strings.issueReport) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (strings.isAr) "بعد الإصدار يتم تجميد محتوى التقرير والمرجع وملف PDF ولا يمكن تعديله (التعديلات اللاحقة تتم عبر إنشاء مراجعة R01)."
                        else "Issuing freezes this report's reference, content, and PDF permanently. Future changes require creating a linked revision (R01)."
                    )
                    if (flaggedCount > 0) {
                        Surface(color = AmberWarningBg, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                if (strings.isAr) "يوجد $flaggedCount بنود عليها تنبيهات مراجعة — يُنصح بمراجعتها أولاً."
                                else "$flaggedCount item(s) still have unapproved review flags.",
                                color = AmberWarning,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (hasSignature) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { includeSig = !includeSig }) {
                            Checkbox(checked = includeSig, onCheckedChange = { includeSig = it })
                            Text(if (strings.isAr) "تضمين توقيع المهندس في PDF" else "Include engineer signature in PDF")
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showIssueDialog = false; onIssueReport(includeSig) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(strings.issueReport)
                }
            },
            dismissButton = { TextButton(onClick = { showIssueDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun BottomBarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 56.dp)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.secondary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemEditorSheet(
    isMom: Boolean,
    isOutAr: Boolean,
    existing: ReportItemEntity?,
    strings: AppStrings,
    onSave: (ItemType, String, String, String, String, String, String, String, String?, ItemStatus, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember {
        mutableStateOf(
            existing?.let { e -> ItemType.entries.firstOrNull { it.name == e.itemType } }
                ?: if (isMom) ItemType.AGREED_ACTION else ItemType.OBSERVATION
        )
    }
    var title by remember { mutableStateOf(existing?.let { if (isOutAr) it.titleAr else it.titleEn } ?: "") }
    var trade by remember { mutableStateOf(existing?.trade ?: "") }
    var location by remember { mutableStateOf(existing?.let { if (isOutAr) it.locationAr else it.locationEn } ?: "") }
    var body by remember { mutableStateOf(existing?.let { if (isOutAr) it.bodyAr else it.bodyEn } ?: "") }
    var action by remember { mutableStateOf(existing?.let { if (isOutAr) it.actionAr else it.actionEn } ?: "") }
    var responsible by remember { mutableStateOf(existing?.responsibleParty ?: "") }
    var dueText by remember { mutableStateOf(existing?.dueText ?: "") }
    var priority by remember { mutableStateOf(existing?.priority) }
    var status by remember {
        mutableStateOf(existing?.let { e -> ItemStatus.entries.firstOrNull { it.name == e.status } } ?: ItemStatus.OPEN)
    }
    var approved by remember { mutableStateOf(existing?.aiApproved ?: false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) strings.addNoteAction else if (strings.isAr) "تعديل البند" else "Edit item", style = MaterialTheme.typography.titleLarge)

            if (isMom) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ItemType.CONFIRMED_DECISION, ItemType.AGREED_ACTION, ItemType.DISCUSSION, ItemType.REQUEST, ItemType.PENDING_PROPOSAL).forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(strings.itemTypeLabel(t)) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }

            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (strings.isAr) "عنوان مختصر" else "Short title") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SiteTrades.ALL.forEach { t ->
                    FilterChip(selected = trade == t, onClick = { trade = if (trade == t) "" else t }, label = { Text(strings.tradeLabel(t)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }

            OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text(if (strings.isAr) "الموقع الدقيق (اختياري)" else "Precise location (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text(if (isMom) { if (strings.isAr) "التفاصيل" else "Discussion / detail" } else { if (strings.isAr) "الملاحظة" else "Observed condition" }) }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = action, onValueChange = { action = it }, label = { Text(if (strings.isAr) "الإجراء المطلوب (اختياري)" else "Required action (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = responsible, onValueChange = { responsible = it }, label = { Text(if (strings.isAr) "الجهة المسؤولة (اختياري)" else "Responsible party (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = dueText, onValueChange = { dueText = it }, label = { Text(if (strings.isAr) "الموعد / المرحلة (اختياري)" else "Due date or milestone (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text(if (strings.isAr) "الحالة" else "Status", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ItemStatus.entries.forEach { s ->
                    FilterChip(selected = status == s, onClick = { status = s }, label = { Text(strings.itemStatusLabel(s)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }

            Text(if (strings.isAr) "الأولوية (اختياري — منفصلة عن الحالة)" else "Priority (optional, separate from status)", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ItemPriority.entries.forEach { p ->
                    FilterChip(selected = priority == p.name, onClick = { priority = if (priority == p.name) null else p.name }, label = { Text(strings.priorityLabel(p)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { approved = !approved }) {
                Checkbox(checked = approved, onCheckedChange = { approved = it })
                Text(if (strings.isAr) "معتمد من المهندس (حماية من إعادة الصياغة)" else "Engineer approved (protect wording)")
            }

            Button(
                onClick = { onSave(type, title.trim(), trade, location.trim(), body.trim(), action.trim(), responsible.trim(), dueText.trim(), priority, status, approved) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) {
                Text(strings.save)
            }
        }
    }
}
