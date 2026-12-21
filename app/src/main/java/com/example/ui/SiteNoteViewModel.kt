package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiWritingGuard
import com.example.ai.SiteNoteAiEngine
import com.example.ai.StructuredAiItem
import com.example.data.AccountScope
import com.example.data.AttendeeEntity
import com.example.data.DictationLanguage
import com.example.data.DocType
import com.example.data.ItemStatus
import com.example.data.ItemType
import com.example.data.MediaEntity
import com.example.data.OfficeEngineerProfile
import com.example.data.OutputLanguage
import com.example.data.PdfQualityPreset
import com.example.data.PendingJobEntity
import com.example.data.PhotoAnnotation
import com.example.data.PreferencesStore
import com.example.data.PrivateMediaStore
import com.example.data.ProjectEntity
import com.example.data.ReportBundle
import com.example.data.ReportEntity
import com.example.data.ReportItemEntity
import com.example.data.SiteNoteDatabase
import com.example.data.SiteNoteRepository
import com.example.data.TemplateEntity
import com.example.data.ThemeMode
import com.example.data.UiLanguage
import com.example.data.UserPrefsSnapshot
import com.example.pdf.SiteNotePdfEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.File

sealed interface AiWorkbenchState {
    data object Idle : AiWorkbenchState
    data class Loading(val stepLabel: String) : AiWorkbenchState
    data class Transcribed(val rawTranscript: String) : AiWorkbenchState
    data class StructuredReady(val items: List<StructuredAiItem>) : AiWorkbenchState
    data class Error(val message: String) : AiWorkbenchState
}

sealed interface PdfUiState {
    data object Idle : PdfUiState
    data object Generating : PdfUiState
    data class Ready(
        val pdf: SiteNotePdfEngine.GeneratedPdf,
        val pages: List<Bitmap>,
        val shareMessage: String
    ) : PdfUiState
    data class Error(val message: String) : PdfUiState
}

class SiteNoteViewModel(
    private val appContext: Context,
    val scope: AccountScope,
    val repository: SiteNoteRepository,
    private val aiEngine: SiteNoteAiEngine = SiteNoteAiEngine()
) : ViewModel() {

    val projects: StateFlow<List<ProjectEntity>> = repository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reports: StateFlow<List<ReportEntity>> = repository.observeReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingJobs: StateFlow<List<PendingJobEntity>> = repository.observePendingJobs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val templates: StateFlow<List<TemplateEntity>> = repository.observeTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val prefs: StateFlow<UserPrefsSnapshot> = repository.observePrefs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserPrefsSnapshot())

    private val _selectedReportId = MutableStateFlow<String?>(null)
    val selectedReportId: StateFlow<String?> = _selectedReportId.asStateFlow()

    private val _activeBundle = MutableStateFlow<ReportBundle?>(null)
    val activeBundle: StateFlow<ReportBundle?> = _activeBundle.asStateFlow()

    private val _autosaveLabel = MutableStateFlow<String?>(null)
    val autosaveLabel: StateFlow<String?> = _autosaveLabel.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _undoItem = MutableStateFlow<Pair<ReportItemEntity, List<MediaEntity>>?>(null)
    val undoItem: StateFlow<Pair<ReportItemEntity, List<MediaEntity>>?> = _undoItem.asStateFlow()

    private val _aiState = MutableStateFlow<AiWorkbenchState>(AiWorkbenchState.Idle)
    val aiState: StateFlow<AiWorkbenchState> = _aiState.asStateFlow()

    private val _pdfState = MutableStateFlow<PdfUiState>(PdfUiState.Idle)
    val pdfState: StateFlow<PdfUiState> = _pdfState.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _openProjectItems = MutableStateFlow<List<ReportItemEntity>>(emptyList())
    val openProjectItems: StateFlow<List<ReportItemEntity>> = _openProjectItems.asStateFlow()

    init {
        viewModelScope.launch {
            repository.initializeScope()
            refreshStorageUsage()
        }
    }

    fun selectActiveProject(projectId: String) {
        viewModelScope.launch { repository.prefs.setActiveProjectId(scope, projectId) }
    }

    fun saveProject(
        existing: ProjectEntity?,
        code: String,
        name: String,
        location: String,
        plot: String,
        owner: String,
        contractor: String,
        consultant: String,
        engineer: String,
        desc: String
    ) {
        viewModelScope.launch {
            val entity = (existing ?: ProjectEntity(ownerUid = scope.partitionKey, projectCode = code, name = name)).copy(
                projectCode = code,
                name = name,
                location = location,
                plotNumber = plot,
                ownerName = owner,
                mainContractor = contractor,
                consultantName = consultant,
                assignedEngineer = engineer,
                description = desc
            )
            repository.saveProject(entity)
            showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "تم حفظ المشروع" else "Project saved")
        }
    }

    fun setProjectArchived(projectId: String, archived: Boolean) {
        viewModelScope.launch { repository.toggleProjectArchive(projectId, archived) }
    }

    fun createAndOpenReport(projectId: String, docType: DocType, onOpened: (String) -> Unit) {
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            try {
                val created = repository.createDraftReport(projectId, docType)
                openReport(created.id)
                onOpened(created.id)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun openReport(reportId: String) {
        if (_selectedReportId.value != reportId) {
            _pdfState.value = PdfUiState.Idle
        }
        _selectedReportId.value = reportId
        viewModelScope.launch {
            reloadActiveBundle(reportId)
        }
    }

    private suspend fun reloadActiveBundle(reportId: String) {
        _activeBundle.value = repository.loadBundle(reportId)
    }

    fun loadOpenItemsForActiveReport() {
        val report = _activeBundle.value?.report ?: return
        viewModelScope.launch {
            _openProjectItems.value = repository.getOpenItemsForProject(report.projectId, report.id)
        }
    }

    fun linkOpenItemIntoReport(reportId: String, priorItem: ReportItemEntity) {
        viewModelScope.launch {
            val prevReport = repository.loadBundle(priorItem.reportId)?.report
            val refLabel = "${prevReport?.referenceCode ?: "PREV"} #${priorItem.stableNumber}"
            val itemType = ItemType.entries.firstOrNull { it.name == priorItem.itemType } ?: ItemType.OBSERVATION
            repository.addItem(
                reportId = reportId,
                itemType = itemType,
                trade = priorItem.trade,
                titleEn = priorItem.titleEn,
                titleAr = priorItem.titleAr,
                locationEn = priorItem.locationEn,
                locationAr = priorItem.locationAr,
                bodyEn = priorItem.bodyEn,
                bodyAr = priorItem.bodyAr,
                actionEn = priorItem.actionEn,
                actionAr = priorItem.actionAr,
                responsibleParty = priorItem.responsibleParty,
                dueText = priorItem.dueText,
                priority = priorItem.priority,
                status = ItemStatus.OPEN,
                linkedFromItemId = priorItem.id,
                linkedFromRefLabel = refLabel
            )
            reloadActiveBundle(reportId)
            showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "تم ربط البند المفتوح ($refLabel)" else "Linked prior item ($refLabel)")
        }
    }

    fun updateReportHeader(transform: (ReportEntity) -> ReportEntity) {
        val current = _activeBundle.value?.report ?: return
        val next = transform(current)
        _activeBundle.value = _activeBundle.value?.copy(report = next)
        viewModelScope.launch {
            _autosaveLabel.value = "saving"
            repository.saveReport(next)
            _autosaveLabel.value = "saved"
        }
    }

    fun addManualItem(
        reportId: String,
        itemType: ItemType,
        title: String,
        trade: String,
        location: String,
        body: String,
        action: String,
        responsible: String,
        dueText: String,
        priority: String?,
        status: ItemStatus,
        linkedFromItemId: String? = null,
        linkedFromRefLabel: String? = null
    ) {
        val isAr = _activeBundle.value?.report?.outputLanguage == OutputLanguage.AR.name
        viewModelScope.launch {
            repository.addItem(
                reportId = reportId,
                itemType = itemType,
                titleEn = if (!isAr) title else "",
                titleAr = if (isAr) title else "",
                trade = trade,
                locationEn = if (!isAr) location else "",
                locationAr = if (isAr) location else "",
                bodyEn = if (!isAr) body else "",
                bodyAr = if (isAr) body else "",
                actionEn = if (!isAr) action else "",
                actionAr = if (isAr) action else "",
                responsibleParty = responsible,
                dueText = dueText,
                priority = priority,
                status = status,
                linkedFromItemId = linkedFromItemId,
                linkedFromRefLabel = linkedFromRefLabel
            )
            reloadActiveBundle(reportId)
            _autosaveLabel.value = "saved"
        }
    }

    fun addItemFromTemplate(reportId: String, tpl: TemplateEntity) {
        viewModelScope.launch {
            repository.addItem(
                reportId = reportId,
                itemType = ItemType.OBSERVATION,
                trade = tpl.trade,
                titleEn = tpl.titleEn,
                titleAr = tpl.titleAr,
                bodyEn = tpl.observationEn,
                bodyAr = tpl.observationAr,
                actionEn = tpl.actionEn,
                actionAr = tpl.actionAr,
                status = ItemStatus.OPEN
            )
            reloadActiveBundle(reportId)
            showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "أُضيف كمسودة — يرجى مراجعة التفاصيل" else "Template added as draft — review details")
        }
    }

    fun saveItemEdit(item: ReportItemEntity) {
        viewModelScope.launch {
            repository.saveItem(item)
            reloadActiveBundle(item.reportId)
            _autosaveLabel.value = "saved"
        }
    }

    fun deleteItemWithUndo(item: ReportItemEntity) {
        val media = _activeBundle.value?.media?.filter { it.itemId == item.id }.orEmpty()
        viewModelScope.launch {
            repository.deleteItem(item)
            _undoItem.value = item to media
            reloadActiveBundle(item.reportId)
            showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "تم حذف البند" else "Item removed")
        }
    }

    fun performUndoDelete() {
        val pair = _undoItem.value ?: return
        viewModelScope.launch {
            repository.restoreItem(pair.first, pair.second)
            _undoItem.value = null
            reloadActiveBundle(pair.first.reportId)
        }
    }

    fun moveItem(reportId: String, from: Int, to: Int) {
        viewModelScope.launch {
            repository.moveItem(reportId, from, to)
            reloadActiveBundle(reportId)
        }
    }

    fun duplicateItem(item: ReportItemEntity) {
        viewModelScope.launch {
            repository.duplicateItem(item)
            reloadActiveBundle(item.reportId)
        }
    }

    fun splitMomItem(item: ReportItemEntity, p1: String, p2: String) {
        val outLang = if (_activeBundle.value?.report?.outputLanguage == OutputLanguage.AR.name) OutputLanguage.AR else OutputLanguage.EN
        viewModelScope.launch {
            repository.splitMomItem(item, p1, p2, outLang)
            reloadActiveBundle(item.reportId)
        }
    }

    fun mergeMomWithNext(item: ReportItemEntity) {
        val items = _activeBundle.value?.items ?: return
        val idx = items.indexOfFirst { it.id == item.id }
        if (idx < 0 || idx >= items.lastIndex) return
        viewModelScope.launch {
            repository.mergeMomItems(item, items[idx + 1])
            reloadActiveBundle(item.reportId)
        }
    }

    fun addAttendee(reportId: String, name: String, company: String, role: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addAttendee(reportId, name, company, role)
            reloadActiveBundle(reportId)
        }
    }

    fun deleteAttendee(att: AttendeeEntity) {
        viewModelScope.launch {
            repository.deleteAttendee(att)
            reloadActiveBundle(att.reportId)
        }
    }

    fun addPhotoToItem(reportId: String, itemId: String, uri: Uri, onAdded: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                val m = repository.addPhotoFromUri(reportId, itemId, uri)
                reloadActiveBundle(reportId)
                refreshStorageUsage()
                onAdded(m.id)
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: "Failed adding photo")
            }
        }
    }

    fun createPhotoFirstObservation(reportId: String, uri: Uri, onMediaReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val item = repository.addItem(reportId = reportId, itemType = ItemType.OBSERVATION, status = ItemStatus.OPEN)
                val m = repository.addPhotoFromUri(reportId, item.id, uri)
                reloadActiveBundle(reportId)
                refreshStorageUsage()
                onMediaReady(m.id)
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: "Failed capturing photo")
            }
        }
    }

    fun savePhotoAnnotations(
        mediaId: String,
        annotations: List<PhotoAnnotation>,
        cropRect: RectF?,
        captionEn: String,
        captionAr: String,
        isBefore: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val updated = repository.saveMediaAnnotations(mediaId, annotations, cropRect, captionEn, captionAr, isBefore)
                if (updated != null) reloadActiveBundle(updated.reportId)
                refreshStorageUsage()
                onDone()
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: "Failed saving annotation")
            }
        }
    }

    fun deleteMedia(media: MediaEntity) {
        viewModelScope.launch {
            repository.deleteMedia(media)
            reloadActiveBundle(media.reportId)
            refreshStorageUsage()
        }
    }

    fun duplicateReport(sourceId: String, onDuplicated: (String) -> Unit) {
        viewModelScope.launch {
            val copy = repository.duplicateReportAsDraft(sourceId)
            if (copy != null) {
                openReport(copy.id)
                onDuplicated(copy.id)
            }
        }
    }

    fun createRevision(issuedId: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val rev = repository.createRevisionFromIssued(issuedId)
            if (rev != null) {
                openReport(rev.id)
                onCreated(rev.id)
            }
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch { repository.deleteReport(reportId) }
    }

    fun issueCurrentReport(includeSignature: Boolean, onIssued: (ReportEntity) -> Unit) {
        val bundle = _activeBundle.value ?: return
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            try {
                val pdfDir = repository.mediaStore.pdfDir(scope)
                val gen = SiteNotePdfEngine.generatePdf(appContext, bundle, prefs.value.profile, prefs.value.pdfQualityPreset, pdfDir)
                val res = repository.issueReport(bundle.report.id, includeSignature, gen.file.absolutePath)
                res.onSuccess { issued ->
                    reloadActiveBundle(issued.id)
                    showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "تم إصدار التقرير وتجميد نسخته" else "Report issued and frozen")
                    onIssued(issued)
                }.onFailure { e ->
                    showMessage(e.localizedMessage ?: "Issue failed")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showMessage(e.localizedMessage ?: "Failed generating final PDF")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun translateReportDraft(targetLang: OutputLanguage) {
        val bundle = _activeBundle.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                // Switch output language cleanly first without erasing other language edits
                val switched = bundle.report.copy(outputLanguage = targetLang.name, translationNeedsReview = true)
                repository.saveReport(switched)

                val summarySrc = if (targetLang == OutputLanguage.AR) bundle.report.summaryEn else bundle.report.summaryAr
                if (summarySrc.isNotBlank()) {
                    val res = aiEngine.translateDraft(summarySrc, targetLang)
                    res.onSuccess { translated ->
                        val updated = if (targetLang == OutputLanguage.AR) switched.copy(summaryAr = translated)
                        else switched.copy(summaryEn = translated)
                        repository.saveReport(updated)
                    }.onFailure { e ->
                        showMessage("Translation failed: ${e.localizedMessage ?: "Check connection"}")
                    }
                }

                bundle.items.forEach { item ->
                    if (item.aiApproved) return@forEach // Protect approved wording from overwrite
                    val srcBody = if (targetLang == OutputLanguage.AR) item.bodyEn else item.bodyAr
                    val existingTarget = if (targetLang == OutputLanguage.AR) item.bodyAr else item.bodyEn
                    if (srcBody.isNotBlank() && existingTarget.isBlank()) {
                        val tr = aiEngine.translateDraft(srcBody, targetLang).getOrNull()
                        if (!tr.isNullOrBlank()) {
                            val next = if (targetLang == OutputLanguage.AR) item.copy(bodyAr = tr) else item.copy(bodyEn = tr)
                            repository.saveItem(next)
                        }
                    }
                }
                reloadActiveBundle(bundle.report.id)
                showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "تم إعداد مسودة مترجمة وتحتاج مراجعة" else "Translated draft ready — review required")
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- Voice & AI Workbench ---

    fun acceptAiAudioConsent() {
        viewModelScope.launch { repository.prefs.setAiAudioConsent(scope, true) }
    }

    fun resetAiState() {
        _aiState.value = AiWorkbenchState.Idle
    }

    fun transcribeAudioFile(audioFile: File, dictLang: DictationLanguage) {
        viewModelScope.launch {
            _aiState.value = AiWorkbenchState.Loading(
                if (prefs.value.uiLanguage == UiLanguage.AR) "جاري تفريغ التسجيل حرفياً..." else "Transcribing audio literally..."
            )
            val res = aiEngine.transcribeAudio(audioFile, dictLang)
            res.onSuccess { text ->
                _aiState.value = AiWorkbenchState.Transcribed(text)
            }.onFailure { e ->
                _aiState.value = AiWorkbenchState.Error(e.localizedMessage ?: "Transcription failed. You can type or edit manually.")
            }
        }
    }

    fun rewriteCorrectedSource(correctedSource: String, docType: DocType, outputLanguage: OutputLanguage) {
        viewModelScope.launch {
            _aiState.value = AiWorkbenchState.Loading(
                if (prefs.value.uiLanguage == UiLanguage.AR) "جاري صياغة البنود الهندسية..." else "Structuring consultant wording..."
            )
            val res = aiEngine.rewriteToStructuredItems(correctedSource, docType, outputLanguage)
            res.onSuccess { list ->
                _aiState.value = AiWorkbenchState.StructuredReady(list)
            }.onFailure { e ->
                _aiState.value = AiWorkbenchState.Error(e.localizedMessage ?: "AI rewrite failed. Check connection and Firebase App Check.")
            }
        }
    }

    fun acceptStructuredAiItem(reportId: String, rawTranscript: String, correctedSource: String, aiItem: StructuredAiItem, outputLanguage: OutputLanguage) {
        viewModelScope.launch {
            val isAr = outputLanguage == OutputLanguage.AR
            val itemType = ItemType.entries.firstOrNull { it.name == aiItem.type } ?: ItemType.OBSERVATION
            val flagsJson = JSONArray(aiItem.reviewFlags).toString()
            val status = if (itemType == ItemType.PENDING_PROPOSAL) ItemStatus.PENDING_APPROVAL else ItemStatus.OPEN
            repository.addItem(
                reportId = reportId,
                itemType = itemType,
                titleEn = if (!isAr) aiItem.title.orEmpty() else "",
                titleAr = if (isAr) aiItem.title.orEmpty() else "",
                locationEn = if (!isAr) aiItem.location.orEmpty() else "",
                locationAr = if (isAr) aiItem.location.orEmpty() else "",
                bodyEn = if (!isAr) aiItem.observationOrDiscussion.orEmpty() else "",
                bodyAr = if (isAr) aiItem.observationOrDiscussion.orEmpty() else "",
                actionEn = if (!isAr) aiItem.action.orEmpty() else "",
                actionAr = if (isAr) aiItem.action.orEmpty() else "",
                responsibleParty = aiItem.responsibleParty.orEmpty(),
                dueText = aiItem.dueText.orEmpty(),
                confirmedDate = if (itemType == ItemType.PENDING_PROPOSAL) "" else aiItem.confirmedDate.orEmpty(),
                status = status,
                rawTranscript = rawTranscript,
                correctedSource = correctedSource,
                sourceExcerpt = aiItem.sourceExcerpt,
                aiApproved = true,
                reviewFlagsJson = flagsJson
            )
            reloadActiveBundle(reportId)
        }
    }

    // --- PDF Preview & Sharing ---

    fun generatePdfPreview(reportId: String, preset: PdfQualityPreset = prefs.value.pdfQualityPreset) {
        viewModelScope.launch {
            _pdfState.value = PdfUiState.Generating
            try {
                val bundle = repository.loadBundle(reportId) ?: run {
                    _pdfState.value = PdfUiState.Error("Report not found.")
                    return@launch
                }
                val shareDir = repository.mediaStore.sharePdfDir()
                val gen = SiteNotePdfEngine.generatePdf(appContext, bundle, prefs.value.profile, preset, shareDir)
                val pages = SiteNotePdfEngine.renderPdfPagesToBitmaps(gen.file, scale = 1.5f)
                val msg = SiteNotePdfEngine.buildShareMessage(bundle)
                _pdfState.value = PdfUiState.Ready(gen, pages, msg)
                repository.prefs.setPdfQualityPreset(scope, preset)
                refreshStorageUsage()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pdfState.value = PdfUiState.Error(e.localizedMessage ?: "PDF generation failed.")
            }
        }
    }

    // --- Settings & Queue ---

    fun setUiLanguage(lang: UiLanguage) {
        viewModelScope.launch { repository.prefs.setUiLanguage(scope, lang) }
    }

    fun setDefaultOutputLanguage(lang: OutputLanguage) {
        viewModelScope.launch { repository.prefs.setDefaultOutputLanguage(scope, lang) }
    }

    fun setDefaultDictationLanguage(lang: DictationLanguage) {
        viewModelScope.launch { repository.prefs.setDefaultDictationLanguage(scope, lang) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.prefs.setThemeMode(scope, mode) }
    }

    fun saveOfficeProfile(profile: OfficeEngineerProfile) {
        viewModelScope.launch { repository.saveProfileAndSync(profile) }
    }

    fun importLogo(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val path = repository.mediaStore.importLogoOrSignature(scope, uri, "office_logo")
                repository.saveProfileAndSync(prefs.value.profile.copy(logoLocalPath = path))
            }.onFailure { showMessage(it.localizedMessage ?: "Failed importing logo") }
        }
    }

    fun saveSignature(bmp: Bitmap) {
        viewModelScope.launch {
            repository.saveSignature(bmp)
            showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "تم حفظ التوقيع محلياً" else "Signature saved locally")
        }
    }

    fun retryPendingJobs() {
        viewModelScope.launch {
            val done = repository.syncPendingQueue()
            showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "تمت مزامنة $done عناصر" else "Synced $done queued items")
        }
    }

    fun refreshStorageUsage() {
        _storageBytes.value = repository.mediaStore.storageUsageBytes(scope)
    }

    fun deleteAllLocalData() {
        viewModelScope.launch {
            repository.clearAllLocalScopeData()
            repository.initializeScope()
            refreshStorageUsage()
            showMessage(if (prefs.value.uiLanguage == UiLanguage.AR) "تم مسح البيانات المحلية" else "Local data cleared")
        }
    }

    fun showMessage(msg: String) { _snackbarMessage.value = msg }
    fun clearMessage() { _snackbarMessage.value = null; _undoItem.value = null }

    companion object {
        fun create(context: Context, scope: AccountScope): SiteNoteViewModel {
            val appCtx = context.applicationContext
            val db = SiteNoteDatabase.getForScope(appCtx, scope)
            val mediaStore = PrivateMediaStore(appCtx)
            val prefs = PreferencesStore(appCtx)
            val repo = SiteNoteRepository(appCtx, scope, db, mediaStore, prefs)
            return SiteNoteViewModel(appCtx, scope, repo)
        }
    }
}
