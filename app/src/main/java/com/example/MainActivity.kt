package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountScope
import com.example.data.DocType
import com.example.data.MediaEntity
import com.example.data.OutputLanguage
import com.example.data.PreferencesStore
import com.example.data.ProjectEntity
import com.example.data.SiteNoteDatabase
import com.example.data.ThemeMode
import com.example.data.UiLanguage
import com.example.firebase.AuthManager
import com.example.firebase.configureAppCheck
import com.example.ui.SiteNoteViewModel
import com.example.ui.components.OfficeProfileDialog
import com.example.ui.components.ProjectEditorDialog
import com.example.ui.components.SignaturePadDialog
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PdfPreviewScreen
import com.example.ui.screens.PhotoAnnotationScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ReportEditorScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceAiScreen
import com.example.ui.theme.SiteNoteTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class MainTab { HOME, PROJECTS, REPORTS, SETTINGS }

private sealed interface SubScreen {
    data object None : SubScreen
    data object ReportEditor : SubScreen
    data object VoiceAi : SubScreen
    data class PhotoAnnotate(val media: MediaEntity) : SubScreen
    data object PdfPreview : SubScreen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Edge-to-edge UI
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val prefsStore = remember(context) { PreferencesStore(context) }
            val globalUiLang by prefsStore.observeGlobalUiLanguage().collectAsState(initial = UiLanguage.EN)
            val globalTheme by prefsStore.observeGlobalThemeMode().collectAsState(initial = ThemeMode.SYSTEM)
            val scope = rememberCoroutineScope()

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            var sampleSandboxActive by remember { mutableStateOf(false) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                    if (auth.currentUser != null) sampleSandboxActive = false
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            val darkTheme = when (globalTheme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val activeScope: AccountScope? = when {
                currentUser != null -> AccountScope.AuthenticatedUser(currentUser!!.uid, currentUser!!.email)
                BuildConfig.DEBUG && sampleSandboxActive -> AccountScope.SampleSandbox
                else -> null
            }

            SiteNoteTheme(
                darkTheme = darkTheme,
                isArabicUi = globalUiLang == UiLanguage.AR
            ) {
                if (activeScope == null) {
                    val strings = stringsFor(globalUiLang)
                    AuthScreen(
                        uiLanguage = globalUiLang,
                        strings = strings,
                        onToggleLanguage = { lang -> scope.launch { prefsStore.setUiLanguage(null, lang) } },
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onEnterDebugSample = {
                            if (BuildConfig.DEBUG) sampleSandboxActive = true
                        }
                    )
                } else {
                    // Key by partitionKey so switching engineers or exiting sandbox resets ViewModels and cancels listeners cleanly
                    key(activeScope.partitionKey) {
                        SiteNoteScopedApp(
                            accountScope = activeScope,
                            onSignOut = {
                                SiteNoteDatabase.closeForScope(activeScope)
                                if (activeScope.isSampleSandbox) {
                                    sampleSandboxActive = false
                                } else {
                                    val cm = CredentialManager.create(context)
                                    AuthManager.signOut(cm, scope) {
                                        currentUser = null
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteNoteScopedApp(
    accountScope: AccountScope,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val vm: SiteNoteViewModel = viewModel(
        key = accountScope.partitionKey,
        factory = viewModelFactory {
            initializer { SiteNoteViewModel.create(context, accountScope) }
        }
    )

    val projects by vm.projects.collectAsState()
    val reports by vm.reports.collectAsState()
    val pendingJobs by vm.pendingJobs.collectAsState()
    val templates by vm.templates.collectAsState()
    val openProjectItems by vm.openProjectItems.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val activeBundle by vm.activeBundle.collectAsState()
    val autosaveLabel by vm.autosaveLabel.collectAsState()
    val aiState by vm.aiState.collectAsState()
    val pdfState by vm.pdfState.collectAsState()
    val storageBytes by vm.storageBytes.collectAsState()
    val snackMsg by vm.snackbarMessage.collectAsState()
    val undoItem by vm.undoItem.collectAsState()

    val strings = stringsFor(prefs.uiLanguage)
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var editingProject by remember { mutableStateOf<Pair<Boolean, ProjectEntity?>>(false to null) }
    var showOfficeProfileDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }

    // Camera & Photo Picker wiring
    var pendingPhotoTargetItemId by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        val bundle = activeBundle
        if (ok && uri != null && bundle != null) {
            val targetId = pendingPhotoTargetItemId
            if (targetId != null) {
                vm.addPhotoToItem(bundle.report.id, targetId, uri)
            } else {
                vm.createPhotoFirstObservation(bundle.report.id, uri) { }
            }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val file = vm.repository.mediaStore.createCameraTempFile()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            vm.showMessage(if (strings.isAr) "تم رفض إذن الكاميرا — يمكنك اختيار صورة من المعرض." else "Camera permission denied — use gallery picker instead.")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val bundle = activeBundle
        if (uri != null && bundle != null) {
            val targetId = pendingPhotoTargetItemId
            if (targetId != null) {
                vm.addPhotoToItem(bundle.report.id, targetId, uri)
            } else {
                vm.createPhotoFirstObservation(bundle.report.id, uri) { }
            }
        }
    }

    val logoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importLogo(uri)
    }

    LaunchedEffect(snackMsg) {
        val msg = snackMsg ?: return@LaunchedEffect
        val actionLabel = if (undoItem != null) strings.undo else null
        val res = snackbarHostState.showSnackbar(msg, actionLabel = actionLabel, duration = SnackbarDuration.Short)
        if (res == SnackbarResult.ActionPerformed && undoItem != null) vm.performUndoDelete()
        vm.clearMessage()
    }

    // Handle sub-screens first
    when (val sub = subScreen) {
        SubScreen.ReportEditor -> {
            val bundle = activeBundle
            if (bundle != null) {
                ReportEditorScreen(
                    bundle = bundle,
                    templates = templates,
                    openProjectItems = openProjectItems,
                    autosaveLabel = autosaveLabel,
                    hasSignature = !prefs.profile.signatureLocalPath.isNullOrBlank(),
                    strings = strings,
                    onBack = { subScreen = SubScreen.None },
                    onUpdateHeader = vm::updateReportHeader,
                    onSwitchLanguageOfferTranslate = vm::translateReportDraft,
                    onAddManualItem = { type, title, trade, loc, body, action, resp, due, prio, st ->
                        vm.addManualItem(bundle.report.id, type, title, trade, loc, body, action, resp, due, prio, st)
                    },
                    onSaveItem = vm::saveItemEdit,
                    onDeleteItem = vm::deleteItemWithUndo,
                    onDuplicateItem = vm::duplicateItem,
                    onMoveItem = { f, t -> vm.moveItem(bundle.report.id, f, t) },
                    onSplitItem = vm::splitMomItem,
                    onMergeWithNext = vm::mergeMomWithNext,
                    onAddFromTemplate = { tpl -> vm.addItemFromTemplate(bundle.report.id, tpl) },
                    onRequestOpenItems = vm::loadOpenItemsForActiveReport,
                    onLinkOpenItem = { prior -> vm.linkOpenItemIntoReport(bundle.report.id, prior) },
                    onAddAttendee = { n, c, r -> vm.addAttendee(bundle.report.id, n, c, r) },
                    onDeleteAttendee = vm::deleteAttendee,
                    onLaunchCameraForReport = { itemId ->
                        pendingPhotoTargetItemId = itemId
                        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (ok) {
                            val file = vm.repository.mediaStore.createCameraTempFile()
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        } else {
                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onLaunchPickerForReport = { itemId ->
                        pendingPhotoTargetItemId = itemId
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onOpenPhotoAnnotation = { media -> subScreen = SubScreen.PhotoAnnotate(media) },
                    onOpenVoiceWorkbench = { vm.resetAiState(); subScreen = SubScreen.VoiceAi },
                    onPreviewPdf = { subScreen = SubScreen.PdfPreview },
                    onIssueReport = { sig -> vm.issueCurrentReport(sig) { } },
                    onCreateRevision = { vm.createRevision(bundle.report.id) { } }
                )
            } else {
                subScreen = SubScreen.None
            }
        }
        SubScreen.VoiceAi -> {
            val bundle = activeBundle
            if (bundle != null) {
                val outLang = OutputLanguage.entries.firstOrNull { it.name == bundle.report.outputLanguage } ?: OutputLanguage.EN
                VoiceAiScreen(
                    docType = DocType.valueOf(bundle.report.docType),
                    outputLanguage = outLang,
                    defaultDictationLanguage = prefs.defaultDictationLanguage,
                    consentAccepted = prefs.aiAudioConsentAccepted,
                    audioDir = vm.repository.mediaStore.audioDir(accountScope),
                    aiState = aiState,
                    strings = strings,
                    onAcceptConsent = vm::acceptAiAudioConsent,
                    onTranscribeAudio = vm::transcribeAudioFile,
                    onRewriteSource = vm::rewriteCorrectedSource,
                    onAcceptStructuredItem = { raw, corr, aiItem ->
                        vm.acceptStructuredAiItem(bundle.report.id, raw, corr, aiItem, outLang)
                        vm.showMessage(if (strings.isAr) "أُضيف البند للتقرير" else "Item added to report")
                    },
                    onResetAiState = vm::resetAiState,
                    onBack = { subScreen = SubScreen.ReportEditor }
                )
            } else subScreen = SubScreen.None
        }
        is SubScreen.PhotoAnnotate -> {
            PhotoAnnotationScreen(
                media = sub.media,
                strings = strings,
                onBack = { subScreen = SubScreen.ReportEditor },
                onSave = { anns, cropRect, cEn, cAr, isBefore ->
                    vm.savePhotoAnnotations(sub.media.id, anns, cropRect, cEn, cAr, isBefore) {
                        subScreen = SubScreen.ReportEditor
                    }
                },
                onDelete = {
                    vm.deleteMedia(sub.media)
                    subScreen = SubScreen.ReportEditor
                }
            )
        }
        SubScreen.PdfPreview -> {
            val bundle = activeBundle
            if (bundle != null) {
                PdfPreviewScreen(
                    bundle = bundle,
                    pdfState = pdfState,
                    currentPreset = prefs.pdfQualityPreset,
                    strings = strings,
                    onGeneratePreset = { preset -> vm.generatePdfPreview(bundle.report.id, preset) },
                    onCopiedMessage = {
                        vm.showMessage(if (strings.isAr) "تم نسخ الرسالة" else "Message copied")
                    },
                    onBack = { subScreen = SubScreen.ReportEditor }
                )
            } else subScreen = SubScreen.None
        }
        SubScreen.None -> {
            // Adaptive 4-destination shell: NavigationBar on Compact/Medium, NavigationRail on Expanded tablets
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 700.dp

                val navItems = listOf(
                    Triple(MainTab.HOME, strings.home, Icons.Filled.Home to Icons.Outlined.Home),
                    Triple(MainTab.PROJECTS, strings.projects, Icons.Filled.Business to Icons.Outlined.Business),
                    Triple(MainTab.REPORTS, strings.reports, Icons.Filled.Description to Icons.Outlined.Description),
                    Triple(MainTab.SETTINGS, strings.settings, Icons.Filled.Settings to Icons.Outlined.Settings)
                )

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar {
                                navItems.forEach { (tab, label, icons) ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(if (currentTab == tab) icons.first else icons.second, contentDescription = label) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        if (useRail) {
                            NavigationRail {
                                navItems.forEach { (tab, label, icons) ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(if (currentTab == tab) icons.first else icons.second, contentDescription = label) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            when (currentTab) {
                                MainTab.HOME -> HomeScreen(
                                    projects = projects,
                                    reports = reports,
                                    activeProjectId = prefs.activeProjectId,
                                    isSampleSandbox = accountScope.isSampleSandbox,
                                    strings = strings,
                                    onSelectProject = vm::selectActiveProject,
                                    onCreateProjectClick = { editingProject = true to null },
                                    onStartReport = { projId, docType ->
                                        vm.createAndOpenReport(projId, docType) {
                                            subScreen = SubScreen.ReportEditor
                                        }
                                    },
                                    onOpenReport = { id ->
                                        vm.openReport(id)
                                        subScreen = SubScreen.ReportEditor
                                    }
                                )
                                MainTab.PROJECTS -> ProjectsScreen(
                                    projects = projects,
                                    activeProjectId = prefs.activeProjectId,
                                    strings = strings,
                                    onSelectActive = {
                                        vm.selectActiveProject(it)
                                        currentTab = MainTab.HOME
                                    },
                                    onCreateProject = { editingProject = true to null },
                                    onEditProject = { p -> editingProject = true to p },
                                    onToggleArchive = vm::setProjectArchived
                                )
                                MainTab.REPORTS -> ReportsScreen(
                                    reports = reports,
                                    projects = projects,
                                    strings = strings,
                                    onOpenReport = { id -> vm.openReport(id); subScreen = SubScreen.ReportEditor },
                                    onPreviewPdf = { id -> vm.openReport(id); subScreen = SubScreen.PdfPreview },
                                    onDuplicate = { id -> vm.duplicateReport(id) { subScreen = SubScreen.ReportEditor } },
                                    onCreateRevision = { id -> vm.createRevision(id) { subScreen = SubScreen.ReportEditor } },
                                    onDeleteDraft = vm::deleteReport
                                )
                                MainTab.SETTINGS -> SettingsScreen(
                                    prefs = prefs,
                                    isSampleSandbox = accountScope.isSampleSandbox,
                                    userEmail = (accountScope as? AccountScope.AuthenticatedUser)?.email,
                                    pendingJobs = pendingJobs,
                                    storageBytes = storageBytes,
                                    strings = strings,
                                    onEditOfficeProfile = { showOfficeProfileDialog = true },
                                    onSetUiLanguage = vm::setUiLanguage,
                                    onSetDefaultOutputLanguage = vm::setDefaultOutputLanguage,
                                    onSetDictationLanguage = vm::setDefaultDictationLanguage,
                                    onSetThemeMode = vm::setThemeMode,
                                    onRetrySync = vm::retryPendingJobs,
                                    onDeleteLocalData = vm::deleteAllLocalData,
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Floating snackbar overlay for sub-screens (main shell has Scaffold snackbarHost)
    if (subScreen != SubScreen.None) {
        Box(modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 76.dp, start = 16.dp, end = 16.dp)) {
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }

    if (editingProject.first) {
        ProjectEditorDialog(
            initial = editingProject.second,
            strings = strings,
            onSave = { code, name, loc, plot, owner, contractor, consultant, eng, desc ->
                vm.saveProject(editingProject.second, code, name, loc, plot, owner, contractor, consultant, eng, desc)
                editingProject = false to null
            },
            onDismiss = { editingProject = false to null }
        )
    }

    if (showOfficeProfileDialog) {
        OfficeProfileDialog(
            initial = prefs.profile,
            strings = strings,
            onPickLogo = { logoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onOpenSignature = { showSignatureDialog = true },
            onSave = { p -> vm.saveOfficeProfile(p); showOfficeProfileDialog = false },
            onDismiss = { showOfficeProfileDialog = false }
        )
    }

    if (showSignatureDialog) {
        SignaturePadDialog(
            strings = strings,
            onSaveBitmap = { bmp -> vm.saveSignature(bmp); showSignatureDialog = false },
            onDismiss = { showSignatureDialog = false }
        )
    }
}
