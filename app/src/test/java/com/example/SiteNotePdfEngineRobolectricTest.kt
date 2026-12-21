package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AttendeeEntity
import com.example.data.DocType
import com.example.data.ItemStatus
import com.example.data.ItemType
import com.example.data.OfficeEngineerProfile
import com.example.data.OutputLanguage
import com.example.data.PdfQualityPreset
import com.example.data.ProjectEntity
import com.example.data.ReportBundle
import com.example.data.ReportEntity
import com.example.data.ReportItemEntity
import com.example.data.ReportStatus
import com.example.pdf.SiteNotePdfEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SiteNotePdfEngineRobolectricTest {

    private fun sampleProject() = ProjectEntity(
        id = "p-demo",
        ownerUid = "debug_sample",
        projectCode = "DEMO-01",
        name = "Al Wasl Villa (Sample)",
        location = "Dubai, Al Wasl",
        plotNumber = "354-182",
        ownerName = "Demo Owner",
        mainContractor = "Demo Contracting LLC",
        consultantName = "Al Durra Engineering Consultants",
        assignedEngineer = "Eng. Ahmed"
    )

    private fun sampleProfile() = OfficeEngineerProfile(
        engineerName = "Eng. Ahmed",
        engineerTitle = "Resident Engineer",
        companyNameEn = "Al Durra Engineering Consultants",
        companyNameAr = "الدرة للاستشارات الهندسية"
    )

    @Test
    fun `filename format matches project ref date language and revision contract`() {
        val enBundle = ReportBundle(
            report = ReportEntity(
                id = "r1",
                ownerUid = "debug_sample",
                projectId = "p-demo",
                docType = DocType.SVR.name,
                status = ReportStatus.SAMPLE.name,
                referenceCode = "DEMO-01-SVR-001",
                outputLanguage = OutputLanguage.EN.name,
                eventDateIso = "2026-12-21",
                sampleFlag = true
            ),
            project = sampleProject(),
            items = emptyList(),
            attendees = emptyList(),
            media = emptyList()
        )
        assertEquals("DEMO-01_SVR-001_2026-12-21_EN.pdf", SiteNotePdfEngine.buildFileName(enBundle))

        val revBundle = enBundle.copy(
            report = enBundle.report.copy(
                referenceCode = "DEMO-01-MOM-001-R01",
                docType = DocType.MOM.name,
                revisionNumber = 1,
                outputLanguage = OutputLanguage.AR.name
            )
        )
        assertEquals("DEMO-01_MOM-001-R01_2026-12-21_AR.pdf", SiteNotePdfEngine.buildFileName(revBundle))
    }

    @Test
    fun `English 1-observation SVR paginates onto 1 page and formats sample share message`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bundle = ReportBundle(
            report = ReportEntity(
                id = "r-en",
                ownerUid = "debug_sample",
                projectId = "p-demo",
                docType = DocType.SVR.name,
                status = ReportStatus.SAMPLE.name,
                referenceCode = "DEMO-01-SVR-001",
                outputLanguage = OutputLanguage.EN.name,
                eventDateIso = "2026-12-21",
                summaryEn = "Routine site inspection focusing on internal plastering and door opening verification.",
                sampleFlag = true
            ),
            project = sampleProject(),
            items = listOf(
                ReportItemEntity(
                    id = "i1",
                    reportId = "r-en",
                    stableNumber = 1,
                    orderIndex = 0,
                    itemType = ItemType.OBSERVATION.name,
                    trade = "Finishing",
                    titleEn = "Hollow plaster adjacent to Majlis door",
                    bodyEn = "Hollow plaster detected adjacent to the Majlis door during tapping check.",
                    actionEn = "Rectify hollow area prior to primer and painting.",
                    responsibleParty = "Main Contractor",
                    dueText = "Before painting",
                    status = ItemStatus.OPEN.name
                )
            ),
            attendees = emptyList(),
            media = emptyList()
        )

        val pages = SiteNotePdfEngine.estimatePageCount(context, bundle, sampleProfile(), PdfQualityPreset.STANDARD)
        assertTrue("Expected compact short SVR (1..2 pages under Robolectric stub metrics), got $pages", pages in 1..2)

        val shareMsg = SiteNotePdfEngine.buildShareMessage(bundle)
        assertTrue(shareMsg.contains("[SAMPLE]"))
        assertTrue(shareMsg.contains("DEMO-01-SVR-001"))
        assertTrue(shareMsg.contains("Items: 1"))
    }

    @Test
    fun `Arabic 10-item MOM with mixed LTR codes and pending proposal spans multiple pages`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val items = (1..10).map { idx ->
            ReportItemEntity(
                id = "mom-$idx",
                reportId = "r-ar",
                stableNumber = idx,
                orderIndex = idx - 1,
                itemType = if (idx == 2) ItemType.PENDING_PROPOSAL.name else ItemType.AGREED_ACTION.name,
                trade = "MEP",
                titleAr = "بند رقم $idx — فحص فتحة AD-183 بعرض 220 cm",
                bodyAr = "ملاحظة تجريبية مطولة تحتوي على أرقام ورموز لاتينية مثل AD-183 و 220 cm وأعمال MEP للتحقق من تنسيق النص العربي وتقسيم الصفحات بدقة. ".repeat(3),
                actionAr = if (idx == 2) "بانتظار موافقة الاستشاري — لا يوجد موعد ملزم" else "تقديم الشوب دروينج المعتمد خلال الموعد المحدد",
                responsibleParty = "المقاول الرئيسي",
                dueText = if (idx == 2) "الخميس (مقترح)" else "2026-12-28",
                status = if (idx == 2) ItemStatus.PENDING_APPROVAL.name else ItemStatus.OPEN.name
            )
        }
        val bundle = ReportBundle(
            report = ReportEntity(
                id = "r-ar",
                ownerUid = "debug_sample",
                projectId = "p-demo",
                docType = DocType.MOM.name,
                status = ReportStatus.SAMPLE.name,
                referenceCode = "DEMO-01-MOM-001",
                outputLanguage = OutputLanguage.AR.name,
                eventDateIso = "2026-12-21",
                summaryAr = "محضر اجتماع متابعة أسبوعي لمشروع AD-183.",
                sampleFlag = true
            ),
            project = sampleProject(),
            items = items,
            attendees = listOf(
                AttendeeEntity(reportId = "r-ar", name = "م. أحمد", company = "الدرة للاستشارات الهندسية", role = "مهندس موقع"),
                AttendeeEntity(reportId = "r-ar", name = "م. طارق", company = "شركة المقاولات التجريبية", role = "مدير مشروع")
            ),
            media = emptyList()
        )

        val pages = SiteNotePdfEngine.estimatePageCount(context, bundle, sampleProfile(), PdfQualityPreset.WHATSAPP_COMPACT)
        assertTrue("Expected multi-page pagination for 10 long Arabic items, got $pages", pages >= 2)

        val arMsg = SiteNotePdfEngine.buildShareMessage(bundle)
        assertTrue(arMsg.contains("[نموذج تجريبي]"))
        assertTrue(arMsg.contains("محضر اجتماع"))
        assertTrue(arMsg.contains("DEMO-01-MOM-001"))
        assertTrue(arMsg.contains("عدد البنود: 10"))
    }
}
