package com.example.ui.screens

import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MediaEntity
import com.example.data.PhotoAnnotation
import com.example.data.PrivateMediaStore
import com.example.ui.i18n.AppStrings
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoAnnotationScreen(
    media: MediaEntity,
    strings: AppStrings,
    onBack: () -> Unit,
    onSave: (List<PhotoAnnotation>, RectF?, String, String, Boolean) -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)

    val bitmap = remember(media.originalLocalPath) {
        runCatching { BitmapFactory.decodeFile(File(media.originalLocalPath).absolutePath) }.getOrNull()
    }
    val initialList = remember(media.annotationsJson) { PrivateMediaStore.decodeAnnotations(media.annotationsJson) }
    val annotations = remember { mutableStateListOf<PhotoAnnotation>().apply { addAll(initialList) } }
    val redoStack = remember { mutableStateListOf<PhotoAnnotation>() }

    var tool by remember { mutableStateOf("ARROW") }
    var colorHex by remember { mutableStateOf(0xFFD32F2FL) }
    var draftStart by remember { mutableStateOf<Offset?>(null) }
    var draftEnd by remember { mutableStateOf<Offset?>(null) }
    var showTextPrompt by remember { mutableStateOf<Offset?>(null) }
    var cropTight by remember { mutableStateOf(false) }
    var captionEn by remember { mutableStateOf(media.captionEn) }
    var captionAr by remember { mutableStateOf(media.captionAr) }
    var isBefore by remember { mutableStateOf(media.beforePhotoFlag) }

    val colors = listOf(0xFFD32F2FL, 0xFF0E7C7BL, 0xFFD97706L, 0xFFFFFFFFL)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, strings.close) }
                },
                title = { Text(if (strings.isAr) "توضيح الصورة" else "Annotate photo") },
                actions = {
                    IconButton(onClick = {
                        if (annotations.isNotEmpty()) {
                            redoStack.add(annotations.removeAt(annotations.lastIndex))
                        }
                    }, enabled = annotations.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, "Undo")
                    }
                    IconButton(onClick = {
                        if (redoStack.isNotEmpty()) {
                            annotations.add(redoStack.removeAt(redoStack.lastIndex))
                        }
                    }, enabled = redoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, "Redo")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, strings.delete, tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (bitmap != null) {
                val aspect = (bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)).coerceIn(0.6f, 2f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspect)
                        .background(Color.Black)
                        .pointerInput(tool, colorHex) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val nx = (pos.x / size.width).coerceIn(0f, 1f)
                                    val ny = (pos.y / size.height).coerceIn(0f, 1f)
                                    if (tool == "TEXT") {
                                        showTextPrompt = Offset(nx, ny)
                                    } else {
                                        draftStart = Offset(nx, ny)
                                        draftEnd = Offset(nx, ny)
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                    draftEnd = Offset(nx, ny)
                                },
                                onDragEnd = {
                                    val s = draftStart
                                    val e = draftEnd
                                    if (s != null && e != null && tool != "TEXT") {
                                        annotations.add(
                                            PhotoAnnotation(type = tool, colorHex = colorHex, x1 = s.x, y1 = s.y, x2 = e.x, y2 = e.y)
                                        )
                                        redoStack.clear()
                                    }
                                    draftStart = null
                                    draftEnd = null
                                }
                            )
                        }
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Photo to annotate",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val all = if (draftStart != null && draftEnd != null) {
                            annotations + PhotoAnnotation(
                                type = tool, colorHex = colorHex,
                                x1 = draftStart!!.x, y1 = draftStart!!.y,
                                x2 = draftEnd!!.x, y2 = draftEnd!!.y
                            )
                        } else annotations
                        all.forEach { ann ->
                            val c = Color(ann.colorHex.toInt())
                            val x1 = ann.x1 * size.width
                            val y1 = ann.y1 * size.height
                            val x2 = ann.x2 * size.width
                            val y2 = ann.y2 * size.height
                            when (ann.type) {
                                "ARROW" -> {
                                    drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = 6f)
                                    val angle = Math.atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                                    val len = 24f
                                    drawLine(c, Offset(x2, y2), Offset((x2 - len * Math.cos(angle - 0.5)).toFloat(), (y2 - len * Math.sin(angle - 0.5)).toFloat()), 6f)
                                    drawLine(c, Offset(x2, y2), Offset((x2 - len * Math.cos(angle + 0.5)).toFloat(), (y2 - len * Math.sin(angle + 0.5)).toFloat()), 6f)
                                }
                                "RECT" -> drawRect(c, topLeft = Offset(minOf(x1, x2), minOf(y1, y2)), size = Size(kotlin.math.abs(x2 - x1), kotlin.math.abs(y2 - y1)), style = Stroke(width = 6f))
                                "CIRCLE" -> drawOval(c, topLeft = Offset(minOf(x1, x2), minOf(y1, y2)), size = Size(kotlin.math.abs(x2 - x1), kotlin.math.abs(y2 - y1)), style = Stroke(width = 6f))
                                "TEXT" -> {
                                    drawCircle(c, radius = 8f, center = Offset(x1, y1))
                                    if (ann.label.isNotBlank()) {
                                        drawIntoCanvas { canvas ->
                                            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                                color = ann.colorHex.toInt()
                                                textSize = 36f
                                                typeface = android.graphics.Typeface.DEFAULT_BOLD
                                                setShadowLayer(4f, 0f, 2f, android.graphics.Color.BLACK)
                                            }
                                            canvas.nativeCanvas.drawText(ann.label, x1 + 14f, y1 + 12f, paint)
                                        }
                                    }
                                }
                            }
                        }
                        if (cropTight) {
                            drawRect(
                                Color.White.copy(alpha = 0.9f),
                                topLeft = Offset(size.width * 0.1f, size.height * 0.1f),
                                size = Size(size.width * 0.8f, size.height * 0.8f),
                                style = Stroke(width = 4f)
                            )
                        }
                    }
                }
            }

            // Tools
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tool == "ARROW", onClick = { tool = "ARROW" }, label = { Text("Arrow") }, leadingIcon = { Icon(Icons.Outlined.ArrowOutward, null, Modifier.size(16.dp)) }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = tool == "CIRCLE", onClick = { tool = "CIRCLE" }, label = { Text("Circle") }, leadingIcon = { Icon(Icons.Outlined.Circle, null, Modifier.size(16.dp)) }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = tool == "RECT", onClick = { tool = "RECT" }, label = { Text("Box") }, leadingIcon = { Icon(Icons.Outlined.CropSquare, null, Modifier.size(16.dp)) }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = tool == "TEXT", onClick = { tool = "TEXT" }, label = { Text("Label") }, leadingIcon = { Icon(Icons.Outlined.TextFields, null, Modifier.size(16.dp)) }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = cropTight, onClick = { cropTight = !cropTight }, label = { Text(if (strings.isAr) "قص 80%" else "Crop 80%") }, leadingIcon = { Icon(Icons.Outlined.Crop, null, Modifier.size(16.dp)) }, modifier = Modifier.heightIn(min = 48.dp))
            }

            // Colors
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                colors.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { colorHex = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(hex.toInt()))
                                .border(if (colorHex == hex) 3.dp else 1.dp, MaterialTheme.colorScheme.secondary, CircleShape)
                        )
                    }
                }
            }

            OutlinedTextField(value = captionEn, onValueChange = { captionEn = it }, label = { Text("Caption (EN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = captionAr, onValueChange = { captionAr = it }, label = { Text("وصف الصورة (AR)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { isBefore = !isBefore }) {
                Checkbox(checked = isBefore, onCheckedChange = { isBefore = it })
                Text(if (strings.isAr) "صورة قبل المعالجة (Before)" else "Mark as Before photo")
            }

            Text(
                if (strings.isAr) "الأصل محفوظ بدون تعديل — العلامات تُحفظ على نسخة منفصلة خالية من بيانات الموقع."
                else "Original photo stays untouched. Annotations render onto a separate GPS-stripped copy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = {
                    val cropRect = if (cropTight) RectF(0.1f, 0.1f, 0.9f, 0.9f) else null
                    onSave(annotations.toList(), cropRect, captionEn.trim(), captionAr.trim(), isBefore)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_annotation_button")
            ) {
                Text(strings.save)
            }
        }
    }

    showTextPrompt?.let { pos ->
        var label by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTextPrompt = null },
            title = { Text(if (strings.isAr) "إضافة نص على الصورة" else "Add label") },
            text = { OutlinedTextField(value = label, onValueChange = { label = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = {
                    if (label.isNotBlank()) {
                        annotations.add(PhotoAnnotation(type = "TEXT", colorHex = colorHex, x1 = pos.x, y1 = pos.y, label = label.trim()))
                        redoStack.clear()
                    }
                    showTextPrompt = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showTextPrompt = null }) { Text(strings.cancel) } }
        )
    }
}
