package com.smartnotebook.student.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.smartnotebook.student.data.local.entity.PageEntity
import com.smartnotebook.student.data.repository.NotebookBackupPayload
import com.smartnotebook.student.ui.canvas.ImageAnnotation
import com.smartnotebook.student.ui.canvas.InkStroke
import com.smartnotebook.student.ui.canvas.PenTool
import com.smartnotebook.student.ui.canvas.TextAnnotation
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// أداة تصدير الدفاتر إلى PDF / PNG والنسخ الاحتياطي بصيغة ZIP
object PdfAndBackupExporter {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun exportNotebookToPdf(
        context: Context,
        notebookName: String,
        pages: List<PageEntity>,
        pageWidth: Int = 1240,
        pageHeight: Int = 1754
    ): File {
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = notebookName.replace(Regex("[^\\p{L}\\p{N}_-]"), "_")
        val outFile = File(outDir, "${safeName}.pdf")
        val document = PdfDocument()

        pages.forEachIndexed { index, page ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
            val pdfPage = document.startPage(pageInfo)
            renderPageOntoCanvas(pdfPage.canvas, page, pageWidth, pageHeight)
            document.finishPage(pdfPage)
        }

        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }

    fun exportPageToPng(
        context: Context,
        notebookName: String,
        page: PageEntity,
        width: Int = 1600,
        height: Int = 2260
    ): File {
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = notebookName.replace(Regex("[^\\p{L}\\p{N}_-]"), "_")
        val outFile = File(outDir, "${safeName}_p${page.pageNumber}.png")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        renderPageOntoCanvas(canvas, page, width, height)
        FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return outFile
    }

    private fun renderPageOntoCanvas(canvas: Canvas, page: PageEntity, width: Int, height: Int) {
        canvas.drawColor(page.backgroundColor.toInt())

        val images = runCatching { json.decodeFromString<List<ImageAnnotation>>(page.imageData) }.getOrDefault(emptyList())
        val strokes = runCatching { json.decodeFromString<List<InkStroke>>(page.canvasData) }.getOrDefault(emptyList())
        val texts = runCatching { json.decodeFromString<List<TextAnnotation>>(page.textData) }.getOrDefault(emptyList())

        images.forEach { img ->
            val filePath = if (img.uri.startsWith("file://")) img.uri.removePrefix("file://") else img.uri
            val bmp = runCatching { BitmapFactory.decodeFile(filePath) }.getOrNull()
            if (bmp != null) {
                val dest = RectF(img.x, img.y, img.x + img.width * 2f, img.y + img.height * 2f)
                canvas.drawBitmap(bmp, null, dest, null)
                bmp.recycle()
            }
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        strokes.forEach { stroke ->
            paint.color = stroke.color.toInt()
            paint.alpha = if (stroke.tool == PenTool.HIGHLIGHTER) 85 else 255
            paint.strokeWidth = if (stroke.tool == PenTool.HIGHLIGHTER) stroke.baseWidth * 3.5f else stroke.baseWidth
            val path = Path()
            if (stroke.points.isNotEmpty()) {
                val first = stroke.points.first()
                path.moveTo(first.x + stroke.offsetX, first.y + stroke.offsetY)
                stroke.points.drop(1).forEach { pt ->
                    path.lineTo(pt.x + stroke.offsetX, pt.y + stroke.offsetY)
                }
                canvas.drawPath(path, paint)
            }
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        texts.forEach { item ->
            textPaint.color = item.color.toInt()
            textPaint.textSize = item.fontSize * 1.4f
            textPaint.isFakeBoldText = item.isBold
            canvas.drawText(item.text, item.x, item.y + item.fontSize, textPaint)
        }
    }

    // تصدير نسخة احتياطية كاملة بصيغة ZIP
    fun writeBackupZip(context: Context, payload: NotebookBackupPayload, targetUri: Uri? = null): File {
        val outDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val zipFile = File(outDir, "SmartNotebook_Backup_${System.currentTimeMillis()}.zip")
        val jsonBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)

        val stream = if (targetUri != null) {
            context.contentResolver.openOutputStream(targetUri) ?: FileOutputStream(zipFile)
        } else {
            FileOutputStream(zipFile)
        }

        ZipOutputStream(stream).use { zos ->
            zos.putNextEntry(ZipEntry("notebook_data.json"))
            zos.write(jsonBytes)
            zos.closeEntry()
        }
        return zipFile
    }

    // استعادة النسخة الاحتياطية من ملف ZIP
    fun readBackupZip(context: Context, sourceUri: Uri): NotebookBackupPayload? {
        return context.contentResolver.openInputStream(sourceUri)?.use { input ->
            ZipInputStream(input).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "notebook_data.json") {
                        val text = zis.readBytes().toString(Charsets.UTF_8)
                        return json.decodeFromString<NotebookBackupPayload>(text)
                    }
                    entry = zis.nextEntry
                }
                null
            }
        }
    }
}

// عامل مجدول لإرسال إشعارات تذكير الملاحظات السريعة
class NoteReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString("title") ?: "تذكير مراجعة"
        val body = inputData.getString("body") ?: "لديك ملاحظة دراسية مجدولة"

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "study_reminders"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "تذكيرات الدراسة", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
        return Result.success()
    }

    companion object {
        fun schedule(context: Context, title: String, body: String, delayMinutes: Long) {
            val req = OneTimeWorkRequestBuilder<NoteReminderWorker>()
                .setInitialDelay(delayMinutes.coerceAtLeast(1), TimeUnit.MINUTES)
                .setInputData(workDataOf("title" to title, "body" to body))
                .build()
            WorkManager.getInstance(context).enqueue(req)
        }
    }
}
