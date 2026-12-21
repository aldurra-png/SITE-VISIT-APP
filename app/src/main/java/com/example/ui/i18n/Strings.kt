package com.example.ui.i18n

import com.example.data.DocType
import com.example.data.ItemPriority
import com.example.data.ItemStatus
import com.example.data.ItemType
import com.example.data.ReportStatus
import com.example.data.UiLanguage

/**
 * Wraps LTR tokens (project codes like AD-183, measurements like 220 cm, emails)
 * with Unicode Left-to-Right Isolate so they render in exact order inside Arabic RTL strings.
 */
fun ltr(text: String): String = "\u2066$text\u2069"

data class AppStrings(val isAr: Boolean) {
    val appName = "SiteNote"
    val home = if (isAr) "الرئيسية" else "Home"
    val projects = if (isAr) "المشاريع" else "Projects"
    val reports = if (isAr) "التقارير" else "Reports"
    val settings = if (isAr) "الإعدادات" else "Settings"

    val sampleBadge = if (isAr) "نموذج تجريبي" else "Sample"
    val draftBadge = if (isAr) "مسودة" else "Draft"
    val issuedBadge = if (isAr) "صادر" else "Issued"

    val signInTitle = if (isAr) "توثيق تقارير الموقع بسرعة ودقة" else "Field reporting built for site clarity"
    val signInSubtitle = if (isAr) "تقارير زيارة موقع ومحاضر اجتماعات ثنائية اللغة PDF وجاهزة للمشاركة عبر واتساب." else "Bilingual Site Visit Reports & Minutes of Meeting, exported as crisp WhatsApp-ready PDFs."
    val signInWithGoogle = if (isAr) "تسجيل الدخول بحساب Google" else "Sign in with Google"
    val exploreSample = if (isAr) "تجربة مشروع نموذجي (Debug فقط)" else "Explore sample project"
    val sampleNoticeBanner = if (isAr) "وضع النموذج التجريبي — البيانات محلية ومعزولة عن الحسابات الحقيقية" else "Sample Sandbox — Local fictional data isolated from real accounts"

    val newSiteVisit = if (isAr) "زيارة موقع جديدة" else "New site visit"
    val newMeetingMinutes = if (isAr) "محضر اجتماع" else "Meeting minutes"
    val resumeDraft = if (isAr) "استكمال المسودة" else "Resume draft"
    val switchProject = if (isAr) "تبديل المشروع" else "Switch project"
    val recentDocuments = if (isAr) "أحدث المستندات" else "Recent documents"
    val activeProject = if (isAr) "المشروع النشط" else "Active project"
    val noProjectsYet = if (isAr) "لسه مفيش مشاريع. أضف أول مشروع بالكود والاسم." else "No projects yet. Create one with just a code and name."

    val search = if (isAr) "بحث..." else "Search..."
    val createProject = if (isAr) "مشروع جديد" else "New project"
    val editProject = if (isAr) "تعديل المشروع" else "Edit project"
    val showArchived = if (isAr) "عرض المؤرشفة" else "Show archived"
    val archive = if (isAr) "أرشفة" else "Archive"
    val unarchive = if (isAr) "إلغاء الأرشفة" else "Restore"
    val save = if (isAr) "حفظ" else "Save"
    val cancel = if (isAr) "إلغاء" else "Cancel"
    val delete = if (isAr) "حذف" else "Delete"
    val undo = if (isAr) "تراجع" else "Undo"
    val close = if (isAr) "إغلاق" else "Close"
    val retry = if (isAr) "إعادة المحاولة" else "Retry"
    val done = if (isAr) "تم" else "Done"
    val savedLabel = if (isAr) "تم الحفظ تلقائياً" else "Autosaved"
    val savingLabel = if (isAr) "جاري الحفظ..." else "Saving..."

    val photoAction = if (isAr) "صورة" else "Photo"
    val voiceAction = if (isAr) "صوت" else "Voice"
    val addNoteAction = if (isAr) "إضافة بند" else "Add note"
    val previewPdfAction = if (isAr) "معاينة PDF" else "Preview PDF"
    val templatesAction = if (isAr) "قوالب" else "Templates"
    val linkPreviousAction = if (isAr) "ربط بند سابق" else "Link open item"

    val outputLanguageLabel = if (isAr) "لغة التقرير" else "Report language"
    val dictationLanguageLabel = if (isAr) "لغة الإملاء" else "Dictation language"
    val uiLanguageLabel = if (isAr) "لغة الواجهة" else "App language"

    val duplicate = if (isAr) "نسخ كمسودة جديدة" else "Duplicate draft"
    val createRevision = if (isAr) "إنشاء مراجعة (R)" else "Create revision"
    val issueReport = if (isAr) "اعتماد وإصدار التقرير" else "Issue report"
    val sharePdf = if (isAr) "مشاركة PDF" else "Share PDF"
    val copyMessage = if (isAr) "نسخ الرسالة" else "Copy message"

    val signOut = if (isAr) "تسجيل الخروج" else "Sign out"
    val officeProfile = if (isAr) "بيانات المكتب الهندسي" else "Office profile"
    val engineerProfile = if (isAr) "بيانات المهندس والتوقيع" else "Engineer & signature"
    val theme = if (isAr) "المظهر" else "Theme"
    val privacyNotice = if (isAr) "الخصوصية والمزامنة" else "Privacy & local storage"
    val privacyBody = if (isAr) {
        "النصوص فقط بتتزامن على السحابة (Firestore) عند تسجيل الدخول. الصور والتسجيلات الصوتية والتوقيع وملفات PDF بتفضل محفوظة محلياً على جهازك فقط ولا يتم رفعها تلقائياً."
    } else {
        "Only structured text syncs to your private Firestore account when signed in. Photos, audio, signatures, and exported PDFs stay private and local on this device by default."
    }

    fun docTypeLabel(type: DocType): String = when (type) {
        DocType.SVR -> if (isAr) "تقرير زيارة موقع" else "Site Visit Report"
        DocType.MOM -> if (isAr) "محضر اجتماع" else "Minutes of Meeting"
    }

    fun statusLabel(status: ReportStatus): String = when (status) {
        ReportStatus.SAMPLE -> sampleBadge
        ReportStatus.DRAFT -> draftBadge
        ReportStatus.ISSUED -> issuedBadge
    }

    fun itemTypeLabel(type: ItemType): String = when (type) {
        ItemType.OBSERVATION -> if (isAr) "ملاحظة" else "Observation"
        ItemType.CONFIRMED_DECISION -> if (isAr) "قرار مؤكد" else "Confirmed decision"
        ItemType.AGREED_ACTION -> if (isAr) "إجراء متفق عليه" else "Agreed action"
        ItemType.DISCUSSION -> if (isAr) "مناقشة" else "Discussion"
        ItemType.REQUEST -> if (isAr) "طلب" else "Request"
        ItemType.PENDING_PROPOSAL -> if (isAr) "مقترح بانتظار الاعتماد" else "Pending proposal"
    }

    fun itemStatusLabel(status: ItemStatus): String = when (status) {
        ItemStatus.OPEN -> if (isAr) "مفتوح" else "Open"
        ItemStatus.IN_PROGRESS -> if (isAr) "قيد التنفيذ" else "In progress"
        ItemStatus.PENDING_APPROVAL -> if (isAr) "بانتظار الاعتماد" else "Pending approval"
        ItemStatus.CLOSED -> if (isAr) "مغلق" else "Closed"
    }

    fun priorityLabel(priority: ItemPriority): String = when (priority) {
        ItemPriority.LOW -> if (isAr) "منخفضة" else "Low"
        ItemPriority.MEDIUM -> if (isAr) "متوسطة" else "Medium"
        ItemPriority.HIGH -> if (isAr) "مرتفعة" else "High"
        ItemPriority.CRITICAL -> if (isAr) "حرجة" else "Critical"
    }

    fun tradeLabel(trade: String): String = if (!isAr) trade else when (trade) {
        "Civil" -> "مدني"
        "Structure" -> "إنشائي"
        "Masonry" -> "مباني"
        "Finishing" -> "تشطيبات"
        "Waterproofing" -> "عزل مائي"
        "Electrical" -> "كهرباء"
        "Plumbing" -> "صحي"
        "HVAC" -> "تكييف (HVAC)"
        "External works" -> "أعمال خارجية"
        else -> trade
    }

    fun itemCountLabel(count: Int): String = if (isAr) {
        when (count) {
            0 -> "لا توجد بنود"
            1 -> "بند واحد"
            2 -> "بندان"
            in 3..10 -> "$count بنود"
            else -> "$count بنداً"
        }
    } else {
        if (count == 1) "1 item" else "$count items"
    }
}

fun stringsFor(lang: UiLanguage): AppStrings = AppStrings(isAr = lang == UiLanguage.AR)
