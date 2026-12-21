package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DictationLanguage
import com.example.data.OutputLanguage
import com.example.data.PendingJobEntity
import com.example.data.ThemeMode
import com.example.data.UiLanguage
import com.example.data.UserPrefsSnapshot
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ltr

@Composable
fun SettingsScreen(
    prefs: UserPrefsSnapshot,
    isSampleSandbox: Boolean,
    userEmail: String?,
    pendingJobs: List<PendingJobEntity>,
    storageBytes: Long,
    strings: AppStrings,
    onEditOfficeProfile: () -> Unit,
    onSetUiLanguage: (UiLanguage) -> Unit,
    onSetDefaultOutputLanguage: (OutputLanguage) -> Unit,
    onSetDictationLanguage: (DictationLanguage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onRetrySync: () -> Unit,
    onDeleteLocalData: () -> Unit,
    onSignOut: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    val storageMb = String.format(java.util.Locale.US, "%.1f MB", storageBytes / (1024f * 1024f))

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.settings, style = MaterialTheme.typography.headlineMedium)
        }

        // Account card
        item {
            SettingsCard {
                Text(
                    if (isSampleSandbox) strings.sampleBadge else (userEmail ?: "Signed-in Engineer"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (isSampleSandbox) {
                        if (strings.isAr) "مساحة تجربة محلية معزولة عن الحسابات الحقيقية" else "Isolated debug sandbox (not synced)"
                    } else {
                        if (strings.isAr) "مزامنة النصوص معزولة لكل حساب مهندس" else "Account-isolated text sync enabled"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (isSampleSandbox && strings.isAr) "خروج من الوضع التجريبي" else if (isSampleSandbox) "Exit sample sandbox" else strings.signOut)
                }
            }
        }

        // Office & Engineer profile
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Business, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(strings.officeProfile, style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    if (strings.isAr) prefs.profile.companyNameAr.ifBlank { prefs.profile.companyNameEn }
                    else prefs.profile.companyNameEn.ifBlank { prefs.profile.companyNameAr },
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${prefs.profile.engineerName.ifBlank { "—" }} • ${prefs.profile.engineerTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onEditOfficeProfile,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("edit_office_profile_button")
                ) {
                    Text(strings.engineerProfile)
                }
            }
        }

        // Languages (all 3 independent!)
        item {
            SettingsCard {
                Text(strings.uiLanguageLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.uiLanguage == UiLanguage.EN, onClick = { onSetUiLanguage(UiLanguage.EN) }, label = { Text("English") }, modifier = Modifier.heightIn(min = 48.dp).testTag("ui_lang_en_chip"))
                    FilterChip(selected = prefs.uiLanguage == UiLanguage.AR, onClick = { onSetUiLanguage(UiLanguage.AR) }, label = { Text("العربية") }, modifier = Modifier.heightIn(min = 48.dp).testTag("ui_lang_ar_chip"))
                }
                Spacer(Modifier.height(4.dp))
                Text(strings.outputLanguageLabel + " (" + (if (strings.isAr) "الافتراضي" else "default") + ")", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.defaultOutputLanguage == OutputLanguage.EN, onClick = { onSetDefaultOutputLanguage(OutputLanguage.EN) }, label = { Text("English") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = prefs.defaultOutputLanguage == OutputLanguage.AR, onClick = { onSetDefaultOutputLanguage(OutputLanguage.AR) }, label = { Text("العربية") }, modifier = Modifier.heightIn(min = 48.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(strings.dictationLanguageLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.defaultDictationLanguage == DictationLanguage.AR_EG, onClick = { onSetDictationLanguage(DictationLanguage.AR_EG) }, label = { Text(if (strings.isAr) "مصري" else "Egyptian AR") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = prefs.defaultDictationLanguage == DictationLanguage.MIXED, onClick = { onSetDictationLanguage(DictationLanguage.MIXED) }, label = { Text(if (strings.isAr) "مختلط" else "Mixed") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = prefs.defaultDictationLanguage == DictationLanguage.EN, onClick = { onSetDictationLanguage(DictationLanguage.EN) }, label = { Text("English") }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }

        // Theme
        item {
            SettingsCard {
                Text(strings.theme, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.themeMode == ThemeMode.SYSTEM, onClick = { onSetThemeMode(ThemeMode.SYSTEM) }, label = { Text(if (strings.isAr) "تلقائي" else "System") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = prefs.themeMode == ThemeMode.LIGHT, onClick = { onSetThemeMode(ThemeMode.LIGHT) }, label = { Text(if (strings.isAr) "فاتح" else "Light") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = prefs.themeMode == ThemeMode.DARK, onClick = { onSetThemeMode(ThemeMode.DARK) }, label = { Text(if (strings.isAr) "داكن" else "Dark") }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }

        // Privacy & Sync Queue
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Lock, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(strings.privacyNotice, style = MaterialTheme.typography.titleMedium)
                }
                Text(strings.privacyBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    (if (strings.isAr) "المساحة المحلية المستخدمة: " else "Local private media/PDF storage: ") + ltr(storageMb),
                    style = MaterialTheme.typography.labelMedium
                )
                if (!isSampleSandbox) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (strings.isAr) "مهام مزامنة معلّقة: ${pendingJobs.size}" else "Pending sync jobs: ${pendingJobs.size}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        OutlinedButton(
                            onClick = onRetrySync,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.CloudSync, null, Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(strings.retry)
                        }
                    }
                }
                OutlinedButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Outlined.DeleteForever, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (strings.isAr) "مسح البيانات المحلية لهذا الحساب" else "Clear local data for this scope")
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(if (strings.isAr) "تأكيد مسح البيانات المحلية" else "Clear local data?") },
            text = {
                Text(
                    if (strings.isAr) "سيتم حذف الملفات المحلية والصور والمسودات المحفوظة على هذا الجهاز لهذا الحساب فقط."
                    else "This deletes local photos, drafts, audio, and exported PDFs stored on this device for this account scope."
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirmClear = false; onDeleteLocalData() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}
