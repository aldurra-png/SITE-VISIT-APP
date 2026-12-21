package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.AiWritingGuard
import com.example.ai.StructuredAiItem
import com.example.data.DictationLanguage
import com.example.data.DocType
import com.example.data.OutputLanguage
import com.example.ui.AiWorkbenchState
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.voice.VoiceRecorder
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAiScreen(
    docType: DocType,
    outputLanguage: OutputLanguage,
    defaultDictationLanguage: DictationLanguage,
    consentAccepted: Boolean,
    audioDir: File,
    aiState: AiWorkbenchState,
    strings: AppStrings,
    onAcceptConsent: () -> Unit,
    onTranscribeAudio: (File, DictationLanguage) -> Unit,
    onRewriteSource: (String, DocType, OutputLanguage) -> Unit,
    onAcceptStructuredItem: (rawTranscript: String, correctedSource: String, StructuredAiItem) -> Unit,
    onResetAiState: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context) }

    var dictLang by remember { mutableStateOf(defaultDictationLanguage) }
    var isRecording by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var level by remember { mutableFloatStateOf(0f) }
    var recordedFile by remember { mutableStateOf<File?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    var showConsentDialog by remember { mutableStateOf(false) }

    var rawTranscript by remember { mutableStateOf("") }
    var correctedSource by remember { mutableStateOf("") }
    var recordError by remember { mutableStateOf<String?>(null) }

    // Ensure microphone stops immediately when leaving this screen (no background listening!)
    DisposableEffect(Unit) {
        onDispose { recorder.releaseAll() }
    }
    BackHandler {
        recorder.releaseAll()
        onBack()
    }

    LaunchedEffect(isRecording, isPaused) {
        while (isRecording && !isPaused) {
            delay(200)
            level = recorder.currentAmplitudeNormalized()
        }
        if (!isRecording || isPaused) level = 0f
    }
    LaunchedEffect(isRecording, isPaused) {
        while (isRecording && !isPaused) {
            delay(1000)
            elapsedSeconds++
        }
    }

    LaunchedEffect(aiState) {
        if (aiState is AiWorkbenchState.Transcribed) {
            rawTranscript = aiState.rawTranscript
            correctedSource = aiState.rawTranscript
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            permissionDenied = false
            elapsedSeconds = 0
            val res = recorder.startRecording(audioDir)
            res.onSuccess {
                recordedFile = it
                isRecording = true
                isPaused = false
                recordError = null
            }.onFailure {
                recordError = it.localizedMessage ?: "Unable to start microphone."
            }
        } else {
            permissionDenied = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { recorder.releaseAll(); onBack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, strings.close)
                    }
                },
                title = { Text(if (strings.isAr) "الإملاء الصوتي والصياغة" else "Voice & AI drafting") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Dictation language selector (independent!)
            Text(strings.dictationLanguageLabel, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = dictLang == DictationLanguage.AR_EG, onClick = { dictLang = DictationLanguage.AR_EG }, label = { Text(if (strings.isAr) "مصري" else "Egyptian AR") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = dictLang == DictationLanguage.MIXED, onClick = { dictLang = DictationLanguage.MIXED }, label = { Text(if (strings.isAr) "مختلط" else "Mixed") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = dictLang == DictationLanguage.EN, onClick = { dictLang = DictationLanguage.EN }, label = { Text("English") }, modifier = Modifier.heightIn(min = 48.dp))
            }

            // Explicit tap-to-record card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val mm = elapsedSeconds / 60
                    val ss = elapsedSeconds % 60
                    Text(
                        String.format(java.util.Locale.US, "%02d:%02d", mm, ss),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                    if (isRecording) {
                        LinearProgressIndicator(
                            progress = { level },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isRecording) {
                            Button(
                                onClick = {
                                    if (!consentAccepted) {
                                        showConsentDialog = true
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            elapsedSeconds = 0
                                            val res = recorder.startRecording(audioDir)
                                            res.onSuccess { recordedFile = it; isRecording = true; isPaused = false; recordError = null }
                                                .onFailure { recordError = it.localizedMessage }
                                        } else {
                                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 50.dp).testTag("voice_record_button")
                            ) {
                                Icon(Icons.Outlined.Mic, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (strings.isAr) "تسجيل ملاحظة" else "Tap to record")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    if (isPaused) { recorder.resumeRecording(); isPaused = false }
                                    else { recorder.pauseRecording(); isPaused = true }
                                },
                                modifier = Modifier.heightIn(min = 50.dp)
                            ) {
                                Icon(if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPaused) (if (strings.isAr) "استئناف" else "Resume") else (if (strings.isAr) "إيقاف مؤقت" else "Pause"))
                            }
                            Button(
                                onClick = {
                                    recordedFile = recorder.stopRecording()
                                    isRecording = false
                                    isPaused = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.heightIn(min = 50.dp)
                            ) {
                                Icon(Icons.Outlined.Stop, null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (strings.isAr) "إنهاء" else "Stop")
                            }
                        }
                    }

                    recordedFile?.takeIf { !isRecording && it.exists() }?.let { file ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                if (isPlaying) { recorder.stopPlayback(); isPlaying = false }
                                else {
                                    isPlaying = true
                                    recorder.playFile(file) { isPlaying = false }
                                }
                            }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Icon(if (isPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow, null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPlaying) "Stop" else (if (strings.isAr) "تشغيل" else "Replay"))
                            }
                            IconButton(onClick = { recorder.deleteRecording(); recordedFile = null; elapsedSeconds = 0 }) {
                                Icon(Icons.Outlined.DeleteOutline, strings.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Button(
                            onClick = { onTranscribeAudio(file, dictLang) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isAr) "تفريغ حرفي عبر Gemini" else "Transcribe literally via Gemini")
                        }
                    }

                    if (permissionDenied) {
                        Text(
                            if (strings.isAr) "تم رفض إذن الميكروفون — يمكنك الكتابة يدوياً بالأسفل."
                            else "Microphone permission denied — use manual typing below.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    recordError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Quick editable example chips for testing without mic
            Text(if (strings.isAr) "أمثلة إملاء قابلة للتعديل:" else "Editable dictation examples:", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = {
                        val ex = "فيه تطبيل في البلاستر جنب باب المجلس والمقاول يصلحه قبل الدهان."
                        rawTranscript = ex; correctedSource = ex
                    },
                    label = { Text(if (strings.isAr) "تطبيل بلاستر" else "Plaster example") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val ex = "الفتحة ٢٢٠ سم مش ٢٠٠ سم، ولسه ما اعتمدناش الشوب دروينج."
                        rawTranscript = ex; correctedSource = ex
                    },
                    label = { Text(if (strings.isAr) "فتحة 220 سم" else "220 cm example") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }

            // Stage 1: Literal transcript (preserved) & Corrected source (editable)
            if (rawTranscript.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(if (strings.isAr) "النص الأصلي المفرّغ (محفوظ)" else "Original literal transcript (preserved)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(rawTranscript, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            OutlinedTextField(
                value = correctedSource,
                onValueChange = { correctedSource = it },
                label = { Text(if (strings.isAr) "النص المصحح (اكتب أو عدّل قبل الصياغة)" else "Corrected source note (edit or type here)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("corrected_source_input")
            )

            Button(
                onClick = { onRewriteSource(correctedSource.trim(), docType, outputLanguage) },
                enabled = correctedSource.isNotBlank() && aiState !is AiWorkbenchState.Loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("ai_rewrite_button")
            ) {
                Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (strings.isAr) "صياغة هندسية احترافية (${outputLanguage.name})"
                    else "Generate consultant wording (${outputLanguage.name})"
                )
            }

            // AI State feedback
            when (aiState) {
                is AiWorkbenchState.Loading -> {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(aiState.stepLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is AiWorkbenchState.Error -> {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (correctedSource.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onRewriteSource(correctedSource.trim(), docType, outputLanguage) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text(strings.retry) }
                                }
                                TextButton(onClick = { onResetAiState() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(strings.close) }
                            }
                        }
                    }
                }
                is AiWorkbenchState.StructuredReady -> {
                    Text(if (strings.isAr) "راجع وعدّل البنود قبل إضافتها للتقرير:" else "Review & edit items before adding:", style = MaterialTheme.typography.titleMedium)
                    aiState.items.forEachIndexed { idx, item ->
                        var editTitle by remember(item, idx) { mutableStateOf(item.title.orEmpty()) }
                        var editBody by remember(item, idx) { mutableStateOf(item.observationOrDiscussion.orEmpty()) }
                        var editAction by remember(item, idx) { mutableStateOf(item.action.orEmpty()) }
                        var editResp by remember(item, idx) { mutableStateOf(item.responsibleParty.orEmpty()) }
                        var editDue by remember(item, idx) { mutableStateOf(item.dueText.orEmpty()) }
                        var accepted by remember(item, idx) { mutableStateOf(false) }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (accepted) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(item.type, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                OutlinedTextField(
                                    value = editTitle,
                                    onValueChange = { editTitle = it },
                                    label = { Text(if (strings.isAr) "العنوان" else "Title") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = editBody,
                                    onValueChange = { editBody = it },
                                    label = { Text(if (strings.isAr) "الصياغة المهنية" else "Consultant wording") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = editAction,
                                    onValueChange = { editAction = it },
                                    label = { Text(if (strings.isAr) "الإجراء المطلوب" else "Action required") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = editResp,
                                        onValueChange = { editResp = it },
                                        label = { Text(if (strings.isAr) "المسؤول" else "Responsible") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = editDue,
                                        onValueChange = { editDue = it },
                                        label = { Text(if (strings.isAr) "الموعد" else "Due") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Text("Source excerpt: \"${item.sourceExcerpt}\"", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (item.reviewFlags.isNotEmpty()) {
                                    Surface(color = AmberWarningBg, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            AiWritingGuard.formatFlagsForDisplay(item.reviewFlags, strings.isAr).forEach { f ->
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Icon(Icons.Outlined.WarningAmber, null, Modifier.size(14.dp), tint = AmberWarning)
                                                    Text(f, style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                                                }
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        accepted = true
                                        val edited = item.copy(
                                            title = editTitle.trim().ifBlank { null },
                                            observationOrDiscussion = editBody.trim().ifBlank { null },
                                            action = editAction.trim().ifBlank { null },
                                            responsibleParty = editResp.trim().ifBlank { null },
                                            dueText = editDue.trim().ifBlank { null }
                                        )
                                        onAcceptStructuredItem(rawTranscript, correctedSource, edited)
                                    },
                                    enabled = !accepted,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (accepted) (if (strings.isAr) "تمت الإضافة" else "Added")
                                        else (if (strings.isAr) "اعتماد وإضافة للتقرير" else "Accept & add to report")
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {}
            }
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text(if (strings.isAr) "معالجة الصوت عبر السحابة" else "Cloud audio processing notice") },
            text = {
                Text(
                    if (strings.isAr) "عند طلب التفريغ أو الصياغة، يتم إرسال هذا التسجيل الصوتي أو النص فقط إلى خدمة Gemini عبر Firebase AI Logic. لا يتم إرسال الصور أو جهات الاتصال أو ملفات المشروع الأخرى."
                    else "When you request transcription or rewriting, only this voice clip or corrected note is sent to Gemini via Firebase AI Logic. Photos, contacts, and other project records are never sent automatically."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showConsentDialog = false
                    onAcceptConsent()
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        elapsedSeconds = 0
                        val res = recorder.startRecording(audioDir)
                        res.onSuccess { recordedFile = it; isRecording = true; isPaused = false }
                    } else {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) { Text(if (strings.isAr) "موافق ومتابعة" else "Accept & continue") }
            },
            dismissButton = { TextButton(onClick = { showConsentDialog = false }) { Text(strings.cancel) } }
        )
    }
}
