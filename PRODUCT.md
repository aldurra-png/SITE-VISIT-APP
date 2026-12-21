# SiteNote — Product Specification

**Client:** Al Durra Engineering Consultants (Dubai, UAE)  
**Platform:** Native Android (Kotlin, Jetpack Compose, Material 3, single activity, single Gradle module)  
**Application ID:** `ae.sitenote.fieldpilot`  
**Namespace (kept for template stability):** `com.example`  

## 1. Product Outcome
An engineer on site opens a project, captures or picks photos, dictates a short note in Egyptian Arabic mixed with English construction terms, reviews and edits the literal transcript and consultant-grade wording, previews a real searchable portrait A4 PDF (Arabic or English), and shares it via the Android Share Sheet (e.g., WhatsApp).

- **Owner:** Understands the site status within 30 seconds from the executive summary and status snapshot.
- **Contractor:** Finds each action item, precise location, photo, responsible party, and confirmed deadline clearly.
- **Engineer:** Retains full control over every statement, approval flag, and issued record.

## 2. Document Scope
Exactly **two** report types are supported:
1. **Site Visit Report (SVR)** — observations, site defects, inspections, open/closed follow-ups, linked prior items, photos/annotations, and editable templates.
2. **Minutes of Meeting (MOM)** — attendees, confirmed decisions, agreed actions, discussions, requests, and clearly separated **pending proposals** (no binding due date).

**Out of scope (explicitly excluded):**
- Continuous meeting recording, background listening, or speaker identification.
- ERP modules, billing, subscriptions, client portal, admin dashboard, or WebView shell.

## 3. Language & Typography
- **Three independent language controls:**
  1. Interface language (`EN` default / `العربية` RTL with mirrored navigation and `ltr()` isolates around project codes, numbers, and dates).
  2. Dictation language (`AR_EG` Egyptian Arabic / `MIXED` / `EN`).
  3. Report output language (`EN` default / `العربية`), switchable per report with optional Gemini draft translation requiring engineer review.
- **Bundled offline fonts (`app/src/main/res/font/`):**
  - **Cairo** (`cairo.ttf`, SIL Open Font License 1.1) — Arabic UI & Arabic PDF body/headings.
  - **IBM Plex Sans** (`ibm_plex_sans.ttf`, SIL Open Font License 1.1) — English UI & English PDF body/headings.
  - Fallback: Android `Typeface.SANS_SERIF` if font loading fails.

## 4. Architecture & Data Isolation
- **Local storage:** UID-partitioned Room databases (`sitenote_<partitionKey>.db`) + UID-scoped DataStore preferences + app-private media folder with `.nomedia`, EXIF orientation normalization, GPS stripping via JPEG re-encoding, thumbnails, and non-destructive annotation copies.
- **Cloud sync:** Firebase Firestore named database (`ai-studio-android-sitenote-5df6901d-5995-4baf-8b9e-5080917547a2`) storing **structured text metadata only** under `/users/{uid}/...` with owner-only security rules, forward-only sequence counters, and terminal locking on `ISSUED` reports and their `items` subcollection.
- **Privacy:** Photos, audio recordings, signatures, internal notes, and exported PDFs stay strictly on-device (`android:allowBackup="false"`).
- **AI & Voice:** Explicit tap-to-record `MediaRecorder` with cloud-audio consent dialog -> **Firebase AI Logic** (`Firebase.ai`, App Check protected, no API key in APK) using `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) fallback -> deterministic `AiWritingGuard` checks (Arabic-Indic digit normalization, missing/new number flags, ambiguous term warnings, source excerpt grounding, approval-state reminders).
- **Authentication:** Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`). No anonymous or email/password auth.
- **Debug Sandbox:** Isolated `Explore sample project` path gated strictly behind `BuildConfig.DEBUG` with fictional `DEMO-01` data, two bundled example site illustrations, editable Egyptian Arabic dictation examples, and visible `Sample` watermark/badge on exports.

## 5. PDF Output Contract
- **Format:** Native searchable portrait A4 (`595 x 842 pt`, ~15 mm margins) via `PdfDocument` + `StaticLayout` + HarfBuzz Arabic shaping.
- **Two-pass rendering:** Pass 1 computes exact page count (`doc = null`); Pass 2 renders real pages with accurate `Page X of Y` footers and continuation labels.
- **Naming:** `<PROJECT_CODE>_<REF>[_R01]_<YYYY-MM-DD>_<EN|AR>.pdf`.
- **Quality presets:** Standard and WhatsApp Compact.
- **Sharing:** Android `FileProvider` Sharesheet with editable WhatsApp summary message (including `[SAMPLE]` / `[نموذج تجريبي]` tag for sandbox reports).
