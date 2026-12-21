package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import com.example.firebase.SiteNoteFirestoreSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class SiteNoteRepository(
    private val context: Context,
    val scope: AccountScope,
    val db: SiteNoteDatabase,
    val mediaStore: PrivateMediaStore,
    val prefs: PreferencesStore,
    private val firestoreSync: SiteNoteFirestoreSync? = if (scope.isSampleSandbox) null else SiteNoteFirestoreSync(context)
) {

    fun observeProjects(): Flow<List<ProjectEntity>> = db.projectDao().observeAll()
    fun observeReports(): Flow<List<ReportEntity>> = db.reportDao().observeAll()
    fun observeReport(id: String): Flow<ReportEntity?> = db.reportDao().observeById(id)
    fun observeItems(reportId: String): Flow<List<ReportItemEntity>> = db.reportItemDao().observeByReport(reportId)
    fun observeAttendees(reportId: String): Flow<List<AttendeeEntity>> = db.attendeeDao().observeByReport(reportId)
    fun observeMedia(reportId: String): Flow<List<MediaEntity>> = db.mediaDao().observeByReport(reportId)
    fun observePendingJobs(): Flow<List<PendingJobEntity>> = db.pendingJobDao().observeAll()
    fun observeTemplates(): Flow<List<TemplateEntity>> = db.templateDao().observeAll()
    fun observePrefs(): Flow<UserPrefsSnapshot> = prefs.observeForScope(scope)

    suspend fun initializeScope() = withContext(Dispatchers.IO) {
        SampleSeedData.seedIfEmpty(db, mediaStore, scope)
        val currentPrefs = prefs.observeForScope(scope).first()
        if (currentPrefs.activeProjectId == null) {
            val firstProj = db.projectDao().observeAll().first().firstOrNull { !it.archived }
            if (firstProj != null) prefs.setActiveProjectId(scope, firstProj.id)
        }
    }

    suspend fun saveProject(project: ProjectEntity): ProjectEntity = withContext(Dispatchers.IO) {
        val updated = project.copy(
            ownerUid = scope.partitionKey,
            syncPending = !scope.isSampleSandbox,
            updatedAtMillis = System.currentTimeMillis()
        )
        db.projectDao().upsert(updated)
        prefs.setActiveProjectId(scope, updated.id)
        if (!scope.isSampleSandbox) {
            val res = firestoreSync?.syncProject(updated)
            if (res?.isSuccess == true) {
                db.projectDao().upsert(updated.copy(syncPending = false))
            } else {
                enqueueJob("SYNC_PROJECT", updated.id, "proj_${updated.id}", res?.exceptionOrNull()?.message)
            }
        }
        updated
    }

    suspend fun toggleProjectArchive(projectId: String, archived: Boolean) = withContext(Dispatchers.IO) {
        db.projectDao().setArchived(projectId, archived)
        val p = db.projectDao().getById(projectId) ?: return@withContext
        if (!scope.isSampleSandbox) {
            val res = firestoreSync?.syncProject(p)
            if (res?.isSuccess == true) db.projectDao().upsert(p.copy(syncPending = false))
            else enqueueJob("SYNC_PROJECT", p.id, "proj_${p.id}", res?.exceptionOrNull()?.message)
        }
    }

    suspend fun createDraftReport(
        projectId: String,
        docType: DocType
    ): ReportEntity = withContext(Dispatchers.IO) {
        val proj = db.projectDao().getById(projectId)
        val p = prefs.observeForScope(scope).first()
        val existingCount = db.reportDao().getByProjectAndType(projectId, docType.name).size
        val code = (proj?.projectCode ?: "PRJ").uppercase().replace(Regex("[^A-Z0-9_-]"), "-")
        val seqStr = String.format(java.util.Locale.US, "%03d", existingCount + 1)
        val draftRef = if (scope.isSampleSandbox) "$code-${docType.name}-$seqStr" else "PROV-$code-${docType.name}-$seqStr-${UUID.randomUUID().toString().take(4).uppercase()}"

        val report = ReportEntity(
            ownerUid = scope.partitionKey,
            projectId = projectId,
            docType = docType.name,
            status = if (scope.isSampleSandbox) ReportStatus.SAMPLE.name else ReportStatus.DRAFT.name,
            referenceCode = draftRef,
            provisionalRef = if (scope.isSampleSandbox) null else draftRef,
            outputLanguage = p.defaultOutputLanguage.name,
            eventDateDubai = DubaiTime.nowDisplay(),
            eventDateIso = DubaiTime.todayIso(),
            location = proj?.location.orEmpty(),
            engineerName = p.profile.engineerName,
            engineerTitle = p.profile.engineerTitle,
            sampleFlag = scope.isSampleSandbox,
            syncPending = !scope.isSampleSandbox
        )
        db.reportDao().upsert(report)
        report
    }

    suspend fun saveReport(report: ReportEntity) = withContext(Dispatchers.IO) {
        val existing = db.reportDao().getById(report.id)
        if (existing?.status == ReportStatus.ISSUED.name) return@withContext
        val updated = report.copy(
            syncPending = !scope.isSampleSandbox,
            updatedAtMillis = System.currentTimeMillis()
        )
        db.reportDao().upsert(updated)
    }

    suspend fun addItem(
        reportId: String,
        itemType: ItemType = ItemType.OBSERVATION,
        titleEn: String = "",
        titleAr: String = "",
        trade: String = "",
        locationEn: String = "",
        locationAr: String = "",
        bodyEn: String = "",
        bodyAr: String = "",
        actionEn: String = "",
        actionAr: String = "",
        responsibleParty: String = "",
        dueText: String = "",
        confirmedDate: String = "",
        priority: String? = null,
        status: ItemStatus = ItemStatus.OPEN,
        rawTranscript: String = "",
        correctedSource: String = "",
        sourceExcerpt: String = "",
        aiApproved: Boolean = false,
        reviewFlagsJson: String = "[]",
        linkedFromItemId: String? = null,
        linkedFromRefLabel: String? = null
    ): ReportItemEntity = withContext(Dispatchers.IO) {
        val current = db.reportItemDao().getByReport(reportId)
        val nextStable = db.reportItemDao().maxStableNumber(reportId) + 1
        val item = ReportItemEntity(
            reportId = reportId,
            stableNumber = nextStable,
            orderIndex = current.size,
            itemType = itemType.name,
            trade = trade,
            titleEn = titleEn,
            titleAr = titleAr,
            locationEn = locationEn,
            locationAr = locationAr,
            bodyEn = bodyEn,
            bodyAr = bodyAr,
            actionEn = actionEn,
            actionAr = actionAr,
            responsibleParty = responsibleParty,
            dueText = dueText,
            confirmedDate = confirmedDate,
            priority = priority,
            status = status.name,
            linkedFromItemId = linkedFromItemId,
            linkedFromRefLabel = linkedFromRefLabel,
            rawTranscript = rawTranscript,
            correctedSource = correctedSource,
            sourceExcerpt = sourceExcerpt,
            aiApproved = aiApproved,
            reviewFlagsJson = reviewFlagsJson
        )
        db.reportItemDao().upsert(item)
        touchReport(reportId)
        item
    }

    suspend fun saveItem(item: ReportItemEntity) = withContext(Dispatchers.IO) {
        db.reportItemDao().upsert(item.copy(updatedAtMillis = System.currentTimeMillis()))
        touchReport(item.reportId)
    }

    suspend fun deleteItem(item: ReportItemEntity) = withContext(Dispatchers.IO) {
        db.reportItemDao().deleteById(item.id)
        touchReport(item.reportId)
    }

    suspend fun restoreItem(item: ReportItemEntity, media: List<MediaEntity>) = withContext(Dispatchers.IO) {
        db.reportItemDao().upsert(item)
        if (media.isNotEmpty()) db.mediaDao().upsertAll(media)
        touchReport(item.reportId)
    }

    suspend fun moveItem(reportId: String, fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        val list = db.reportItemDao().getByReport(reportId).toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices) return@withContext
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        val reindexed = list.mapIndexed { idx, it -> it.copy(orderIndex = idx, updatedAtMillis = System.currentTimeMillis()) }
        db.reportItemDao().updateAll(reindexed)
        touchReport(reportId)
    }

    suspend fun duplicateItem(item: ReportItemEntity): ReportItemEntity = withContext(Dispatchers.IO) {
        val nextStable = db.reportItemDao().maxStableNumber(item.reportId) + 1
        val count = db.reportItemDao().getByReport(item.reportId).size
        val copy = item.copy(
            id = UUID.randomUUID().toString(),
            stableNumber = nextStable,
            orderIndex = count,
            aiApproved = false,
            createdAtMillis = System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )
        db.reportItemDao().upsert(copy)
        touchReport(item.reportId)
        copy
    }

    suspend fun splitMomItem(item: ReportItemEntity, part1Text: String, part2Text: String, outputLanguage: OutputLanguage) =
        withContext(Dispatchers.IO) {
            val updated1 = if (outputLanguage == OutputLanguage.AR) item.copy(bodyAr = part1Text, aiApproved = false)
            else item.copy(bodyEn = part1Text, aiApproved = false)
            db.reportItemDao().upsert(updated1)
            addItem(
                reportId = item.reportId,
                itemType = ItemType.entries.firstOrNull { it.name == item.itemType } ?: ItemType.DISCUSSION,
                trade = item.trade,
                titleEn = if (outputLanguage == OutputLanguage.EN) "${item.titleEn} (cont.)" else item.titleEn,
                titleAr = if (outputLanguage == OutputLanguage.AR) "${item.titleAr} (تابع)" else item.titleAr,
                bodyEn = if (outputLanguage == OutputLanguage.EN) part2Text else "",
                bodyAr = if (outputLanguage == OutputLanguage.AR) part2Text else "",
                responsibleParty = item.responsibleParty,
                sourceExcerpt = item.sourceExcerpt
            )
        }

    suspend fun mergeMomItems(first: ReportItemEntity, second: ReportItemEntity) = withContext(Dispatchers.IO) {
        val merged = first.copy(
            bodyEn = listOf(first.bodyEn, second.bodyEn).filter { it.isNotBlank() }.joinToString("\n"),
            bodyAr = listOf(first.bodyAr, second.bodyAr).filter { it.isNotBlank() }.joinToString("\n"),
            actionEn = listOf(first.actionEn, second.actionEn).filter { it.isNotBlank() }.joinToString("\n"),
            actionAr = listOf(first.actionAr, second.actionAr).filter { it.isNotBlank() }.joinToString("\n"),
            sourceExcerpt = listOf(first.sourceExcerpt, second.sourceExcerpt).filter { it.isNotBlank() }.joinToString(" | "),
            aiApproved = false,
            updatedAtMillis = System.currentTimeMillis()
        )
        db.reportItemDao().upsert(merged)
        db.reportItemDao().deleteById(second.id)
        touchReport(first.reportId)
    }

    suspend fun getOpenItemsForProject(projectId: String, excludeReportId: String): List<ReportItemEntity> =
        withContext(Dispatchers.IO) {
            db.reportItemDao().getOpenItemsForProject(projectId, excludeReportId)
        }

    suspend fun addAttendee(reportId: String, name: String, company: String, role: String) = withContext(Dispatchers.IO) {
        db.attendeeDao().upsert(AttendeeEntity(reportId = reportId, name = name.trim(), company = company.trim(), role = role.trim()))
        touchReport(reportId)
    }

    suspend fun deleteAttendee(attendee: AttendeeEntity) = withContext(Dispatchers.IO) {
        db.attendeeDao().deleteById(attendee.id)
        touchReport(attendee.reportId)
    }

    suspend fun addPhotoFromUri(reportId: String, itemId: String, uri: Uri): MediaEntity =
        withContext(Dispatchers.IO) {
            val (orig, thumb) = mediaStore.importUri(scope, uri)
            val count = db.mediaDao().getByItem(itemId).size
            val entity = MediaEntity(
                reportId = reportId,
                itemId = itemId,
                originalLocalPath = orig,
                thumbnailPath = thumb,
                orderIndex = count
            )
            db.mediaDao().upsert(entity)
            touchReport(reportId)
            entity
        }

    suspend fun saveMediaAnnotations(
        mediaId: String,
        annotations: List<PhotoAnnotation>,
        cropRect: RectF? = null,
        captionEn: String? = null,
        captionAr: String? = null,
        isBefore: Boolean? = null
    ): MediaEntity? = withContext(Dispatchers.IO) {
        val current = db.mediaDao().getById(mediaId) ?: return@withContext null
        val annotatedPath = if (annotations.isEmpty() && cropRect == null) {
            null
        } else {
            mediaStore.renderAnnotatedCopy(scope, current.originalLocalPath, annotations, cropRect)
        }
        val updated = current.copy(
            annotatedLocalPath = annotatedPath,
            annotationsJson = PrivateMediaStore.encodeAnnotations(annotations),
            captionEn = captionEn ?: current.captionEn,
            captionAr = captionAr ?: current.captionAr,
            beforePhotoFlag = isBefore ?: current.beforePhotoFlag
        )
        db.mediaDao().upsert(updated)
        touchReport(current.reportId)
        updated
    }

    suspend fun deleteMedia(media: MediaEntity) = withContext(Dispatchers.IO) {
        db.mediaDao().deleteById(media.id)
        // Do not delete shared sample drawables if referenced elsewhere; safe delete generated copies
        if (!media.sampleExampleFlag) {
            mediaStore.deleteFileSafely(media.annotatedLocalPath)
            mediaStore.deleteFileSafely(media.thumbnailPath)
            mediaStore.deleteFileSafely(media.originalLocalPath)
        }
        touchReport(media.reportId)
    }

    suspend fun duplicateReportAsDraft(sourceId: String): ReportEntity? = withContext(Dispatchers.IO) {
        val bundle = loadBundle(sourceId) ?: return@withContext null
        val newReport = createDraftReport(
            projectId = bundle.report.projectId,
            docType = DocType.valueOf(bundle.report.docType)
        ).copy(
            outputLanguage = bundle.report.outputLanguage,
            location = bundle.report.location,
            purpose = bundle.report.purpose,
            summaryEn = bundle.report.summaryEn,
            summaryAr = bundle.report.summaryAr,
            generalCommentsEn = "", // Clear conclusions needing reconfirmation
            generalCommentsAr = "",
            includeSignature = false,
            issuedAtIso = null,
            frozenSnapshotJson = null,
            frozenPdfPath = null,
            sampleFlag = scope.isSampleSandbox
        )
        db.reportDao().upsert(newReport)
        val itemIdMap = mutableMapOf<String, String>()
        val newItems = bundle.items.mapIndexed { idx, it ->
            val newId = UUID.randomUUID().toString()
            itemIdMap[it.id] = newId
            it.copy(
                id = newId,
                reportId = newReport.id,
                orderIndex = idx,
                confirmedDate = "", // Require reconfirmation
                aiApproved = false, // Clear old approvals
                createdAtMillis = System.currentTimeMillis(),
                updatedAtMillis = System.currentTimeMillis()
            )
        }
        db.reportItemDao().upsertAll(newItems)
        db.attendeeDao().upsertAll(
            bundle.attendees.map { it.copy(id = UUID.randomUUID().toString(), reportId = newReport.id) }
        )
        db.mediaDao().upsertAll(
            bundle.media.mapNotNull { m ->
                val mappedItem = itemIdMap[m.itemId] ?: return@mapNotNull null
                m.copy(id = UUID.randomUUID().toString(), reportId = newReport.id, itemId = mappedItem)
            }
        )
        newReport
    }

    suspend fun createRevisionFromIssued(issuedReportId: String): ReportEntity? = withContext(Dispatchers.IO) {
        val bundle = loadBundle(issuedReportId) ?: return@withContext null
        val nextRev = bundle.report.revisionNumber + 1
        val baseRef = bundle.report.referenceCode.replace(Regex("-R\\d{2}$"), "")
        val revRef = String.format(java.util.Locale.US, "%s-R%02d", baseRef, nextRev)
        val revReport = bundle.report.copy(
            id = UUID.randomUUID().toString(),
            status = if (scope.isSampleSandbox) ReportStatus.SAMPLE.name else ReportStatus.DRAFT.name,
            referenceCode = revRef,
            revisionNumber = nextRev,
            parentReportId = issuedReportId,
            includeSignature = false,
            issuedAtIso = null,
            frozenSnapshotJson = null,
            frozenPdfPath = null,
            createdAtMillis = System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )
        db.reportDao().upsert(revReport)
        val itemIdMap = mutableMapOf<String, String>()
        db.reportItemDao().upsertAll(
            bundle.items.map {
                val nid = UUID.randomUUID().toString()
                itemIdMap[it.id] = nid
                it.copy(id = nid, reportId = revReport.id, aiApproved = false)
            }
        )
        db.attendeeDao().upsertAll(
            bundle.attendees.map { it.copy(id = UUID.randomUUID().toString(), reportId = revReport.id) }
        )
        db.mediaDao().upsertAll(
            bundle.media.mapNotNull { m ->
                val nid = itemIdMap[m.itemId] ?: return@mapNotNull null
                m.copy(id = UUID.randomUUID().toString(), reportId = revReport.id, itemId = nid)
            }
        )
        revReport
    }

    /**
     * Issues a report: reserves a unique final reference (transactional in Firestore when online),
     * freezes snapshot JSON & PDF path, and locks it against future mutation.
     */
    suspend fun issueReport(
        reportId: String,
        includeSignature: Boolean,
        frozenPdfPath: String?
    ): Result<ReportEntity> = withContext(Dispatchers.IO) {
        val bundle = loadBundle(reportId) ?: return@withContext Result.failure(IllegalStateException("Report not found."))
        val projCode = bundle.project?.projectCode ?: "PRJ"
        val finalRef = if (bundle.report.revisionNumber > 0 || scope.isSampleSandbox) {
            bundle.report.referenceCode
        } else {
            val reserved = firestoreSync?.reserveNextReference(projCode, bundle.report.docType)
            reserved?.getOrNull() ?: bundle.report.referenceCode
        }

        val p = prefs.observeForScope(scope).first()
        val snapshotJson = buildSnapshotJson(bundle, p.profile, finalRef)
        val issued = bundle.report.copy(
            status = ReportStatus.ISSUED.name,
            referenceCode = finalRef,
            includeSignature = includeSignature,
            issuedAtIso = DubaiTime.nowIsoOffset(),
            frozenSnapshotJson = snapshotJson,
            frozenPdfPath = frozenPdfPath,
            syncPending = !scope.isSampleSandbox,
            updatedAtMillis = System.currentTimeMillis()
        )
        db.reportDao().upsert(issued)
        if (!scope.isSampleSandbox) {
            val res = firestoreSync?.syncReport(issued, bundle.items, bundle.attendees)
            if (res?.isSuccess == true) db.reportDao().upsert(issued.copy(syncPending = false))
            else enqueueJob("SYNC_REPORT", issued.id, "rep_${issued.id}", res?.exceptionOrNull()?.message)
        }
        Result.success(issued)
    }

    suspend fun deleteReport(reportId: String) = withContext(Dispatchers.IO) {
        val r = db.reportDao().getById(reportId) ?: return@withContext
        if (r.status == ReportStatus.ISSUED.name) return@withContext
        db.reportDao().deleteById(reportId)
    }

    suspend fun loadBundle(reportId: String): ReportBundle? = withContext(Dispatchers.IO) {
        val report = db.reportDao().getById(reportId) ?: return@withContext null
        val project = db.projectDao().getById(report.projectId)
        val items = db.reportItemDao().getByReport(reportId)
        val attendees = db.attendeeDao().getByReport(reportId)
        val media = db.mediaDao().getByReport(reportId)
        ReportBundle(report, project, items, attendees, media)
    }

    suspend fun saveTemplate(template: TemplateEntity) = withContext(Dispatchers.IO) {
        db.templateDao().upsert(template)
    }

    suspend fun deleteTemplate(id: String) = withContext(Dispatchers.IO) {
        db.templateDao().deleteById(id)
    }

    suspend fun syncPendingQueue(): Int = withContext(Dispatchers.IO) {
        if (scope.isSampleSandbox) return@withContext 0
        val jobs = db.pendingJobDao().observeAll().first()
        var succeeded = 0
        jobs.forEach { job ->
            val ok = when (job.jobType) {
                "SYNC_PROJECT" -> {
                    val p = db.projectDao().getById(job.targetId) ?: return@forEach
                    val r = firestoreSync?.syncProject(p)
                    if (r?.isSuccess == true) { db.projectDao().upsert(p.copy(syncPending = false)); true } else false
                }
                "SYNC_REPORT" -> {
                    val b = loadBundle(job.targetId) ?: return@forEach
                    val r = firestoreSync?.syncReport(b.report, b.items, b.attendees)
                    if (r?.isSuccess == true) { db.reportDao().upsert(b.report.copy(syncPending = false)); true } else false
                }
                "SYNC_PROFILE" -> {
                    val pr = prefs.observeForScope(scope).first()
                    firestoreSync?.syncProfile(pr)?.isSuccess == true
                }
                else -> false
            }
            if (ok) {
                db.pendingJobDao().deleteById(job.id)
                succeeded++
            } else {
                db.pendingJobDao().upsert(job.copy(attempts = job.attempts + 1, updatedAtMillis = System.currentTimeMillis()))
            }
        }
        succeeded
    }

    suspend fun saveProfileAndSync(profile: OfficeEngineerProfile) = withContext(Dispatchers.IO) {
        prefs.saveProfile(scope, profile)
        if (!scope.isSampleSandbox) {
            val snap = prefs.observeForScope(scope).first()
            val res = firestoreSync?.syncProfile(snap)
            if (res?.isFailure == true) enqueueJob("SYNC_PROFILE", "main", "profile_main", res.exceptionOrNull()?.message)
        }
    }

    suspend fun saveSignature(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val path = mediaStore.saveSignatureBitmap(scope, bitmap)
        val p = prefs.observeForScope(scope).first()
        prefs.saveProfile(scope, p.profile.copy(signatureLocalPath = path))
        path
    }

    suspend fun clearAllLocalScopeData() = withContext(Dispatchers.IO) {
        mediaStore.clearScopeMedia(scope)
        prefs.clearScope(scope)
        SiteNoteDatabase.wipeDatabaseForScope(context, scope)
    }

    private suspend fun enqueueJob(type: String, targetId: String, idempotencyKey: String, error: String?) {
        val existing = db.pendingJobDao().getByKey(idempotencyKey)
        db.pendingJobDao().upsert(
            (existing ?: PendingJobEntity(idempotencyKey = idempotencyKey, jobType = type, targetId = targetId))
                .copy(lastError = error, updatedAtMillis = System.currentTimeMillis())
        )
    }

    private suspend fun touchReport(reportId: String) {
        val r = db.reportDao().getById(reportId) ?: return
        if (r.status == ReportStatus.ISSUED.name) return
        db.reportDao().upsert(r.copy(syncPending = !scope.isSampleSandbox, updatedAtMillis = System.currentTimeMillis()))
    }

    private fun buildSnapshotJson(bundle: ReportBundle, profile: OfficeEngineerProfile, finalRef: String): String {
        return JSONObject().apply {
            put("referenceCode", finalRef)
            put("companyNameEn", profile.companyNameEn)
            put("companyNameAr", profile.companyNameAr)
            put("engineerName", bundle.report.engineerName.ifBlank { profile.engineerName })
            put("projectCode", bundle.project?.projectCode.orEmpty())
            put("projectName", bundle.project?.name.orEmpty())
            put("itemCount", bundle.items.size)
            put("items", JSONArray().apply {
                bundle.items.forEach {
                    put(JSONObject().apply {
                        put("num", it.stableNumber)
                        put("title", it.titleEn.ifBlank { it.titleAr })
                        put("status", it.status)
                    })
                }
            })
        }.toString()
    }
}
