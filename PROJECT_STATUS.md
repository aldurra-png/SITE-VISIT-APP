# SiteNote — Project Status & Handover Guide

**App ID:** `ae.sitenote.fieldpilot`  
**Firebase Project:** `gen-lang-client-0622036492`  
**Named Firestore Database:** `ai-studio-android-sitenote-5df6901d-5995-4baf-8b9e-5080917547a2`  

---

## 1. Honest Verification Checklist

### Tested (Actually Run & Passed)
- [x] **Kotlin/Compose Android Build (`compile_applet`)** — compiled cleanly with AGP 9.1.1 / Kotlin 2.4.21 / Compose / KSP / Room / Firebase BoM 35.1.0.
- [x] **Firestore Security Rules Emulator (`firestore.test.js`)** — **6 / 6 passed**:
  - Unauthenticated reads & writes denied
  - Owner CRUD on projects, reports, and items works; `ISSUED` reports AND their `items` subcollection are locked against edits/deletes
  - Cross-account engineer reads, lists, writes, and deletes denied
  - Shadow field (`isAdmin`) and immutable `userId` change rejected
  - Sequence counter only increments forward
  - Future tampered timestamps rejected
- [x] **Firestore Security Rules Deployed** — verified rules deployed via `fax.DeployRules` to `gen-lang-client-0622036492`.
- [x] **AI Writing Guardrails (`AiWritingGuardTest`)** — **5 / 5 passed**:
  - Arabic-Indic digit normalization (`٢٢٠` / `٢٠٠` -> `220` / `200`)
  - All 3 Egyptian Arabic field examples (hollow plaster beside majlis door, Thursday unapproved proposal, 220 cm vs 200 cm + unapproved shop drawings)
  - Invented number detection (`NEW_NUMBER_CHECK:48`)
  - Source excerpt literal grounding check
- [x] **Room UID Isolation & Data Integrity (`SiteNoteRoomIsolationTest`)** — **2 / 2 passed**:
  - Engineer A and Engineer B databases are strictly partitioned (`sitenote_user_<uid>.db`)
  - Duplicate draft clears `aiApproved` and `confirmedDate`
  - Issuing a report and creating a linked `-R01` revision preserves `parentReportId` and increments `revisionNumber`
  - *Critical bug caught & fixed during testing:* replaced `@Insert(onConflict = REPLACE)` with Room `@Upsert` across all DAOs so updating a report no longer triggers SQLite `ON DELETE CASCADE` and wipes items/attendees/photos.
- [x] **PDF Filename, Share Message & Pagination (`SiteNotePdfEngineRobolectricTest`)** — **3 / 3 passed**:
  - `DEMO-01_SVR-001_2026-12-21_EN.pdf` and `DEMO-01_MOM-001-R01_2026-12-21_AR.pdf` naming contract
  - Sample share message generation in English (`[SAMPLE]`) and Arabic (`[نموذج تجريبي]`)
  - Pass 1 dry-run layout pagination for short SVR and 10-item Arabic MOM with mixed LTR codes (`AD-183`, `220 cm`, `MEP`)
- [x] **Static Security Audit** — verified zero matches for `signInAnonymously`, `signInWithEmailAndPassword`, or hardcoded `.apps.googleusercontent.com` client IDs in `app/src/main/`.

### Implemented, But NOT Verified on a Real Android Device Yet
- [ ] **Real `PdfDocument` binary rendering & Arabic shaping in WhatsApp PDF viewer** — Robolectric JVM stub does not include native `libpdfium`, so `PdfDocument.startPage()` throws `document is closed!` on the JVM. The two-pass engine and bundled `Cairo` + `IBM Plex Sans` fonts must be visually checked on a real Android phone.
- [ ] **Google Sign-In via Credential Manager** — requires a real Android device with Google Play Services and SHA-1 registered (debug SHA-1 is already registered; add your release SHA-1 before publishing).
- [ ] **Live Gemini AI calls (Transcription, Rewrite, Draft Translation)** — wired via Firebase AI Logic (`Firebase.ai`, App Check protected, no API key in APK). Needs a real online test to verify Egyptian Arabic accuracy and App Check debug token behavior.
- [ ] **Camera capture & Photo Picker** — wired with runtime permission flow, `FileProvider`, EXIF rotation, GPS stripping, and non-destructive annotations/crop. Needs physical phone testing.
- [ ] **Microphone recording (`MediaRecorder`)** — wired with tap-to-record, pause/resume, replay, cloud consent dialog, and automatic stop on screen exit. Needs physical phone testing.
- [ ] **WhatsApp Sharesheet attachment & preview** — wired via `FileProvider` with editable summary message and Standard vs Compact quality presets.
- [ ] **Sunlight legibility, TalkBack, Dark Mode, and Tablet NavigationRail** — layouts built; visual confirmation on physical hardware pending.

### Blocked / Pending Before Public Release
- [ ] **Release signing keystore SHA-1 / SHA-256** — add your upload keystore fingerprints in Firebase Console when preparing a Play Store / release APK.
- [ ] **App Check release attestation** — confirm Play Integrity provider is enabled in Firebase Console before shipping release builds (debug builds already use debug provider).

---

## 2. Top 3 Self-Review Friction Points & Fixes Applied

Viewed from the **Field Engineer**, **Owner**, and **Contractor** perspectives:

1. **Silent Data Loss on Report Edit (Critical — Engineer/Owner/Contractor):**
   - *Issue:* Room's `@Insert(onConflict = REPLACE)` deletes and reinserts the parent report row, triggering `ON DELETE CASCADE` on observations, attendees, and photos.
   - *Fix:* Switched every DAO to Room `@Upsert` (`INSERT ... ON CONFLICT DO UPDATE`), verified with Robolectric.
2. **Follow-Up Traceability & Missing Feedback on Sub-Screens (Contractor/Engineer):**
   - *Issue:* Engineers couldn't pick a prior open item directly inside the report editor, couldn't crop photos, and snackbar messages ("Item added", "Report issued", "Undo") only showed on the main tabs — not inside the editor or PDF preview.
   - *Fix:* Added a **Link open item** picker + `Follow-up` badge, an **80% Center Crop** toggle + live text label preview in photo annotations, and a floating `SnackbarHost` overlay across sub-screens.
3. **Editing AI Output Before Approval (Engineer):**
   - *Issue:* Structured AI suggestions had a single Accept button without inline editing or a direct Retry button on network errors.
   - *Fix:* Made AI preview cards editable (Title, Wording, Action, Responsible, Due) before accepting, and added a **Retry** button on error cards.

---

## 3. دليل الإعداد السريع (بالعامية المصرية البسيطة)

### أولاً: إزاي تجرب التطبيق دلوقتي على التليفون
1. في **Google AI Studio** اضغط على قائمة **Settings / Export** واختر **Build APK** (أو حمّل المشروع كـ ZIP وافتحه في Android Studio).
2. لأن النسخة التجريبية (**Debug**) فيها وضع معزول اسمه **Explore sample project**، تقدر تفتح المشروع التجريبي فوراً **من غير تسجيل دخول** وتشوف:
   - تقرير زيارة موقع جاهز (**SVR**) مع صورتين توضيحيتين.
   - محضر اجتماع جاهز (**MOM**) فيه مقترح غير معتمد ليوم الخميس.
   - أمثلة إملاء بالعامية المصرية قابلة للتعديل.
   - معاينة حقيقية لملف PDF وتجربة المشاركة على واتساب. (هتلاقي علامة **Sample** واضحة على التصدير التجريبي.)

### ثانياً: إعداد Firebase الحقيقي (للمزامنة وتسجيل الدخول والذكاء الاصطناعي)
- المشروع **متربط فعلاً** بمشروع Firebase (`gen-lang-client-0622036492`) وقاعدة البيانات والقواعد الأمنية **اترفعت واتختبرت**.
- لو هتعمل نسخة **Release** للنشر على تليفونات الشركة أو Google Play، افتح **Firebase Console** -> **Project Settings** -> أضف بصمة `SHA-1` و `SHA-256` الخاصة بمفتاح الرفع (Release Keystore)، وتأكد من تفعيل **Play Integrity** في قسم **App Check**.
- بالنسبة للذكاء الاصطناعي (Gemini)، التطبيق بيستخدم **Firebase AI Logic**، يعني **مش محتاج تحط أي API Key جوه الكود أو ملف `.env`**.

### ثالثاً: تصدير المشروع وفتحه في Android Studio على Windows
1. من **AI Studio** اضغط **Export ZIP** وحمّل الملف على جهازك.
2. فك الضغط في فولدر سهل زي `C:\Projects\SiteNote`.
3. افتح **Android Studio** -> **Open** -> اختار الفولدر `C:\Projects\SiteNote`.
4. استنى دقيقتين لحد ما **Gradle Sync** يخلص لوحده (لو طلب SDK 37 أو أحدث، اضغط Install).
5. وصّل تليفونك الأندرويد بكابل USB (بعد تفعيل **USB Debugging** من خيارات المطور)، واضغط زرار التشغيل الأخضر **Run (▶)**، وهتلاقي التطبيق نزل على تليفونك فوراً.
6. **اختبارات مهمة لازم تعملها بنفسك على التليفون الحقيقي:**
   - افتح **تقرير زيارة موقع** -> صوّر بالكاميرا -> ارسم سهم وقص الصورة -> احفظ.
   - جرّب **التسجيل الصوتي** بلهجة مصرية مع مصطلحات إنجليزي زي `MEP` و `shop drawing` -> راجع النص -> اضغط صياغة بـ Gemini.
   - حوّل التقرير لـ **العربية** واعمل **Preview PDF** -> ابعته على **واتساب** وافتحه من جوه واتساب وتأكد إن الحروف العربية متصلة ومش مقطعة وإن `AD-183` و `220 cm` مكتوبين مظبوط.
   - جرّب **تسجيل الدخول بحساب Google** من تليفونك، وتأكد إنك لما تسجل خروج وتدخل بحساب تاني كل حساب بيشوف مشاريعه بس.
   - اخرج بالتطبيق للشمس وجرّب قراءة النصوص والأزرار (حجمها 48dp أو أكبر) وجرّب الوضع الداكن (**Dark Mode**).
