package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OutputLanguage
import com.example.data.PdfQualityPreset
import com.example.data.ReportBundle
import com.example.pdf.SiteNotePdfEngine
import com.example.ui.PdfUiState
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ltr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfPreviewScreen(
    bundle: ReportBundle,
    pdfState: PdfUiState,
    currentPreset: PdfQualityPreset,
    strings: AppStrings,
    onGeneratePreset: (PdfQualityPreset) -> Unit,
    onCopiedMessage: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var largeTextReadingMode by remember { mutableStateOf(false) }
    var editedMessage by remember { mutableStateOf("") }

    LaunchedEffect(bundle.report.id) {
        onGeneratePreset(currentPreset)
    }

    LaunchedEffect(pdfState) {
        if (pdfState is PdfUiState.Ready && editedMessage.isBlank()) {
            editedMessage = pdfState.shareMessage
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pdf_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, strings.close)
                    }
                },
                title = {
                    Column {
                        Text(if (strings.isAr) "معاينة ومشاركة PDF" else "PDF Preview & Share", style = MaterialTheme.typography.titleMedium)
                        Text(ltr(bundle.report.referenceCode), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { largeTextReadingMode = !largeTextReadingMode }) {
                        Icon(
                            if (largeTextReadingMode) Icons.Outlined.PictureAsPdf else Icons.Outlined.MenuBook,
                            contentDescription = "Toggle reading view",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Quality toggle & file size readout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = currentPreset == PdfQualityPreset.STANDARD,
                    onClick = { onGeneratePreset(PdfQualityPreset.STANDARD) },
                    label = { Text(if (strings.isAr) "قياسي" else "Standard") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = currentPreset == PdfQualityPreset.WHATSAPP_COMPACT,
                    onClick = { onGeneratePreset(PdfQualityPreset.WHATSAPP_COMPACT) },
                    label = { Text(if (strings.isAr) "واتساب أصغر" else "Compact") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                Spacer(Modifier.weight(1f))
                if (pdfState is PdfUiState.Ready) {
                    val kb = (pdfState.pdf.sizeBytes / 1024L).coerceAtLeast(1L)
                    Text(
                        "${pdfState.pdf.pageCount}p • ${kb} KB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (largeTextReadingMode) {
                val isAr = bundle.report.outputLanguage == OutputLanguage.AR.name
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    item {
                        Text(
                            if (isAr) bundle.report.summaryAr.ifBlank { bundle.report.summaryEn }
                            else bundle.report.summaryEn.ifBlank { bundle.report.summaryAr },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    itemsIndexed(bundle.items) { _, item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "${item.stableNumber}. " + (if (isAr) item.titleAr.ifBlank { item.titleEn } else item.titleEn.ifBlank { item.titleAr }),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                val body = if (isAr) item.bodyAr.ifBlank { item.bodyEn } else item.bodyEn.ifBlank { item.bodyAr }
                                if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodyLarge)
                                val act = if (isAr) item.actionAr.ifBlank { item.actionEn } else item.actionEn.ifBlank { item.actionAr }
                                if (act.isNotBlank()) Text(act, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)) {
                    when (pdfState) {
                        is PdfUiState.Idle, PdfUiState.Generating -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(if (strings.isAr) "جاري إنشاء ملف PDF..." else "Rendering A4 PDF...")
                            }
                        }
                        is PdfUiState.Error -> {
                            Text(
                                pdfState.message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.Center).padding(24.dp)
                            )
                        }
                        is PdfUiState.Ready -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Text(
                                        ltr(pdfState.pdf.fileName),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                itemsIndexed(pdfState.pages) { idx, bmp ->
                                    Surface(
                                        tonalElevation = 2.dp,
                                        shadowElevation = 3.dp,
                                        color = Color.White,
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "PDF page ${idx + 1}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // WhatsApp Share controls
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editedMessage,
                        onValueChange = { editedMessage = it },
                        label = { Text(if (strings.isAr) "رسالة واتساب (قابلة للتعديل)" else "WhatsApp message (editable)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(editedMessage))
                                onCopiedMessage()
                            },
                            enabled = editedMessage.isNotBlank(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("copy_share_message_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.copyMessage)
                        }
                        Button(
                            onClick = {
                                if (pdfState is PdfUiState.Ready) {
                                    SiteNotePdfEngine.launchShareSheet(context, pdfState.pdf.file, editedMessage)
                                }
                            },
                            enabled = pdfState is PdfUiState.Ready,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_pdf_button")
                        ) {
                            Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.sharePdf)
                        }
                    }
                }
            }
        }
    }
}
