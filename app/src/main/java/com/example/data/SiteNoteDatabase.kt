package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY archived ASC, updatedAtMillis DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE syncPending = 1")
    suspend fun getPendingSync(): List<ProjectEntity>

    @Upsert
    suspend fun upsert(project: ProjectEntity)

    @Upsert
    suspend fun upsertAll(projects: List<ProjectEntity>)

    @Query("UPDATE projects SET archived = :archived, syncPending = 1, updatedAtMillis = :now WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int
}

@Dao
interface ReportDao {
    @Query("SELECT * FROM reports ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE projectId = :projectId ORDER BY updatedAtMillis DESC")
    fun observeByProject(projectId: String): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ReportEntity?>

    @Query("SELECT * FROM reports WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReportEntity?

    @Query("SELECT * FROM reports WHERE projectId = :projectId AND docType = :docType")
    suspend fun getByProjectAndType(projectId: String, docType: String): List<ReportEntity>

    @Query("SELECT * FROM reports WHERE syncPending = 1")
    suspend fun getPendingSync(): List<ReportEntity>

    @Upsert
    suspend fun upsert(report: ReportEntity)

    @Query("DELETE FROM reports WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM reports")
    suspend fun count(): Int
}

@Dao
interface ReportItemDao {
    @Query("SELECT * FROM report_items WHERE reportId = :reportId ORDER BY orderIndex ASC, stableNumber ASC")
    fun observeByReport(reportId: String): Flow<List<ReportItemEntity>>

    @Query("SELECT * FROM report_items WHERE reportId = :reportId ORDER BY orderIndex ASC, stableNumber ASC")
    suspend fun getByReport(reportId: String): List<ReportItemEntity>

    @Query("SELECT COALESCE(MAX(stableNumber), 0) FROM report_items WHERE reportId = :reportId")
    suspend fun maxStableNumber(reportId: String): Int

    @Query("SELECT ri.* FROM report_items ri INNER JOIN reports r ON ri.reportId = r.id WHERE r.projectId = :projectId AND ri.status != 'CLOSED' AND r.id != :excludeReportId ORDER BY r.updatedAtMillis DESC, ri.stableNumber ASC")
    suspend fun getOpenItemsForProject(projectId: String, excludeReportId: String): List<ReportItemEntity>

    @Upsert
    suspend fun upsert(item: ReportItemEntity)

    @Upsert
    suspend fun upsertAll(items: List<ReportItemEntity>)

    @Update
    suspend fun updateAll(items: List<ReportItemEntity>)

    @Query("DELETE FROM report_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM report_items WHERE reportId = :reportId")
    suspend fun deleteByReport(reportId: String)
}

@Dao
interface AttendeeDao {
    @Query("SELECT * FROM attendees WHERE reportId = :reportId ORDER BY name ASC")
    fun observeByReport(reportId: String): Flow<List<AttendeeEntity>>

    @Query("SELECT * FROM attendees WHERE reportId = :reportId ORDER BY name ASC")
    suspend fun getByReport(reportId: String): List<AttendeeEntity>

    @Upsert
    suspend fun upsert(attendee: AttendeeEntity)

    @Upsert
    suspend fun upsertAll(attendees: List<AttendeeEntity>)

    @Query("DELETE FROM attendees WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items WHERE reportId = :reportId ORDER BY orderIndex ASC, createdAtMillis ASC")
    fun observeByReport(reportId: String): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE reportId = :reportId ORDER BY orderIndex ASC, createdAtMillis ASC")
    suspend fun getByReport(reportId: String): List<MediaEntity>

    @Query("SELECT * FROM media_items WHERE itemId = :itemId ORDER BY orderIndex ASC, createdAtMillis ASC")
    suspend fun getByItem(itemId: String): List<MediaEntity>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaEntity?

    @Upsert
    suspend fun upsert(media: MediaEntity)

    @Upsert
    suspend fun upsertAll(items: List<MediaEntity>)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM media_items WHERE itemId = :itemId")
    suspend fun deleteByItem(itemId: String)
}

@Dao
interface PendingJobDao {
    @Query("SELECT * FROM pending_jobs ORDER BY createdAtMillis ASC")
    fun observeAll(): Flow<List<PendingJobEntity>>

    @Query("SELECT * FROM pending_jobs WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getByKey(key: String): PendingJobEntity?

    @Upsert
    suspend fun upsert(job: PendingJobEntity)

    @Query("DELETE FROM pending_jobs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM pending_jobs")
    suspend fun clearAll()
}

@Dao
interface TemplateDao {
    @Query("SELECT * FROM templates ORDER BY trade ASC, titleEn ASC")
    fun observeAll(): Flow<List<TemplateEntity>>

    @Query("SELECT COUNT(*) FROM templates")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(template: TemplateEntity)

    @Upsert
    suspend fun upsertAll(templates: List<TemplateEntity>)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        ProjectEntity::class,
        ReportEntity::class,
        ReportItemEntity::class,
        AttendeeEntity::class,
        MediaEntity::class,
        PendingJobEntity::class,
        TemplateEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SiteNoteDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun reportDao(): ReportDao
    abstract fun reportItemDao(): ReportItemDao
    abstract fun attendeeDao(): AttendeeDao
    abstract fun mediaDao(): MediaDao
    abstract fun pendingJobDao(): PendingJobDao
    abstract fun templateDao(): TemplateDao

    companion object {
        private val instances = mutableMapOf<String, SiteNoteDatabase>()

        @Synchronized
        fun getForScope(context: Context, scope: AccountScope): SiteNoteDatabase {
            val key = scope.partitionKey
            return instances[key] ?: Room.databaseBuilder(
                context.applicationContext,
                SiteNoteDatabase::class.java,
                "sitenote_${key}.db"
            ).build().also { instances[key] = it }
        }

        @Synchronized
        fun closeForScope(scope: AccountScope) {
            instances.remove(scope.partitionKey)?.close()
        }

        @Synchronized
        fun closeAllExcept(scope: AccountScope?) {
            val keep = scope?.partitionKey
            val toClose = instances.keys.filter { it != keep }
            toClose.forEach { key -> instances.remove(key)?.close() }
        }

        fun wipeDatabaseForScope(context: Context, scope: AccountScope) {
            closeForScope(scope)
            context.applicationContext.deleteDatabase("sitenote_${scope.partitionKey}.db")
        }
    }
}
