package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.siteNoteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sitenote_prefs"
)

data class UserPrefsSnapshot(
    val uiLanguage: UiLanguage = UiLanguage.EN,
    val defaultOutputLanguage: OutputLanguage = OutputLanguage.EN,
    val defaultDictationLanguage: DictationLanguage = DictationLanguage.MIXED,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val activeProjectId: String? = null,
    val aiAudioConsentAccepted: Boolean = false,
    val pdfQualityPreset: PdfQualityPreset = PdfQualityPreset.STANDARD,
    val profile: OfficeEngineerProfile = OfficeEngineerProfile()
)

class PreferencesStore(private val context: Context) {

    private fun key(scope: AccountScope, name: String) =
        stringPreferencesKey("${scope.partitionKey}_$name")

    private fun boolKey(scope: AccountScope, name: String) =
        booleanPreferencesKey("${scope.partitionKey}_$name")

    private val globalUiLangKey = stringPreferencesKey("global_ui_lang")
    private val globalThemeKey = stringPreferencesKey("global_theme_mode")

    fun observeGlobalUiLanguage(): Flow<UiLanguage> =
        context.siteNoteDataStore.data.map { prefs ->
            val raw = prefs[globalUiLangKey]
            UiLanguage.entries.firstOrNull { it.name == raw } ?: UiLanguage.EN
        }

    fun observeGlobalThemeMode(): Flow<ThemeMode> =
        context.siteNoteDataStore.data.map { prefs ->
            val raw = prefs[globalThemeKey]
            ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
        }

    fun observeForScope(scope: AccountScope): Flow<UserPrefsSnapshot> =
        context.siteNoteDataStore.data.map { prefs ->
            val uiLang = UiLanguage.entries.firstOrNull {
                it.name == (prefs[key(scope, "ui_lang")] ?: prefs[globalUiLangKey])
            } ?: UiLanguage.EN
            val outLang = OutputLanguage.entries.firstOrNull {
                it.name == prefs[key(scope, "out_lang")]
            } ?: OutputLanguage.EN
            val dictLang = DictationLanguage.entries.firstOrNull {
                it.name == prefs[key(scope, "dict_lang")]
            } ?: DictationLanguage.MIXED
            val theme = ThemeMode.entries.firstOrNull {
                it.name == (prefs[key(scope, "theme")] ?: prefs[globalThemeKey])
            } ?: ThemeMode.SYSTEM
            val preset = PdfQualityPreset.entries.firstOrNull {
                it.name == prefs[key(scope, "pdf_preset")]
            } ?: PdfQualityPreset.STANDARD

            val defaultEngineer = if (scope.isSampleSandbox) "Sample Site Engineer" else ""
            val defaultCompanyEn = "Al Durra Engineering Consultants"
            val defaultCompanyAr = "الدرة للاستشارات الهندسية"

            UserPrefsSnapshot(
                uiLanguage = uiLang,
                defaultOutputLanguage = outLang,
                defaultDictationLanguage = dictLang,
                themeMode = theme,
                activeProjectId = prefs[key(scope, "active_project_id")],
                aiAudioConsentAccepted = prefs[boolKey(scope, "ai_audio_consent")] ?: false,
                pdfQualityPreset = preset,
                profile = OfficeEngineerProfile(
                    engineerName = prefs[key(scope, "eng_name")] ?: defaultEngineer,
                    engineerTitle = prefs[key(scope, "eng_title")] ?: "Site Engineer",
                    companyNameEn = prefs[key(scope, "comp_en")] ?: defaultCompanyEn,
                    companyNameAr = prefs[key(scope, "comp_ar")] ?: defaultCompanyAr,
                    companyContact = prefs[key(scope, "comp_contact")] ?: "",
                    companyFooter = prefs[key(scope, "comp_footer")] ?: "",
                    logoLocalPath = prefs[key(scope, "comp_logo")],
                    signatureLocalPath = prefs[key(scope, "eng_sig")]
                )
            )
        }

    suspend fun setUiLanguage(scope: AccountScope?, language: UiLanguage) {
        context.siteNoteDataStore.edit { prefs ->
            prefs[globalUiLangKey] = language.name
            if (scope != null) prefs[key(scope, "ui_lang")] = language.name
        }
    }

    suspend fun setDefaultOutputLanguage(scope: AccountScope, language: OutputLanguage) {
        context.siteNoteDataStore.edit { prefs ->
            prefs[key(scope, "out_lang")] = language.name
        }
    }

    suspend fun setDefaultDictationLanguage(scope: AccountScope, language: DictationLanguage) {
        context.siteNoteDataStore.edit { prefs ->
            prefs[key(scope, "dict_lang")] = language.name
        }
    }

    suspend fun setThemeMode(scope: AccountScope?, mode: ThemeMode) {
        context.siteNoteDataStore.edit { prefs ->
            prefs[globalThemeKey] = mode.name
            if (scope != null) prefs[key(scope, "theme")] = mode.name
        }
    }

    suspend fun setActiveProjectId(scope: AccountScope, projectId: String?) {
        context.siteNoteDataStore.edit { prefs ->
            if (projectId == null) prefs.remove(key(scope, "active_project_id"))
            else prefs[key(scope, "active_project_id")] = projectId
        }
    }

    suspend fun setAiAudioConsent(scope: AccountScope, accepted: Boolean) {
        context.siteNoteDataStore.edit { prefs ->
            prefs[boolKey(scope, "ai_audio_consent")] = accepted
        }
    }

    suspend fun setPdfQualityPreset(scope: AccountScope, preset: PdfQualityPreset) {
        context.siteNoteDataStore.edit { prefs ->
            prefs[key(scope, "pdf_preset")] = preset.name
        }
    }

    suspend fun saveProfile(scope: AccountScope, profile: OfficeEngineerProfile) {
        context.siteNoteDataStore.edit { prefs ->
            prefs[key(scope, "eng_name")] = profile.engineerName
            prefs[key(scope, "eng_title")] = profile.engineerTitle
            prefs[key(scope, "comp_en")] = profile.companyNameEn
            prefs[key(scope, "comp_ar")] = profile.companyNameAr
            prefs[key(scope, "comp_contact")] = profile.companyContact
            prefs[key(scope, "comp_footer")] = profile.companyFooter
            if (profile.logoLocalPath != null) prefs[key(scope, "comp_logo")] = profile.logoLocalPath
            else prefs.remove(key(scope, "comp_logo"))
            if (profile.signatureLocalPath != null) prefs[key(scope, "eng_sig")] = profile.signatureLocalPath
            else prefs.remove(key(scope, "eng_sig"))
        }
    }

    suspend fun clearScope(scope: AccountScope) {
        val prefix = "${scope.partitionKey}_"
        context.siteNoteDataStore.edit { prefs ->
            val keysToRemove = prefs.asMap().keys.filter { it.name.startsWith(prefix) }
            keysToRemove.forEach { prefs.remove(it) }
        }
    }
}
