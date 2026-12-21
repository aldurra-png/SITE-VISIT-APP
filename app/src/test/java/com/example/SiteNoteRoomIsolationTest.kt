package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountScope
import com.example.data.DocType
import com.example.data.ItemStatus
import com.example.data.ItemType
import com.example.data.PreferencesStore
import com.example.data.PrivateMediaStore
import com.example.data.ProjectEntity
import com.example.data.ReportStatus
import com.example.data.SiteNoteDatabase
import com.example.data.SiteNoteRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SiteNoteRoomIsolationTest {

    private val scopeA = AccountScope.AuthenticatedUser("uid_alpha_1", "alpha@example.com")
    private val scopeB = AccountScope.AuthenticatedUser("uid_beta_2", "beta@example.com")

    @After
    fun tearDown() {
        SiteNoteDatabase.closeForScope(scopeA)
        SiteNoteDatabase.closeForScope(scopeB)
        SiteNoteDatabase.closeForScope(AccountScope.SampleSandbox)
    }

    @Test
    fun `UID partitions stay completely isolated across engineers`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbA = SiteNoteDatabase.getForScope(ctx, scopeA)
        val dbB = SiteNoteDatabase.getForScope(ctx, scopeB)

        dbA.projectDao().upsert(
            ProjectEntity(id = "p-secret-a", ownerUid = scopeA.partitionKey, projectCode = "ALP-01", name = "Alpha Villa")
        )
        val alphaList = dbA.projectDao().observeAll().first()
        val betaList = dbB.projectDao().observeAll().first()

        assertEquals(1, alphaList.size)
        assertTrue("Engineer B must not see Engineer A projects", betaList.isEmpty())
    }

    @Test
    fun `duplicate draft clears approvals and confirmed dates while revision keeps parent link`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = SiteNoteDatabase.getForScope(ctx, AccountScope.SampleSandbox)
        val media = PrivateMediaStore(ctx)
        val prefs = PreferencesStore(ctx)
        val repo = SiteNoteRepository(ctx, AccountScope.SampleSandbox, db, media, prefs, firestoreSync = null)

        val proj = ProjectEntity(id = "p-iso", ownerUid = AccountScope.SampleSandbox.partitionKey, projectCode = "ISO-1", name = "Isolation Test")
        repo.saveProject(proj)
        val report = repo.createDraftReport(proj.id, DocType.SVR)
        repo.addItem(
            reportId = report.id,
            itemType = ItemType.OBSERVATION,
            titleEn = "Approved snag",
            confirmedDate = "2026-12-25",
            status = ItemStatus.OPEN,
            aiApproved = true
        )

        val dup = repo.duplicateReportAsDraft(report.id)
        assertNotNull(dup)
        val dupBundle = repo.loadBundle(dup!!.id)
        assertEquals(1, dupBundle!!.items.size)
        assertFalse("Duplicated item must clear engineer approval", dupBundle.items.first().aiApproved)
        assertEquals("Duplicated item must clear confirmed date", "", dupBundle.items.first().confirmedDate)

        val issued = repo.issueReport(report.id, includeSignature = false, frozenPdfPath = null).getOrThrow()
        assertEquals(ReportStatus.ISSUED.name, issued.status)
        val rev = repo.createRevisionFromIssued(issued.id)
        assertNotNull(rev)
        assertEquals(issued.id, rev!!.parentReportId)
        assertEquals(1, rev.revisionNumber)
        assertTrue(rev.referenceCode.endsWith("-R01"))
    }
}
