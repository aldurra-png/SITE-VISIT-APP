package com.example.data

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.TimeZone
import java.util.UUID

enum class DocType { SVR, MOM }
enum class ReportStatus { DRAFT, ISSUED, SAMPLE }
enum class OutputLanguage { EN, AR }
enum class UiLanguage { EN, AR }
enum class DictationLanguage { AR_EG, EN, MIXED }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ItemType {
    OBSERVATION,
    CONFIRMED_DECISION,
    AGREED_ACTION,
    DISCUSSION,
    REQUEST,
    PENDING_PROPOSAL
}

enum class ItemPriority { LOW, MEDIUM, HIGH, CRITICAL }
enum class ItemStatus { OPEN, IN_PROGRESS, PENDING_APPROVAL, CLOSED }

enum class PdfQualityPreset {
    STANDARD,
    WHATSAPP_COMPACT
}

sealed interface AccountScope {
    val partitionKey: String
    val isSampleSandbox: Boolean

    data object SampleSandbox : AccountScope {
        override val partitionKey: String = "debug_sample"
        override val isSampleSandbox: Boolean = true
    }

    data class AuthenticatedUser(val uid: String, val email: String? = null) : AccountScope {
        override val partitionKey: String = "user_${uid.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
        override val isSampleSandbox: Boolean = false
    }
}

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUid: String,
    val projectCode: String,
    val name: String,
    val location: String = "",
    val plotNumber: String = "",
    val ownerName: String = "",
    val mainContractor: String = "",
    val consultantName: String = "Al Durra Engineering Consultants",
    val assignedEngineer: String = "",
    val description: String = "",
    val localPhotoPath: String? = null,
    val archived: Boolean = false,
    val syncPending: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reports",
    indices = [Index("projectId"), Index("status"), Index("docType")]
)
data class ReportEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerUid: String,
    val projectId: String,
    val docType: String = DocType.SVR.name,
    val status: String = ReportStatus.DRAFT.name,
    val referenceCode: String,
    val provisionalRef: String? = null,
    val revisionNumber: Int = 0,
    val parentReportId: String? = null,
    val outputLanguage: String = OutputLanguage.EN.name,
    val eventDateDubai: String = DubaiTime.nowDisplay(),
    val eventDateIso: String = DubaiTime.todayIso(),
    val location: String = "",
    val purpose: String = "",
    val summaryEn: String = "",
    val summaryAr: String = "",
    val nextMeetingDate: String = "",
    val generalCommentsEn: String = "",
    val generalCommentsAr: String = "",
    val engineerName: String = "",
    val engineerTitle: String = "",
    val includeSignature: Boolean = false,
    val sampleFlag: Boolean = false,
    val translationNeedsReview: Boolean = false,
    val issuedAtIso: String? = null,
    val frozenSnapshotJson: String? = null,
    val frozenPdfPath: String? = null,
    val syncPending: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "report_items",
    foreignKeys = [
        ForeignKey(
            entity = ReportEntity::class,
            parentColumns = ["id"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("reportId")]
)
data class ReportItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val reportId: String,
    val stableNumber: Int,
    val orderIndex: Int,
    val itemType: String = ItemType.OBSERVATION.name,
    val trade: String = "",
    val titleEn: String = "",
    val titleAr: String = "",
    val locationEn: String = "",
    val locationAr: String = "",
    val bodyEn: String = "",
    val bodyAr: String = "",
    val actionEn: String = "",
    val actionAr: String = "",
    val responsibleParty: String = "",
    val dueText: String = "",
    val confirmedDate: String = "",
    val priority: String? = null,
    val status: String = ItemStatus.OPEN.name,
    val linkedFromItemId: String? = null,
    val linkedFromRefLabel: String? = null,
    val rawTranscript: String = "",
    val correctedSource: String = "",
    val sourceExcerpt: String = "",
    val aiApproved: Boolean = false,
    val reviewFlagsJson: String = "[]",
    val internalNote: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendees",
    foreignKeys = [
        ForeignKey(
            entity = ReportEntity::class,
            parentColumns = ["id"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("reportId")]
)
data class AttendeeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val reportId: String,
    val name: String,
    val company: String = "",
    val role: String = ""
)

@Entity(
    tableName = "media_items",
    foreignKeys = [
        ForeignKey(
            entity = ReportEntity::class,
            parentColumns = ["id"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("reportId"), Index("itemId")]
)
data class MediaEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val reportId: String,
    val itemId: String,
    val originalLocalPath: String,
    val annotatedLocalPath: String? = null,
    val thumbnailPath: String,
    val captionEn: String = "",
    val captionAr: String = "",
    val annotationsJson: String = "[]",
    val orderIndex: Int = 0,
    val beforePhotoFlag: Boolean = false,
    val sampleExampleFlag: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_jobs")
data class PendingJobEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val idempotencyKey: String,
    val jobType: String, // "SYNC_PROJECT", "SYNC_REPORT", "SYNC_PROFILE"
    val targetId: String,
    val attempts: Int = 0,
    val lastError: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val trade: String,
    val titleEn: String,
    val titleAr: String,
    val observationEn: String,
    val observationAr: String,
    val actionEn: String,
    val actionAr: String
)

@Keep
data class OfficeEngineerProfile(
    val engineerName: String = "",
    val engineerTitle: String = "Site Engineer",
    val companyNameEn: String = "Al Durra Engineering Consultants",
    val companyNameAr: String = "الدرة للاستشارات الهندسية",
    val companyContact: String = "",
    val companyFooter: String = "",
    val logoLocalPath: String? = null,
    val signatureLocalPath: String? = null
)

data class ReportBundle(
    val report: ReportEntity,
    val project: ProjectEntity?,
    val items: List<ReportItemEntity>,
    val attendees: List<AttendeeEntity>,
    val media: List<MediaEntity>
)

data class PhotoAnnotation(
    val id: String = UUID.randomUUID().toString(),
    val type: String, // "ARROW", "CIRCLE", "RECT", "TEXT"
    val colorHex: Long = 0xFFD32F2F,
    val x1: Float, // normalized 0..1
    val y1: Float,
    val x2: Float = x1,
    val y2: Float = y1,
    val label: String = ""
)

object DubaiTime {
    private val dubaiZone: TimeZone = TimeZone.getTimeZone("Asia/Dubai")

    fun nowDisplay(): String {
        val cal = java.util.Calendar.getInstance(dubaiZone)
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val min = cal.get(java.util.Calendar.MINUTE)
        return String.format(java.util.Locale.US, "%04d-%02d-%02d %02d:%02d", y, m, d, h, min)
    }

    fun todayIso(): String {
        val cal = java.util.Calendar.getInstance(dubaiZone)
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    fun nowIsoOffset(): String {
        val cal = java.util.Calendar.getInstance(dubaiZone)
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val min = cal.get(java.util.Calendar.MINUTE)
        return String.format(java.util.Locale.US, "%04d-%02d-%02dT%02d:%02d:00+04:00", y, m, d, h, min)
    }
}

object SiteTrades {
    val ALL = listOf(
        "Civil",
        "Structure",
        "Masonry",
        "Finishing",
        "Waterproofing",
        "Electrical",
        "Plumbing",
        "HVAC",
        "External works"
    )
}
