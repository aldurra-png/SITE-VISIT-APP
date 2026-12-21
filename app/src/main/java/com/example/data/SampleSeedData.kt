package com.example.data

import com.example.R

object SampleSeedData {

    const val SAMPLE_PROJECT_ID = "demo-proj-01"
    const val SAMPLE_SVR_ID = "demo-svr-001"
    const val SAMPLE_MOM_ID = "demo-mom-001"

    fun defaultTemplates(): List<TemplateEntity> = listOf(
        TemplateEntity(
            id = "tpl-plaster-hollow",
            trade = "Finishing",
            titleEn = "Hollow-sounding plaster",
            titleAr = "تطبيل في أعمال البياض (البلاستر)",
            observationEn = "Hollow-sounding plaster was noted on the wall surface (draft template — verify exact location and extent).",
            observationAr = "تم ملاحظة تطبيل في البلاستر على سطح الجدار (قالب مسودة — يرجى تأكيد الموقع الدقيق).",
            actionEn = "Contractor is to rectify the affected plaster area before painting works.",
            actionAr = "على المقاول معالجة الجزء المتأثر من البلاستر قبل بدء أعمال الدهان."
        ),
        TemplateEntity(
            id = "tpl-waterproof-upstand",
            trade = "Waterproofing",
            titleEn = "Waterproofing upstand check",
            titleAr = "فحص وزرة العزل المائي (Upstand)",
            observationEn = "Waterproofing upstand termination requires site verification against approved shop drawings (draft — confirm height).",
            observationAr = "وزرة العزل المائي تحتاج تحقق ميداني مقارنةً بمخططات الشوب دروينج المعتمدة (مسودة — أكد الارتفاع).",
            actionEn = "Verify upstand height and submit inspection request before screed works.",
            actionAr = "التحقق من ارتفاع الوزرة وتقديم طلب فحص قبل أعمال السكريد."
        ),
        TemplateEntity(
            id = "tpl-db-label",
            trade = "Electrical",
            titleEn = "DB labelling & circuit schedule",
            titleAr = "تسمية لوحة التوزيع (DB) وجدول الدوائر",
            observationEn = "Distribution board (DB) circuit directory and labels are pending completion (draft template).",
            observationAr = "تسمية لوحة التوزيع الكهربائية وجدول الدوائر قيد الاستكمال (قالب مسودة).",
            actionEn = "Provide permanent circuit labels matching approved as-built layout.",
            actionAr = "توفير تسميات دائمة للدوائر مطابقة للمخططات."
        )
    )

    suspend fun seedIfEmpty(
        db: SiteNoteDatabase,
        mediaStore: PrivateMediaStore,
        scope: AccountScope
    ) {
        if (db.templateDao().count() == 0) {
            db.templateDao().upsertAll(defaultTemplates())
        }
        if (!scope.isSampleSandbox) return
        if (db.projectDao().count() > 0) return

        val (plasterPath, plasterThumb) = mediaStore.copyDrawableToMedia(
            scope = scope,
            resId = R.drawable.img_sample_plaster_defect_1797843021618,
            filePrefix = "sample_plaster_majlis"
        )
        val (openingPath, openingThumb) = mediaStore.copyDrawableToMedia(
            scope = scope,
            resId = R.drawable.img_sample_opening_check_1797843021681,
            filePrefix = "sample_opening_lintel"
        )

        val project = ProjectEntity(
            id = SAMPLE_PROJECT_ID,
            ownerUid = scope.partitionKey,
            projectCode = "DEMO-01",
            name = "Al Wasl Courtyard Villa (Sample)",
            location = "Al Wasl, Dubai (Fictional Sample)",
            plotNumber = "PLOT-DEMO-183",
            ownerName = "Sample Owner",
            mainContractor = "Sample Main Contractor LLC",
            consultantName = "Al Durra Engineering Consultants",
            assignedEngineer = "Sample Site Engineer",
            description = "Fictional sample project for testing SiteNote SVR & MOM workflows and bilingual A4 PDF export.",
            localPhotoPath = openingPath,
            archived = false,
            syncPending = false
        )
        db.projectDao().upsert(project)

        val svrReport = ReportEntity(
            id = SAMPLE_SVR_ID,
            ownerUid = scope.partitionKey,
            projectId = SAMPLE_PROJECT_ID,
            docType = DocType.SVR.name,
            status = ReportStatus.SAMPLE.name,
            referenceCode = "DEMO-01-SVR-001",
            revisionNumber = 0,
            outputLanguage = OutputLanguage.EN.name,
            eventDateDubai = "2026-12-21 10:30",
            eventDateIso = "2026-12-21",
            location = "Ground Floor — Majlis & Corridor (Sample)",
            purpose = "Routine finishing and masonry opening inspection (Sample)",
            summaryEn = "Two sample observations were recorded on the ground floor: hollow-sounding plaster beside the majlis door and an opening measurement discrepancy (220 cm vs 200 cm) with unapproved shop drawings.",
            summaryAr = "تم تسجيل ملاحظتين تجريبيتين بالدور الأرضي: تطبيل في البلاستر جنب باب المجلس، واختلاف قياس فتحة (220 سم مقابل 200 سم) مع عدم اعتماد الشوب دروينج.",
            generalCommentsEn = "Sample data only — verify all items and photos on site before issuing a real report.",
            generalCommentsAr = "بيانات تجريبية فقط — يجب مراجعة جميع البنود والصور بالموقع قبل إصدار أي تقرير حقيقي.",
            engineerName = "Sample Site Engineer",
            engineerTitle = "Site Engineer (Sample)",
            sampleFlag = true
        )
        db.reportDao().upsert(svrReport)

        val svrItems = listOf(
            ReportItemEntity(
                id = "demo-svr-item-1",
                reportId = SAMPLE_SVR_ID,
                stableNumber = 1,
                orderIndex = 0,
                itemType = ItemType.OBSERVATION.name,
                trade = "Finishing",
                titleEn = "Hollow-sounding plaster beside majlis door",
                titleAr = "تطبيل في البلاستر جنب باب المجلس",
                locationEn = "Ground floor, beside majlis door jamb",
                locationAr = "الدور الأرضي، بجانب حلق باب المجلس",
                bodyEn = "Hollow-sounding plaster was noted beside the majlis door.",
                bodyAr = "لوحظ تطبيل في البلاستر بجانب باب المجلس.",
                actionEn = "The contractor is to repair the affected area before painting.",
                actionAr = "على المقاول إصلاح المنطقة المتأثرة قبل أعمال الدهان.",
                responsibleParty = "Main Contractor",
                dueText = "Before painting",
                status = ItemStatus.OPEN.name,
                rawTranscript = "فيه تطبيل في البلاستر جنب باب المجلس والمقاول يصلحه قبل الدهان.",
                correctedSource = "فيه تطبيل في البلاستر جنب باب المجلس والمقاول يصلحه قبل الدهان.",
                sourceExcerpt = "فيه تطبيل في البلاستر جنب باب المجلس والمقاول يصلحه قبل الدهان.",
                aiApproved = true,
                reviewFlagsJson = "[\"SAMPLE_DATA\"]"
            ),
            ReportItemEntity(
                id = "demo-svr-item-2",
                reportId = SAMPLE_SVR_ID,
                stableNumber = 2,
                orderIndex = 1,
                itemType = ItemType.OBSERVATION.name,
                trade = "Masonry",
                titleEn = "Opening width discrepancy (220 cm vs 200 cm)",
                titleAr = "فرق قياس فتحة (220 سم مقابل 200 سم)",
                locationEn = "Ground floor masonry opening, AD-183",
                locationAr = "فتحة المباني بالدور الأرضي — AD-183",
                bodyEn = "The opening measures 220 cm instead of 200 cm, and the shop drawings have not yet been approved.",
                bodyAr = "مقاس الفتحة 220 سم وليس 200 سم، ولم يتم اعتماد مخططات الشوب دروينج بعد.",
                actionEn = "Confirm approved dimension against revised shop drawings before proceeding.",
                actionAr = "تأكيد البعد المعتمد ومراجعة مخططات الشوب دروينج قبل الاستكمال.",
                responsibleParty = "Main Contractor / Consultant",
                dueText = "",
                status = ItemStatus.PENDING_APPROVAL.name,
                rawTranscript = "الفتحة ٢٢٠ سم مش ٢٠٠ سم، ولسه ما اعتمدناش الشوب دروينج.",
                correctedSource = "الفتحة 220 سم مش 200 سم، ولسه ما اعتمدناش الشوب دروينج.",
                sourceExcerpt = "الفتحة 220 سم مش 200 سم، ولسه ما اعتمدناش الشوب دروينج.",
                aiApproved = false,
                reviewFlagsJson = "[\"AMBIGUOUS_TERM:shop drawings\",\"PENDING_APPROVAL\",\"SAMPLE_DATA\"]"
            )
        )
        db.reportItemDao().upsertAll(svrItems)

        db.mediaDao().upsertAll(
            listOf(
                MediaEntity(
                    id = "demo-media-1",
                    reportId = SAMPLE_SVR_ID,
                    itemId = "demo-svr-item-1",
                    originalLocalPath = plasterPath,
                    thumbnailPath = plasterThumb,
                    captionEn = "Example photo — plaster beside majlis door",
                    captionAr = "صورة توضيحية — بلاستر جنب باب المجلس",
                    orderIndex = 0,
                    sampleExampleFlag = true
                ),
                MediaEntity(
                    id = "demo-media-2",
                    reportId = SAMPLE_SVR_ID,
                    itemId = "demo-svr-item-2",
                    originalLocalPath = openingPath,
                    thumbnailPath = openingThumb,
                    captionEn = "Example photo — masonry opening & lintel check (AD-183)",
                    captionAr = "صورة توضيحية — فحص فتحة المباني والعتب (AD-183)",
                    orderIndex = 0,
                    sampleExampleFlag = true
                )
            )
        )

        val momReport = ReportEntity(
            id = SAMPLE_MOM_ID,
            ownerUid = scope.partitionKey,
            projectId = SAMPLE_PROJECT_ID,
            docType = DocType.MOM.name,
            status = ReportStatus.SAMPLE.name,
            referenceCode = "DEMO-01-MOM-001",
            revisionNumber = 0,
            outputLanguage = OutputLanguage.EN.name,
            eventDateDubai = "2026-12-21 14:00",
            eventDateIso = "2026-12-21",
            location = "Site Office — DEMO-01 (Sample)",
            purpose = "Weekly progress & finishing coordination (Sample)",
            summaryEn = "Reviewed plaster repair progress and pending schedule proposal for Thursday. MEP and shop drawing approvals remain under review.",
            summaryAr = "تمت مراجعة إصلاح البلاستر ومقترح الجدول الزمني ليوم الخميس. اعتماد مخططات الشوب دروينج وأعمال MEP ما زال قيد المراجعة.",
            nextMeetingDate = "2026-12-28 14:00",
            engineerName = "Sample Site Engineer",
            engineerTitle = "Site Engineer (Sample)",
            sampleFlag = true
        )
        db.reportDao().upsert(momReport)

        db.attendeeDao().upsertAll(
            listOf(
                AttendeeEntity("demo-att-1", SAMPLE_MOM_ID, "Sample Engineer", "Al Durra Engineering Consultants", "Consultant"),
                AttendeeEntity("demo-att-2", SAMPLE_MOM_ID, "Sample Project Manager", "Sample Main Contractor LLC", "Contractor"),
                AttendeeEntity("demo-att-3", SAMPLE_MOM_ID, "Sample Owner Representative", "Owner", "Client Rep")
            )
        )

        db.reportItemDao().upsertAll(
            listOf(
                ReportItemEntity(
                    id = "demo-mom-item-1",
                    reportId = SAMPLE_MOM_ID,
                    stableNumber = 1,
                    orderIndex = 0,
                    itemType = ItemType.CONFIRMED_DECISION.name,
                    trade = "Finishing",
                    titleEn = "Sample paint mock-up location confirmed",
                    titleAr = "اعتماد مكان عينة الدهان (تجريبي)",
                    bodyEn = "Parties agreed to inspect the paint mock-up on the majlis north wall after plaster rectification.",
                    bodyAr = "تم الاتفاق على معاينة عينة الدهان بالحائط الشمالي للمجلس بعد معالجة البلاستر.",
                    status = ItemStatus.CLOSED.name,
                    sourceExcerpt = "Confirmed paint mock-up location on majlis north wall.",
                    aiApproved = true
                ),
                ReportItemEntity(
                    id = "demo-mom-item-2",
                    reportId = SAMPLE_MOM_ID,
                    stableNumber = 2,
                    orderIndex = 1,
                    itemType = ItemType.AGREED_ACTION.name,
                    trade = "Finishing",
                    titleEn = "Rectify hollow plaster beside majlis door",
                    titleAr = "معالجة تطبيل البلاستر جنب باب المجلس",
                    bodyEn = "Follow-up on SVR DEMO-01-SVR-001 item 1.",
                    bodyAr = "متابعة بند 1 من تقرير الزيارة DEMO-01-SVR-001.",
                    actionEn = "The contractor is to repair the affected plaster area before painting.",
                    actionAr = "على المقاول إصلاح المنطقة المتأثرة من البلاستر قبل الدهان.",
                    responsibleParty = "Main Contractor",
                    dueText = "Before painting",
                    status = ItemStatus.OPEN.name,
                    linkedFromItemId = "demo-svr-item-1",
                    linkedFromRefLabel = "DEMO-01-SVR-001 #1",
                    aiApproved = true
                ),
                ReportItemEntity(
                    id = "demo-mom-item-3",
                    reportId = SAMPLE_MOM_ID,
                    stableNumber = 3,
                    orderIndex = 2,
                    itemType = ItemType.PENDING_PROPOSAL.name,
                    trade = "Finishing",
                    titleEn = "Proposed plaster completion on Thursday",
                    titleAr = "مقترح إنهاء البلاستر يوم الخميس",
                    bodyEn = "The contractor proposed completing the plastering works on Thursday. The owner has not yet approved the proposal.",
                    bodyAr = "اقترح المقاول الانتهاء من أعمال البلاستر يوم الخميس، ولم يوافق المالك على المقترح بعد.",
                    responsibleParty = "Main Contractor (proposal)",
                    dueText = "Thursday (proposed — not approved)",
                    confirmedDate = "",
                    status = ItemStatus.PENDING_APPROVAL.name,
                    rawTranscript = "المقاول اقترح يخلص البلاستر الخميس بس المالك لسه ما وافقش.",
                    correctedSource = "المقاول اقترح يخلص البلاستر الخميس بس المالك لسه ما وافقش.",
                    sourceExcerpt = "المقاول اقترح يخلص البلاستر الخميس بس المالك لسه ما وافقش.",
                    aiApproved = false,
                    reviewFlagsJson = "[\"PENDING_PROPOSAL_NO_BINDING_DATE\",\"SAMPLE_DATA\"]"
                )
            )
        )
    }
}
