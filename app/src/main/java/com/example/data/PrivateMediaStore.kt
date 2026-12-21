package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.annotation.DrawableRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class PrivateMediaStore(private val context: Context) {

    private fun rootDir(scope: AccountScope): File =
        File(context.filesDir, "sitenote/${scope.partitionKey}").apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }

    fun mediaDir(scope: AccountScope): File =
        File(rootDir(scope), "media").apply { if (!exists()) mkdirs() }

    fun audioDir(scope: AccountScope): File =
        File(rootDir(scope), "audio").apply { if (!exists()) mkdirs() }

    fun pdfDir(scope: AccountScope): File =
        File(rootDir(scope), "pdfs").apply { if (!exists()) mkdirs() }

    fun profileDir(scope: AccountScope): File =
        File(rootDir(scope), "profile").apply { if (!exists()) mkdirs() }

    fun sharePdfDir(): File =
        File(context.filesDir, "sitenote_share").apply { if (!exists()) mkdirs() }

    fun createCameraTempFile(): File {
        val dir = File(context.cacheDir, "camera_temp").apply { if (!exists()) mkdirs() }
        return File(dir, "capture_${UUID.randomUUID()}.jpg")
    }

    suspend fun copyDrawableToMedia(
        scope: AccountScope,
        @DrawableRes resId: Int,
        filePrefix: String
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val origFile = File(mediaDir(scope), "${filePrefix}.jpg")
        val thumbFile = File(mediaDir(scope), "${filePrefix}_thumb.jpg")
        if (!origFile.exists()) {
            val bmp = BitmapFactory.decodeResource(context.resources, resId)
            FileOutputStream(origFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            val thumb = scaleBitmapMax(bmp, 420)
            FileOutputStream(thumbFile).use { out ->
                thumb.compress(Bitmap.CompressFormat.JPEG, 80, out)
            }
            if (thumb !== bmp) thumb.recycle()
            bmp.recycle()
        }
        origFile.absolutePath to thumbFile.absolutePath
    }

    suspend fun importUri(
        scope: AccountScope,
        uri: Uri,
        prefix: String = "photo"
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val id = "${prefix}_${UUID.randomUUID()}"
        val tempFile = File(mediaDir(scope), "${id}_raw.tmp")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Unable to read selected image.")

        val decoded = decodeOrientedBitmap(tempFile, maxDim = 2048)
        tempFile.delete()
        // Re-encoding JPEG strips all GPS / EXIF location metadata cleanly
        val origFile = File(mediaDir(scope), "${id}.jpg")
        val thumbFile = File(mediaDir(scope), "${id}_thumb.jpg")
        FileOutputStream(origFile).use { out ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        val thumb = scaleBitmapMax(decoded, 420)
        FileOutputStream(thumbFile).use { out ->
            thumb.compress(Bitmap.CompressFormat.JPEG, 80, out)
        }
        if (thumb !== decoded) thumb.recycle()
        decoded.recycle()
        origFile.absolutePath to thumbFile.absolutePath
    }

    suspend fun importLogoOrSignature(
        scope: AccountScope,
        uri: Uri,
        name: String
    ): String = withContext(Dispatchers.IO) {
        val temp = File(profileDir(scope), "${name}_tmp")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(temp).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to read image.")
        val bmp = decodeOrientedBitmap(temp, maxDim = 800)
        temp.delete()
        val outFile = File(profileDir(scope), "${name}.png")
        FileOutputStream(outFile).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
        bmp.recycle()
        outFile.absolutePath
    }

    suspend fun saveSignatureBitmap(scope: AccountScope, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val outFile = File(profileDir(scope), "engineer_signature.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            outFile.absolutePath
        }

    suspend fun renderAnnotatedCopy(
        scope: AccountScope,
        originalPath: String,
        annotations: List<PhotoAnnotation>,
        cropRectNormalized: RectF? = null
    ): String = withContext(Dispatchers.IO) {
        val source = BitmapFactory.decodeFile(originalPath)
            ?: throw IllegalStateException("Original image missing on device.")
        val cropped = if (cropRectNormalized != null &&
            cropRectNormalized.width() in 0.1f..0.999f &&
            cropRectNormalized.height() in 0.1f..0.999f
        ) {
            val left = (cropRectNormalized.left * source.width).toInt().coerceIn(0, source.width - 1)
            val top = (cropRectNormalized.top * source.height).toInt().coerceIn(0, source.height - 1)
            val w = (cropRectNormalized.width() * source.width).toInt().coerceIn(1, source.width - left)
            val h = (cropRectNormalized.height() * source.height).toInt().coerceIn(1, source.height - top)
            Bitmap.createBitmap(source, left, top, w, h)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val mutable = if (cropped.isMutable) cropped else cropped.copy(Bitmap.Config.ARGB_8888, true)
        if (cropped !== mutable) cropped.recycle()
        if (source !== mutable) source.recycle()

        val canvas = Canvas(mutable)
        val strokeW = (mutable.width.coerceAtLeast(mutable.height) / 140f).coerceAtLeast(4f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = strokeW
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (mutable.width / 26f).coerceAtLeast(24f)
            isFakeBoldText = true
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCC102338.toInt()
            style = Paint.Style.FILL
        }

        annotations.forEach { ann ->
            paint.color = ann.colorHex.toInt()
            val x1 = ann.x1 * mutable.width
            val y1 = ann.y1 * mutable.height
            val x2 = ann.x2 * mutable.width
            val y2 = ann.y2 * mutable.height
            when (ann.type) {
                "ARROW" -> drawArrow(canvas, x1, y1, x2, y2, paint)
                "RECT" -> canvas.drawRect(
                    minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2), paint
                )
                "CIRCLE" -> canvas.drawOval(
                    RectF(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2)), paint
                )
                "TEXT" -> {
                    val label = ann.label.trim()
                    if (label.isNotEmpty()) {
                        val tw = textPaint.measureText(label)
                        val pad = strokeW * 1.6f
                        val rect = RectF(x1 - pad, y1 - textPaint.textSize - pad, x1 + tw + pad, y1 + pad)
                        canvas.drawRoundRect(rect, pad, pad, bgPaint)
                        textPaint.color = 0xFFFFFFFF.toInt()
                        canvas.drawText(label, x1, y1 - pad * 0.25f, textPaint)
                    }
                }
            }
        }

        val outFile = File(mediaDir(scope), "annotated_${UUID.randomUUID()}.jpg")
        FileOutputStream(outFile).use { out ->
            mutable.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        mutable.recycle()
        outFile.absolutePath
    }

    private fun drawArrow(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, paint: Paint) {
        canvas.drawLine(x1, y1, x2, y2, paint)
        val angle = Math.atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
        val headLen = paint.strokeWidth * 4.5f
        val x3 = (x2 - headLen * Math.cos(angle - Math.PI / 6)).toFloat()
        val y3 = (y2 - headLen * Math.sin(angle - Math.PI / 6)).toFloat()
        val x4 = (x2 - headLen * Math.cos(angle + Math.PI / 6)).toFloat()
        val y4 = (y2 - headLen * Math.sin(angle + Math.PI / 6)).toFloat()
        canvas.drawLine(x2, y2, x3, y3, paint)
        canvas.drawLine(x2, y2, x4, y4, paint)
    }

    fun decodeOrientedBitmap(file: File, maxDim: Int = 2048): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = BitmapFactory.decodeFile(file.absolutePath, opts)
            ?: throw IllegalStateException("Corrupt image file.")
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        }
        val rotated = if (!matrix.isIdentity) {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                if (it !== raw) raw.recycle()
            }
        } else raw
        val scaled = scaleBitmapMax(rotated, maxDim)
        if (scaled !== rotated) rotated.recycle()
        return scaled
    }

    private fun scaleBitmapMax(bmp: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bmp.width, bmp.height)
        if (maxSide <= maxDim) return bmp
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, w, h, true)
    }

    fun deleteFileSafely(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
            .onFailure { Log.w("PrivateMediaStore", "Failed deleting $path", it) }
    }

    fun storageUsageBytes(scope: AccountScope): Long {
        val root = File(context.filesDir, "sitenote/${scope.partitionKey}")
        if (!root.exists()) return 0L
        return root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearScopeMedia(scope: AccountScope) {
        val root = File(context.filesDir, "sitenote/${scope.partitionKey}")
        if (root.exists()) root.deleteRecursively()
    }

    companion object {
        fun encodeAnnotations(list: List<PhotoAnnotation>): String {
            val arr = JSONArray()
            list.forEach { a ->
                arr.put(JSONObject().apply {
                    put("id", a.id)
                    put("type", a.type)
                    put("colorHex", a.colorHex)
                    put("x1", a.x1.toDouble())
                    put("y1", a.y1.toDouble())
                    put("x2", a.x2.toDouble())
                    put("y2", a.y2.toDouble())
                    put("label", a.label)
                })
            }
            return arr.toString()
        }

        fun decodeAnnotations(json: String): List<PhotoAnnotation> {
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    PhotoAnnotation(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        type = o.optString("type", "ARROW"),
                        colorHex = o.optLong("colorHex", 0xFFD32F2F),
                        x1 = o.optDouble("x1", 0.2).toFloat(),
                        y1 = o.optDouble("y1", 0.2).toFloat(),
                        x2 = o.optDouble("x2", 0.6).toFloat(),
                        y2 = o.optDouble("y2", 0.6).toFloat(),
                        label = o.optString("label", "")
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}
