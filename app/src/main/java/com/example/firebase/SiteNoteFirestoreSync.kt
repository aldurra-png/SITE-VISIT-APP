package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.AttendeeEntity
import com.example.data.OfficeEngineerProfile
import com.example.data.ProjectEntity
import com.example.data.ReportEntity
import com.example.data.ReportItemEntity
import com.example.data.UserPrefsSnapshot
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Syncs structured text metadata only to /users/{uid}/... in the provisioned named database.
 * Photos, audio recordings, signatures, internal notes, and exported PDFs never leave the device.
 */
class SiteNoteFirestoreSync(context: Context) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before cloud sync.")

    suspend fun syncProfile(prefs: UserPrefsSnapshot): Result<Unit> {
        var path = "users/unauthenticated/profile/main"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("profile").document("main")
            path = ref.path
            val existing = ref.get().await()
            val baseMap = mutableMapOf<String, Any?>(
                "engineerName" to prefs.profile.engineerName.take(120),
                "engineerTitle" to prefs.profile.engineerTitle.take(120),
                "companyNameEn" to prefs.profile.companyNameEn.take(180),
                "companyNameAr" to prefs.profile.companyNameAr.take(180),
                "companyContact" to prefs.profile.companyContact.take(300),
                "companyFooter" to prefs.profile.companyFooter.take(240),
                "uiLanguage" to prefs.uiLanguage.name,
                "defaultOutputLanguage" to prefs.defaultOutputLanguage.name,
                "defaultDictationLanguage" to prefs.defaultDictationLanguage.name,
                "themeMode" to prefs.themeMode.name,
                "aiAudioConsentAccepted" to prefs.aiAudioConsentAccepted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                ref.update(baseMap.filterValues { it != null }).await()
            } else {
                baseMap["userId"] = uid
                baseMap["createdAt"] = FieldValue.serverTimestamp()
                ref.set(baseMap.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncProject(project: ProjectEntity): Result<Unit> {
        var path = "users/unauthenticated/projects/${project.id}"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(project.id)
            val ref = db.collection("users").document(uid).collection("projects").document(docId)
            path = ref.path
            val existing = ref.get().await()
            val payload = mutableMapOf<String, Any?>(
                "projectCode" to project.projectCode.trim().take(40).ifBlank { "PRJ" },
                "name" to project.name.trim().take(160).ifBlank { "Untitled" },
                "location" to project.location.take(200),
                "plotNumber" to project.plotNumber.take(80),
                "ownerName" to project.ownerName.take(160),
                "mainContractor" to project.mainContractor.take(160),
                "consultantName" to project.consultantName.take(160),
                "assignedEngineer" to project.assignedEngineer.take(120),
                "description" to project.description.take(1000),
                "archived" to project.archived,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                ref.update(payload.filterValues { it != null }).await()
            } else {
                payload["userId"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncReport(
        report: ReportEntity,
        items: List<ReportItemEntity>,
        attendees: List<AttendeeEntity>
    ): Result<Unit> {
        var path = "users/unauthenticated/reports/${report.id}"
        return try {
            val uid = requireUserId()
            val reportDocId = sanitizeDocId(report.id)
            val projectDocId = sanitizeDocId(report.projectId)
            val ref = db.collection("users").document(uid).collection("reports").document(reportDocId)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists() && existing.getString("status") == "ISSUED") {
                // Already frozen on server — never mutate an issued report
                return Result.success(Unit)
            }

            val attendeesSummary = attendees.joinToString("; ") {
                listOf(it.name, it.company, it.role).filter { s -> s.isNotBlank() }.joinToString(" - ")
            }.take(4000)

            val payload = mutableMapOf<String, Any?>(
                "status" to report.status,
                "referenceCode" to report.referenceCode.take(80),
                "revisionNumber" to report.revisionNumber.coerceIn(0, 99),
                "parentReportId" to report.parentReportId?.let { sanitizeDocId(it) },
                "outputLanguage" to report.outputLanguage,
                "eventDateDubai" to report.eventDateDubai.take(40),
                "location" to report.location.take(240),
                "purpose" to report.purpose.take(500),
                "summaryEn" to report.summaryEn.take(4000),
                "summaryAr" to report.summaryAr.take(4000),
                "nextMeetingDate" to report.nextMeetingDate.take(80),
                "generalCommentsEn" to report.generalCommentsEn.take(4000),
                "generalCommentsAr" to report.generalCommentsAr.take(4000),
                "attendeesSummary" to attendeesSummary,
                "itemsCount" to items.size.coerceIn(0, 500),
                "issuedAtIso" to report.issuedAtIso?.take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (existing.exists()) {
                ref.update(payload.filterValues { it != null }).await()
            } else {
                payload["userId"] = uid
                payload["projectId"] = projectDocId
                payload["docType"] = report.docType
                payload["sampleFlag"] = report.sampleFlag
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload.filterValues { it != null }).await()
            }

            // Sync report text items only (internalNote, rawTranscript omitted for privacy)
            items.forEach { item ->
                val itemDocId = sanitizeDocId(item.id)
                val itemRef = ref.collection("items").document(itemDocId)
                val existingItem = itemRef.get().await()
                val itemMap = mutableMapOf<String, Any?>(
                    "orderIndex" to item.orderIndex.coerceIn(0, 5000),
                    "itemType" to item.itemType,
                    "trade" to item.trade.take(80),
                    "titleEn" to item.titleEn.take(240),
                    "titleAr" to item.titleAr.take(240),
                    "locationEn" to item.locationEn.take(240),
                    "locationAr" to item.locationAr.take(240),
                    "bodyEn" to item.bodyEn.take(4000),
                    "bodyAr" to item.bodyAr.take(4000),
                    "actionEn" to item.actionEn.take(4000),
                    "actionAr" to item.actionAr.take(4000),
                    "responsibleParty" to item.responsibleParty.take(200),
                    "dueText" to item.dueText.take(200),
                    "confirmedDate" to item.confirmedDate.take(60),
                    "priority" to item.priority?.take(40),
                    "status" to item.status.take(40),
                    "linkedFromItemId" to item.linkedFromItemId?.let { sanitizeDocId(it) },
                    "sourceExcerpt" to item.sourceExcerpt.take(2000),
                    "aiApproved" to item.aiApproved,
                    "reviewFlagsText" to item.reviewFlagsJson.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existingItem.exists()) {
                    itemRef.update(itemMap.filterValues { it != null }).await()
                } else {
                    itemMap["userId"] = uid
                    itemMap["reportId"] = reportDocId
                    itemMap["stableNumber"] = item.stableNumber.coerceIn(1, 5000)
                    itemMap["createdAt"] = FieldValue.serverTimestamp()
                    itemRef.set(itemMap.filterValues { it != null }).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Transactionally reserves the next unique sequence number for (projectCode, docType)
     * so two devices of the same engineer can never issue duplicate references.
     */
    suspend fun reserveNextReference(projectCode: String, docType: String): Result<String> {
        val cleanCode = projectCode.uppercase().replace(Regex("[^A-Z0-9_-]"), "-").take(24).ifBlank { "PRJ" }
        val counterId = sanitizeDocId("${cleanCode}_${docType}")
        var path = "users/unauthenticated/counters/$counterId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("counters").document(counterId)
            path = ref.path
            val seq = db.runTransaction { txn ->
                val snap = txn.get(ref)
                val current = if (snap.exists()) (snap.getLong("nextSequence") ?: 0L).toInt() else 0
                val next = current + 1
                if (snap.exists()) {
                    txn.update(
                        ref,
                        mapOf("nextSequence" to next, "updatedAt" to FieldValue.serverTimestamp())
                    )
                } else {
                    txn.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "nextSequence" to next,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                next
            }.await()
            val refCode = String.format(java.util.Locale.US, "%s-%s-%03d", cleanCode, docType, seq)
            Result.success(refCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteProjects(): Result<List<ProjectEntity>> {
        var path = "users/unauthenticated/projects"
        return try {
            val uid = requireUserId()
            path = "users/$uid/projects"
            val snap = db.collection("users").document(uid).collection("projects").get().await()
            val list = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                ProjectEntity(
                    id = doc.id,
                    ownerUid = uid,
                    projectCode = (data["projectCode"] as? String).orEmpty(),
                    name = (data["name"] as? String).orEmpty(),
                    location = (data["location"] as? String).orEmpty(),
                    plotNumber = (data["plotNumber"] as? String).orEmpty(),
                    ownerName = (data["ownerName"] as? String).orEmpty(),
                    mainContractor = (data["mainContractor"] as? String).orEmpty(),
                    consultantName = (data["consultantName"] as? String).orEmpty()
                        .ifBlank { "Al Durra Engineering Consultants" },
                    assignedEngineer = (data["assignedEngineer"] as? String).orEmpty(),
                    description = (data["description"] as? String).orEmpty(),
                    archived = (data["archived"] as? Boolean) ?: false,
                    syncPending = false,
                    createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: System.currentTimeMillis()
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val userDoc = db.collection("users").document(uid)
            val projects = userDoc.collection("projects").get().await()
            projects.documents.forEach { it.reference.delete().await() }
            val reports = userDoc.collection("reports").get().await()
            reports.documents.forEach { rep ->
                if (rep.getString("status") != "ISSUED") {
                    val items = rep.reference.collection("items").get().await()
                    items.documents.forEach { it.reference.delete().await() }
                    rep.reference.delete().await()
                }
            }
            userDoc.collection("profile").document("main").delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "doc" }

    companion object {
        fun isTransientError(e: Throwable): Boolean {
            val code = (generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull())?.code
            return code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
        }
    }
}
