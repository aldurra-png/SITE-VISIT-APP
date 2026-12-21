package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.DocType
import com.example.data.ItemPriority
import com.example.data.ItemStatus
import com.example.data.ItemType
import com.example.data.MediaEntity
import com.example.data.OfficeEngineerProfile
import com.example.data.OutputLanguage
import com.example.data.PdfQualityPreset
import com.example.data.ReportBundle
import com.example.data.ReportItemEntity
import com.example.data.ReportStatus
import com.example.ui.i18n.ltr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Native searchable portrait A4 PDF engine (595 x 842 pt, ~15 mm margins) using
 * PdfDocument + StaticLayout + HarfBuzz Arabic shaping + bundled Cairo & IBM Plex Sans.
 * Performs a dry-run pass first to guarantee accurate "Page X of Y" on every page.
 */
object SiteNotePdfEngine {

    const val PAGE_WIDTH = 595 // A4 portrait pt (210 mm)
    const val PAGE_HEIGHT = 842 // A4 portrait pt (297 mm)
    const val MARGIN_H = 42f // ~14.8 mm
    const val MARGIN_TOP = 42f
    const val MARGIN_BOTTOM = 48f
    const val CONTENT_W = PAGE_WIDTH - MARGIN_H * 2f

    private const val INK_NAVY = 0xFF102338.toInt()
    private const val TEAL = 0xFF0E7C7B.toInt()
    private const val SLATE = 0xFF4A5A6A.toInt()
    private const val BODY_INK = 0xFF1A2530.toInt()
    private const val RULE_GRAY = 0xFFD9D6CE.toInt()
    private const val TINT_BG = 0xFFF3F2EE.toInt()
    private const val AMBER = 0xFFB45309.toInt()
    private const val AMBER_BG = 0xFFFEF3C7.toInt()
    private const val GREEN = 0xFF166534.toInt()
    private const val GREEN_BG = 0xFFDCFCE7.toInt()

    data class GeneratedPdf(
        val file: File,
        val fileName: String,
        val pageCount: Int,
        val sizeBytes: Long
    )

    fun buildFileName(bundle: ReportBundle): String {
        val code = (bundle.project?.projectCode ?: "PRJ").replace(Regex("[^a-zA-Z0-9_-]"), "-")
        val shortRef = bundle.report.referenceCode
            .removePrefix("$code-")
            .replace(Regex("[^a-zA-Z0-9_-]"), "-")
        val date = bundle.report.eventDateIso.ifBlank { "2026-12-21" }
        val lang = bundle.report.outputLanguage
        val revSuffix = if (bundle.report.revisionNumber > 0 && !shortRef.contains("-R")) {
            String.format(java.util.Locale.US, "-R%02d", bundle.report.revisionNumber)
        } else ""
        return "${code}_${shortRef}${revSuffix}_${date}_${lang}.pdf"
    }

    suspend fun generatePdf(
        context: Context,
        bundle: ReportBundle,
        profile: OfficeEngineerProfile,
        preset: PdfQualityPreset,
        outputDir: File
    ): GeneratedPdf = withContext(Dispatchers.IO) {
        if (!outputDir.exists()) outputDir.mkdirs()
        val fileName = buildFileName(bundle)
        val outFile = File(outputDir, fileName)

        val isAr = bundle.report.outputLanguage == OutputLanguage.AR.name
        val cairo = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull() ?: Typeface.SANS_SERIF
        val ibmPlex = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans) }.getOrNull() ?: Typeface.SANS_SERIF
        val baseFont = if (isAr) cairo else ibmPlex
        val boldFont = Typeface.create(baseFont, Typeface.BOLD)

        // Pass 1: exact page count
        val totalPages = estimatePageCountInternal(bundle, profile, preset, isAr, baseFont, boldFont)

        // Pass 2: render real A4 PDF with exact "Page X of Y" on every page
        val doc = PdfDocument()
        val realWriter = PageWriter(
            doc = doc,
            bundle = bundle,
            profile = profile,
            isAr = isAr,
            regularTypeface = baseFont,
            boldTypeface = boldFont,
            preset = preset,
            totalPages = totalPages
        )
        realWriter.renderDocument()

        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        val count = doc.pages.size
        doc.close()

        GeneratedPdf(
            file = outFile,
            fileName = fileName,
            pageCount = count,
            sizeBytes = outFile.length()
        )
    }

    internal fun estimatePageCount(
        context: Context,
        bundle: ReportBundle,
        profile: OfficeEngineerProfile,
        preset: PdfQualityPreset
    ): Int {
        val isAr = bundle.report.outputLanguage == OutputLanguage.AR.name
        val cairo = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull() ?: Typeface.SANS_SERIF
        val ibmPlex = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans) }.getOrNull() ?: Typeface.SANS_SERIF
        val baseFont = if (isAr) cairo else ibmPlex
        val boldFont = Typeface.create(baseFont, Typeface.BOLD)
        return estimatePageCountInternal(bundle, profile, preset, isAr, baseFont, boldFont)
    }

    private fun estimatePageCountInternal(
        bundle: ReportBundle,
        profile: OfficeEngineerProfile,
        preset: PdfQualityPreset,
        isAr: Boolean,
        baseFont: Typeface,
        boldFont: Typeface
    ): Int {
        val counterWriter = PageWriter(
            doc = null,
            bundle = bundle,
            profile = profile,
            isAr = isAr,
            regularTypeface = baseFont,
            boldTypeface = boldFont,
            preset = preset,
            totalPages = 1
        )
        counterWriter.renderDocument()
        return counterWriter.pageNumber.coerceAtLeast(1)
    }

    suspend fun renderPdfPagesToBitmaps(file: File, scale: Float = 1.6f): List<Bitmap> =
        withContext(Dispatchers.IO) {
            val bitmaps = mutableListOf<Bitmap>()
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bmp)
                    }
                }
            }
            pfd.close()
            bitmaps
        }

    fun buildShareMessage(bundle: ReportBundle): String {
        val isAr = bundle.report.outputLanguage == OutputLanguage.AR.name
        val projCode = bundle.project?.projectCode ?: ""
        val ref = bundle.report.referenceCode
        val date = bundle.report.eventDateIso
        val isMom = bundle.report.docType == DocType.MOM.name
        val sampleTag = if (bundle.report.sampleFlag || bundle.report.status == ReportStatus.SAMPLE.name) {
            if (isAr) "[نموذج تجريبي] " else "[SAMPLE] "
        } else ""
        val actionsCount = if (isMom) {
            bundle.items.count { it.itemType == ItemType.AGREED_ACTION.name }
        } else {
            bundle.items.count {
                (if (isAr) it.actionAr.ifBlank { it.actionEn } else it.actionEn.ifBlank { it.actionAr }).isNotBlank()
            }
        }
        return if (isAr) {
            val typeStr = if (isMom) "محضر اجتماع" else "تقرير زيارة موقع"
            buildString {
                append("${sampleTag}$typeStr — المشروع: ${ltr(projCode)}\n")
                append("المرجع: ${ltr(ref)}\n")
                append("التاريخ: ${ltr(date)}\n")
                append("عدد البنود: ${bundle.items.size}")
                if (actionsCount > 0) append(" • إجراءات مطلوبة: $actionsCount")
                append("\nيرجى الاطلاع على ملف PDF المرفق.")
            }
        } else {
            val typeStr = if (isMom) "Minutes of Meeting" else "Site Visit Report"
            buildString {
                append("${sampleTag}$typeStr — Project: $projCode\n")
                append("Ref: $ref\n")
                append("Date: $date\n")
                append("Items: ${bundle.items.size}")
                if (actionsCount > 0) append(" • Confirmed actions: $actionsCount")
                append("\nPlease review the attached PDF report.")
            }
        }
    }

    fun launchShareSheet(context: Context, pdfFile: File, message: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PDF report"))
    }

    private class PageWriter(
        private val doc: PdfDocument?,
        private val bundle: ReportBundle,
        private val profile: OfficeEngineerProfile,
        private val isAr: Boolean,
        private val regularTypeface: Typeface,
        private val boldTypeface: Typeface,
        private val preset: PdfQualityPreset,
        private val totalPages: Int
    ) {
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var cursorY = MARGIN_TOP
        var pageNumber = 0
            private set
        private val maxY = PAGE_HEIGHT - MARGIN_BOTTOM

        private val dirHeuristic = if (isAr) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
        private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE_GRAY
            strokeWidth = 0.8f
        }

        private fun textPaint(sizePt: Float, color: Int, bold: Boolean = false): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = sizePt
                this.color = color
                typeface = if (bold) boldTypeface else regularTypeface
            }

        private fun startNewPage(continuationLabel: String? = null) {
            if (currentPage != null && doc != null) {
                drawPageFooter(pageNumber)
                doc.finishPage(currentPage)
            }
            pageNumber++
            if (doc != null) {
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = doc.startPage(info)
                currentPage = page
                canvas = page.canvas
                canvas?.drawColor(Color.WHITE)
            } else {
                canvas = null
            }
            cursorY = MARGIN_TOP

            if (pageNumber > 1) {
                canvas?.let { c ->
                    val p = textPaint(8.5f, SLATE)
                    val refText = "${bundle.project?.projectCode.orEmpty()}  •  ${bundle.report.referenceCode}"
                    c.drawText(refText, MARGIN_H, MARGIN_TOP - 14f, p)
                    val docLabel = if (bundle.report.docType == DocType.MOM.name) {
                        if (isAr) "محضر اجتماع" else "Minutes of Meeting"
                    } else {
                        if (isAr) "تقرير زيارة موقع" else "Site Visit Report"
                    }
                    c.drawText(docLabel, PAGE_WIDTH - MARGIN_H - p.measureText(docLabel), MARGIN_TOP - 14f, p)
                    c.drawLine(MARGIN_H, MARGIN_TOP - 8f, PAGE_WIDTH - MARGIN_H, MARGIN_TOP - 8f, linePaint)
                }
                cursorY = MARGIN_TOP + 6f
                if (!continuationLabel.isNullOrBlank()) {
                    drawTextBlock(continuationLabel, 9f, TEAL, bold = true, afterSpace = 6f, allowBreak = false)
                }
            }
        }

        private fun ensureSpace(neededHeight: Float, continuationLabel: String? = null) {
            if (pageNumber == 0) startNewPage()
            if (cursorY + neededHeight > maxY) startNewPage(continuationLabel)
        }

        private fun makeLayout(
            text: String,
            paint: TextPaint,
            width: Float,
            lineSpacingMult: Float = 1.25f
        ): StaticLayout {
            val w = width.toInt().coerceAtLeast(10)
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, w)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(dirHeuristic)
                .setLineSpacing(0f, lineSpacingMult)
                .setIncludePad(false)
                .build()
        }

        private fun drawLayout(layout: StaticLayout, x: Float, y: Float) {
            val c = canvas ?: return
            c.save()
            c.translate(x, y)
            layout.draw(c)
            c.restore()
        }

        private fun drawTextBlock(
            text: String,
            sizePt: Float,
            color: Int,
            bold: Boolean = false,
            width: Float = CONTENT_W,
            x: Float = MARGIN_H,
            afterSpace: Float = 6f,
            lineMult: Float = 1.28f,
            allowBreak: Boolean = true,
            continuationLabel: String? = null
        ): Float {
            if (text.isBlank()) return 0f
            val layout = makeLayout(text, textPaint(sizePt, color, bold), width, lineMult)
            if (allowBreak) ensureSpace(layout.height + afterSpace, continuationLabel)
            drawLayout(layout, x, cursorY)
            cursorY += layout.height + afterSpace
            return layout.height.toFloat()
        }

        fun renderDocument() {
            startNewPage()
            drawFirstPageHeader()
            drawSummaryAndSnapshot()

            if (bundle.report.docType == DocType.MOM.name) renderMomBody()
            else renderSvrBody()

            drawGeneralCommentsAndSignoff()

            if (currentPage != null && doc != null) {
                drawPageFooter(pageNumber)
                doc.finishPage(currentPage)
                currentPage = null
            }
        }

        private fun drawFirstPageHeader() {
            val c = canvas
            if (c != null) {
                shapePaint.color = INK_NAVY
                c.drawRect(MARGIN_H, cursorY, MARGIN_H + CONTENT_W, cursorY + 3.5f, shapePaint)
            }
            cursorY += 12f

            var textStartX = MARGIN_H
            var availW = CONTENT_W
            profile.logoLocalPath?.let { lp ->
                val logoFile = File(lp)
                if (logoFile.exists()) {
                    runCatching {
                        val bmp = BitmapFactory.decodeFile(logoFile.absolutePath)
                        if (bmp != null) {
                            val lh = 34f
                            val lw = (bmp.width.toFloat() / bmp.height.toFloat() * lh).coerceAtMost(90f)
                            c?.drawBitmap(bmp, null, RectF(MARGIN_H, cursorY, MARGIN_H + lw, cursorY + lh), null)
                            bmp.recycle()
                            textStartX = MARGIN_H + lw + 10f
                            availW = CONTENT_W - lw - 10f
                        }
                    }
                }
            }

            val companyLine = if (isAr) profile.companyNameAr.ifBlank { profile.companyNameEn }
            else profile.companyNameEn.ifBlank { profile.companyNameAr }
            if (companyLine.isNotBlank()) {
                val layout = makeLayout(companyLine, textPaint(10f, SLATE, true), availW)
                drawLayout(layout, textStartX, cursorY)
                cursorY += layout.height + 2f
            }
            if (profile.companyContact.isNotBlank()) {
                val contact = makeLayout(profile.companyContact, textPaint(8.5f, SLATE), availW)
                drawLayout(contact, textStartX, cursorY)
                cursorY += contact.height + 2f
            }

            val status = ReportStatus.entries.firstOrNull { it.name == bundle.report.status } ?: ReportStatus.DRAFT
            val badgeText = when (status) {
                ReportStatus.SAMPLE -> if (isAr) "نموذج تجريبي • SAMPLE" else "SAMPLE • FICTIONAL EXAMPLE"
                ReportStatus.DRAFT -> if (isAr) "مسودة • DRAFT" else "DRAFT — NOT ISSUED"
                ReportStatus.ISSUED -> if (isAr) "صادر • ISSUED" else "ISSUED"
            }
            val badgeColor = when (status) {
                ReportStatus.SAMPLE -> AMBER
                ReportStatus.DRAFT -> SLATE
                ReportStatus.ISSUED -> GREEN
            }
            val badgeBg = when (status) {
                ReportStatus.SAMPLE -> AMBER_BG
                ReportStatus.DRAFT -> TINT_BG
                ReportStatus.ISSUED -> GREEN_BG
            }
            cursorY += 4f
            if (c != null) {
                val bp = textPaint(8.5f, badgeColor, true)
                val bw = bp.measureText(badgeText) + 16f
                val bx = if (isAr) PAGE_WIDTH - MARGIN_H - bw else MARGIN_H
                shapePaint.color = badgeBg
                c.drawRoundRect(RectF(bx, cursorY, bx + bw, cursorY + 18f), 4f, 4f, shapePaint)
                c.drawText(badgeText, bx + 8f, cursorY + 12.2f, bp)
            }
            cursorY += 26f

            val docTitle = if (bundle.report.docType == DocType.MOM.name) {
                if (isAr) "محضر اجتماع" else "Minutes of Meeting"
            } else {
                if (isAr) "تقرير زيارة موقع" else "Site Visit Report"
            }
            drawTextBlock(docTitle, 21f, INK_NAVY, bold = true, afterSpace = 4f, lineMult = 1.15f, allowBreak = false)

            val proj = bundle.project
            val metaLines = mutableListOf<String>()
            val refLabel = if (isAr) "المرجع" else "Ref"
            val dateLabel = if (isAr) "التاريخ (دبي)" else "Date (Dubai)"
            val projLabel = if (isAr) "المشروع" else "Project"
            val engLabel = if (isAr) "المهندس" else "Engineer"
            val locLabel = if (isAr) "الموقع" else "Location"

            metaLines.add("$refLabel: ${ltr(bundle.report.referenceCode)}   |   $dateLabel: ${ltr(bundle.report.eventDateDubai)}")
            if (proj != null) {
                metaLines.add("$projLabel: ${ltr(proj.projectCode)} — ${proj.name}")
                val parties = listOfNotNull(
                    proj.ownerName.takeIf { it.isNotBlank() }?.let { if (isAr) "المالك: $it" else "Owner: $it" },
                    proj.mainContractor.takeIf { it.isNotBlank() }?.let { if (isAr) "المقاول: $it" else "Contractor: $it" }
                )
                if (parties.isNotEmpty()) metaLines.add(parties.joinToString("   •   "))
            }
            val engDisplay = bundle.report.engineerName.ifBlank { profile.engineerName }
            if (engDisplay.isNotBlank()) {
                metaLines.add("$engLabel: $engDisplay" + (bundle.report.engineerTitle.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""))
            }
            val locDisplay = bundle.report.location.ifBlank { proj?.location.orEmpty() }
            if (locDisplay.isNotBlank()) metaLines.add("$locLabel: $locDisplay")
            if (bundle.report.purpose.isNotBlank()) {
                metaLines.add((if (isAr) "الغرض: " else "Purpose: ") + bundle.report.purpose)
            }

            val metaLayout = makeLayout(metaLines.joinToString("\n"), textPaint(10f, BODY_INK), CONTENT_W - 20f, 1.35f)
            if (c != null) {
                shapePaint.color = TINT_BG
                c.drawRoundRect(
                    RectF(MARGIN_H, cursorY, PAGE_WIDTH - MARGIN_H, cursorY + metaLayout.height + 16f),
                    6f, 6f, shapePaint
                )
                drawLayout(metaLayout, MARGIN_H + 10f, cursorY + 8f)
            }
            cursorY += metaLayout.height + 24f
        }

        private fun drawSummaryAndSnapshot() {
            val summary = if (isAr) bundle.report.summaryAr.ifBlank { bundle.report.summaryEn }
            else bundle.report.summaryEn.ifBlank { bundle.report.summaryAr }
            if (summary.isNotBlank()) {
                drawSectionTitle(if (isAr) "ملخص تنفيذي" else "Executive Summary")
                drawTextBlock(summary, 12f, BODY_INK, afterSpace = 10f, lineMult = 1.35f)
            }

            val total = bundle.items.size
            val pending = bundle.items.count {
                it.status == ItemStatus.PENDING_APPROVAL.name || it.itemType == ItemType.PENDING_PROPOSAL.name
            }
            val openCount = bundle.items.count { it.status == ItemStatus.OPEN.name }
            val confirmedActions = bundle.items.count {
                it.itemType == ItemType.AGREED_ACTION.name ||
                    ((if (isAr) it.actionAr.ifBlank { it.actionEn } else it.actionEn.ifBlank { it.actionAr }).isNotBlank() &&
                        it.itemType == ItemType.OBSERVATION.name)
            }

            val statsLine = if (isAr) {
                "إجمالي البنود: $total   •   مفتوح: $openCount   •   إجراءات مطلوبة: $confirmedActions   •   بانتظار الاعتماد: $pending"
            } else {
                "Total items: $total   •   Open: $openCount   •   Actions: $confirmedActions   •   Pending approval: $pending"
            }
            val sLayout = makeLayout(statsLine, textPaint(9.5f, INK_NAVY, bold = true), CONTENT_W - 16f)
            ensureSpace(sLayout.height + 20f)
            canvas?.let { c ->
                shapePaint.color = 0xFFE7EEF6.toInt()
                c.drawRoundRect(
                    RectF(MARGIN_H, cursorY, PAGE_WIDTH - MARGIN_H, cursorY + sLayout.height + 12f),
                    5f, 5f, shapePaint
                )
                drawLayout(sLayout, MARGIN_H + 8f, cursorY + 6f)
            }
            cursorY += sLayout.height + 20f
        }

        private fun renderSvrBody() {
            if (bundle.items.isEmpty()) return
            drawSectionTitle(if (isAr) "ملاحظات الموقع" else "Site Observations")
            bundle.items.forEach { item ->
                val photos = bundle.media.filter { it.itemId == item.id }.sortedBy { it.orderIndex }
                renderObservationBlock(item, photos)
            }
        }

        private fun renderMomBody() {
            if (bundle.attendees.isNotEmpty()) {
                drawSectionTitle(if (isAr) "الحضور" else "Attendees")
                bundle.attendees.forEach { att ->
                    val line = listOf(att.name, att.company, att.role).filter { it.isNotBlank() }.joinToString(" — ")
                    drawTextBlock("•  $line", 10.5f, BODY_INK, afterSpace = 3f)
                }
                cursorY += 6f
            }

            val decisions = bundle.items.filter { it.itemType == ItemType.CONFIRMED_DECISION.name }
            if (decisions.isNotEmpty()) {
                drawSectionTitle(if (isAr) "قرارات مؤكدة" else "Confirmed Decisions")
                decisions.forEach { renderMomItemBlock(it, isBindingAction = false) }
            }

            val actions = bundle.items.filter { it.itemType == ItemType.AGREED_ACTION.name }
            if (actions.isNotEmpty()) {
                drawSectionTitle(if (isAr) "الإجراءات المتفق عليها" else "Agreed Actions")
                actions.forEach { renderMomItemBlock(it, isBindingAction = true) }
            }

            val discussions = bundle.items.filter {
                it.itemType == ItemType.DISCUSSION.name || it.itemType == ItemType.REQUEST.name ||
                    it.itemType == ItemType.OBSERVATION.name
            }
            if (discussions.isNotEmpty()) {
                drawSectionTitle(if (isAr) "المناقشات والطلبات" else "Discussions & Requests")
                discussions.forEach { renderMomItemBlock(it, isBindingAction = false) }
            }

            val pending = bundle.items.filter { it.itemType == ItemType.PENDING_PROPOSAL.name }
            if (pending.isNotEmpty()) {
                drawSectionTitle(if (isAr) "مقترحات بانتظار الاعتماد (غير ملزمة)" else "Pending Approvals & Proposals (Non-binding)")
                pending.forEach { renderMomItemBlock(it, isBindingAction = false, highlightPending = true) }
            }

            if (bundle.report.nextMeetingDate.isNotBlank()) {
                drawSectionTitle(if (isAr) "الاجتماع القادم" else "Next Meeting")
                drawTextBlock(ltr(bundle.report.nextMeetingDate), 11f, INK_NAVY, bold = true, afterSpace = 10f)
            }
        }

        private fun renderObservationBlock(item: ReportItemEntity, photos: List<MediaEntity>) {
            val title = localized(item.titleEn, item.titleAr).ifBlank {
                if (isAr) "ملاحظة رقم ${item.stableNumber}" else "Observation #${item.stableNumber}"
            }
            val contLabel = if (isAr) "تابع — بند ${item.stableNumber}" else "Continued — Item ${item.stableNumber}"
            val location = localized(item.locationEn, item.locationAr)
            val observed = localized(item.bodyEn, item.bodyAr)
            val action = localized(item.actionEn, item.actionAr)

            ensureSpace(120f)
            canvas?.let { c ->
                shapePaint.color = TEAL
                val barX = if (isAr) PAGE_WIDTH - MARGIN_H - 3.5f else MARGIN_H
                c.drawRect(barX, cursorY, barX + 3.5f, cursorY + 20f, shapePaint)
            }
            val headingX = if (isAr) MARGIN_H else MARGIN_H + 10f
            val hLayout = makeLayout("${item.stableNumber}.  $title", textPaint(13f, INK_NAVY, bold = true), CONTENT_W - 14f, 1.2f)
            drawLayout(hLayout, headingX, cursorY)
            cursorY += hLayout.height + 4f

            val statusEnum = ItemStatus.entries.firstOrNull { it.name == item.status } ?: ItemStatus.OPEN
            val metaParts = mutableListOf<String>()
            if (item.trade.isNotBlank()) metaParts.add(item.trade)
            if (location.isNotBlank()) metaParts.add(location)
            metaParts.add(if (isAr) "الحالة: ${statusText(statusEnum)}" else "Status: ${statusText(statusEnum)}")
            item.priority?.takeIf { it.isNotBlank() }?.let { pr ->
                ItemPriority.entries.firstOrNull { it.name == pr }?.let { pEnum ->
                    metaParts.add(if (isAr) "الأولوية: ${priorityText(pEnum)}" else "Priority: ${priorityText(pEnum)}")
                }
            }
            item.linkedFromRefLabel?.takeIf { it.isNotBlank() }?.let { ref ->
                metaParts.add((if (isAr) "مرتبط بـ: " else "Linked: ") + ltr(ref))
            }
            drawTextBlock(metaParts.joinToString("   •   "), 9f, SLATE, afterSpace = 6f, continuationLabel = contLabel)

            if (photos.isNotEmpty()) drawPhotos(photos, item.stableNumber, contLabel)

            if (observed.isNotBlank()) {
                drawLabeledParagraph(if (isAr) "الملاحظة" else "Observed", observed, INK_NAVY, contLabel)
            }
            if (action.isNotBlank()) {
                drawLabeledParagraph(if (isAr) "الإجراء المطلوب" else "Required action", action, TEAL, contLabel)
            }

            val respParts = mutableListOf<String>()
            if (item.responsibleParty.isNotBlank()) {
                respParts.add((if (isAr) "المسؤول: " else "Responsible: ") + item.responsibleParty)
            }
            val dueDisplay = item.confirmedDate.ifBlank { item.dueText }
            if (dueDisplay.isNotBlank()) {
                respParts.add((if (isAr) "الموعد: " else "Due: ") + dueDisplay)
            }
            if (respParts.isNotEmpty()) {
                drawTextBlock(respParts.joinToString("   •   "), 9.5f, INK_NAVY, bold = true, afterSpace = 6f, continuationLabel = contLabel)
            }

            ensureSpace(12f)
            canvas?.drawLine(MARGIN_H, cursorY + 2f, PAGE_WIDTH - MARGIN_H, cursorY + 2f, linePaint)
            cursorY += 14f
        }

        private fun renderMomItemBlock(
            item: ReportItemEntity,
            isBindingAction: Boolean,
            highlightPending: Boolean = false
        ) {
            val title = localized(item.titleEn, item.titleAr).ifBlank {
                if (isAr) "بند ${item.stableNumber}" else "Item ${item.stableNumber}"
            }
            val contLabel = if (isAr) "تابع — بند ${item.stableNumber}" else "Continued — Item ${item.stableNumber}"
            val body = localized(item.bodyEn, item.bodyAr)
            val action = localized(item.actionEn, item.actionAr)

            if (highlightPending) {
                val previewLayout = makeLayout("${item.stableNumber}. $title\n$body\n${item.dueText}", textPaint(10.5f, BODY_INK), CONTENT_W - 18f, 1.32f)
                val boxH = previewLayout.height + 28f
                ensureSpace(boxH)
                canvas?.let { c ->
                    shapePaint.color = AMBER_BG
                    c.drawRoundRect(RectF(MARGIN_H, cursorY, PAGE_WIDTH - MARGIN_H, cursorY + boxH), 5f, 5f, shapePaint)
                }
                cursorY += 8f
                drawTextBlock("${item.stableNumber}.  $title", 11.5f, AMBER, bold = true, width = CONTENT_W - 16f, x = MARGIN_H + 8f, afterSpace = 3f, allowBreak = false)
                if (body.isNotBlank()) {
                    drawTextBlock(body, 11f, BODY_INK, width = CONTENT_W - 16f, x = MARGIN_H + 8f, afterSpace = 3f, allowBreak = false)
                }
                if (item.dueText.isNotBlank()) {
                    drawTextBlock(
                        (if (isAr) "التوقيت المقترح (غير ملزم): " else "Proposed timing (not binding): ") + item.dueText,
                        9.5f, AMBER, bold = true, width = CONTENT_W - 16f, x = MARGIN_H + 8f, afterSpace = 8f, allowBreak = false
                    )
                }
                cursorY += 10f
                return
            }

            ensureSpace(64f)
            drawTextBlock("${item.stableNumber}.  $title", 11.5f, if (isBindingAction) TEAL else INK_NAVY, bold = true, afterSpace = 2f, continuationLabel = contLabel)
            if (body.isNotBlank()) drawTextBlock(body, 11f, BODY_INK, afterSpace = 3f, continuationLabel = contLabel)
            if (action.isNotBlank()) drawTextBlock(action, 11f, INK_NAVY, bold = isBindingAction, afterSpace = 3f, continuationLabel = contLabel)
            val meta = mutableListOf<String>()
            if (item.responsibleParty.isNotBlank()) meta.add((if (isAr) "المسؤول: " else "Owner: ") + item.responsibleParty)
            val due = item.confirmedDate.ifBlank { item.dueText }
            if (due.isNotBlank()) meta.add((if (isAr) "الموعد: " else "Due: ") + due)
            if (meta.isNotEmpty()) drawTextBlock(meta.joinToString("   •   "), 9.5f, SLATE, afterSpace = 4f, continuationLabel = contLabel)
            canvas?.drawLine(MARGIN_H, cursorY + 2f, PAGE_WIDTH - MARGIN_H, cursorY + 2f, linePaint)
            cursorY += 10f
        }

        private fun drawLabeledParagraph(label: String, body: String, labelColor: Int, contLabel: String) {
            drawTextBlock(label, 9.5f, labelColor, bold = true, afterSpace = 1.5f, continuationLabel = contLabel)
            drawTextBlock(body, 12f, BODY_INK, afterSpace = 6f, lineMult = 1.32f, continuationLabel = contLabel)
        }

        private fun drawPhotos(photos: List<MediaEntity>, itemNumber: Int, contLabel: String) {
            val maxDim = if (preset == PdfQualityPreset.WHATSAPP_COMPACT) 960 else 1500
            val jpegQuality = if (preset == PdfQualityPreset.WHATSAPP_COMPACT) 65 else 85

            val chunked = if (photos.size == 1) listOf(photos) else photos.chunked(2)
            chunked.forEach { pair ->
                val targetW = if (pair.size == 1) CONTENT_W else (CONTENT_W - 10f) / 2f
                val maxH = if (pair.size == 1) 240f else 170f
                val loaded = pair.mapNotNull { media ->
                    val path = media.annotatedLocalPath?.takeIf { File(it).exists() } ?: media.originalLocalPath
                    val aspect = readAspectRatio(path) ?: return@mapNotNull null
                    Triple(media, path, aspect)
                }
                if (loaded.isEmpty()) return@forEach

                val rowImgH = loaded.maxOf { (_, _, aspect) -> (targetW / aspect).coerceAtMost(maxH) }
                ensureSpace(rowImgH + 34f, contLabel)
                val c = canvas

                loaded.forEachIndexed { idx, (media, path, aspect) ->
                    var drawW = targetW
                    var drawH = drawW / aspect
                    if (drawH > rowImgH) {
                        drawH = rowImgH
                        drawW = drawH * aspect
                    }
                    val slotX = MARGIN_H + idx * (targetW + 10f)
                    val offsetX = slotX + (targetW - drawW) / 2f
                    val dest = RectF(offsetX, cursorY, offsetX + drawW, cursorY + drawH)

                    if (c != null) {
                        val bmp = loadCompressedBitmap(path, maxDim, jpegQuality)
                        if (bmp != null) {
                            c.drawBitmap(bmp, null, dest, null)
                            bmp.recycle()
                        }
                        shapePaint.color = RULE_GRAY
                        shapePaint.style = Paint.Style.STROKE
                        shapePaint.strokeWidth = 0.7f
                        c.drawRect(dest, shapePaint)
                        shapePaint.style = Paint.Style.FILL

                        val cap = localized(media.captionEn, media.captionAr).ifBlank {
                            if (media.sampleExampleFlag) {
                                if (isAr) "صورة توضيحية — بند $itemNumber" else "Example photo — item $itemNumber"
                            } else ""
                        }
                        if (cap.isNotBlank()) {
                            val cl = makeLayout(cap, textPaint(8f, SLATE), targetW, 1.15f)
                            drawLayout(cl, slotX, cursorY + rowImgH + 3f)
                        }
                    }
                }
                cursorY += rowImgH + 22f
            }
        }

        private fun readAspectRatio(path: String): Float? = runCatching {
            val f = File(path)
            if (!f.exists()) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            opts.outWidth.toFloat() / opts.outHeight.toFloat()
        }.getOrNull()

        private fun loadCompressedBitmap(path: String, maxDim: Int, quality: Int): Bitmap? = runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            var sample = 1
            while (opts.outWidth / sample > maxDim * 2 || opts.outHeight / sample > maxDim * 2) sample *= 2
            val raw = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            val ratio = maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat().coerceAtLeast(1f)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt().coerceAtLeast(1), (raw.height * ratio).toInt().coerceAtLeast(1), true)
                    .also { if (it !== raw) raw.recycle() }
            } else raw
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            scaled.recycle()
            val bytes = baos.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()

        private fun drawGeneralCommentsAndSignoff() {
            val comments = if (isAr) bundle.report.generalCommentsAr.ifBlank { bundle.report.generalCommentsEn }
            else bundle.report.generalCommentsEn.ifBlank { bundle.report.generalCommentsAr }
            if (comments.isNotBlank()) {
                drawSectionTitle(if (isAr) "ملاحظات عامة" else "General Comments")
                drawTextBlock(comments, 11f, BODY_INK, afterSpace = 12f)
            }

            ensureSpace(90f)
            canvas?.drawLine(MARGIN_H, cursorY, PAGE_WIDTH - MARGIN_H, cursorY, linePaint)
            cursorY += 10f
            val engName = bundle.report.engineerName.ifBlank { profile.engineerName }
            val engTitle = bundle.report.engineerTitle.ifBlank { profile.engineerTitle }
            drawTextBlock(if (isAr) "إعداد واعتماد المهندس" else "Prepared by", 9f, SLATE, bold = true, afterSpace = 2f, allowBreak = false)
            if (engName.isNotBlank()) drawTextBlock(engName, 11.5f, INK_NAVY, bold = true, afterSpace = 1f, allowBreak = false)
            if (engTitle.isNotBlank()) drawTextBlock(engTitle, 9.5f, SLATE, afterSpace = 4f, allowBreak = false)

            if (bundle.report.includeSignature && !profile.signatureLocalPath.isNullOrBlank()) {
                val sf = File(profile.signatureLocalPath)
                if (sf.exists()) {
                    canvas?.let { c ->
                        runCatching {
                            val sig = BitmapFactory.decodeFile(sf.absolutePath)
                            if (sig != null) {
                                val sh = 42f
                                val sw = (sig.width.toFloat() / sig.height.toFloat() * sh).coerceAtMost(140f)
                                c.drawBitmap(sig, null, RectF(MARGIN_H, cursorY, MARGIN_H + sw, cursorY + sh), null)
                                sig.recycle()
                                cursorY += sh + 6f
                            }
                        }
                    } ?: run { cursorY += 48f }
                }
            }

            if (profile.companyFooter.isNotBlank()) {
                drawTextBlock(profile.companyFooter, 8.5f, SLATE, afterSpace = 4f, allowBreak = false)
            }
        }

        private fun drawPageFooter(pNum: Int) {
            val c = canvas ?: return
            val fy = PAGE_HEIGHT - 20f
            c.drawLine(MARGIN_H, fy - 12f, PAGE_WIDTH - MARGIN_H, fy - 12f, linePaint)
            val fp = textPaint(8f, SLATE)
            val left = "${bundle.report.referenceCode}  •  ${bundle.report.eventDateIso}"
            c.drawText(left, MARGIN_H, fy, fp)
            val right = if (isAr) "صفحة $pNum من $totalPages" else "Page $pNum of $totalPages"
            c.drawText(right, PAGE_WIDTH - MARGIN_H - fp.measureText(right), fy, fp)
        }

        private fun drawSectionTitle(title: String) {
            ensureSpace(34f)
            drawTextBlock(title, 12f, INK_NAVY, bold = true, afterSpace = 4f, allowBreak = false)
            canvas?.let { c ->
                shapePaint.color = INK_NAVY
                c.drawRect(MARGIN_H, cursorY - 2f, MARGIN_H + CONTENT_W, cursorY - 0.8f, shapePaint)
            }
            cursorY += 8f
        }

        private fun localized(en: String, ar: String): String =
            if (isAr) ar.ifBlank { en } else en.ifBlank { ar }

        private fun statusText(s: ItemStatus): String = when (s) {
            ItemStatus.OPEN -> if (isAr) "مفتوح" else "Open"
            ItemStatus.IN_PROGRESS -> if (isAr) "قيد التنفيذ" else "In progress"
            ItemStatus.PENDING_APPROVAL -> if (isAr) "بانتظار الاعتماد" else "Pending approval"
            ItemStatus.CLOSED -> if (isAr) "مغلق" else "Closed"
        }

        private fun priorityText(p: ItemPriority): String = when (p) {
            ItemPriority.LOW -> if (isAr) "منخفضة" else "Low"
            ItemPriority.MEDIUM -> if (isAr) "متوسطة" else "Medium"
            ItemPriority.HIGH -> if (isAr) "مرتفعة" else "High"
            ItemPriority.CRITICAL -> if (isAr) "حرجة" else "Critical"
        }
    }
}
