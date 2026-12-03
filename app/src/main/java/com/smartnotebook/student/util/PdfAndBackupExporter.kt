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
        pageHeight: Int = 1754,
        sourcePaperWidth: Float? = null,
        sourcePaperHeight: Float? = null,
        sourceDensity: Float = 2f
    ): File {
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = notebookName.replace(Regex("[^\\p{L}\\p{N}_-]"), "_")
        val outFile = File(outDir, "${safeName}.pdf")
        val document = PdfDocument()

        pages.forEachIndexed { index, page ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
            val pdfPage = document.startPage(pageInfo)
            renderPageOntoCanvas(
                context = context,
                canvas = pdfPage.canvas,
                page = page,
                width = pageWidth,
                height = pageHeight,
                sourcePaperWidth = sourcePaperWidth,
                sourcePaperHeight = sourcePaperHeight,
                sourceDensity = sourceDensity
            )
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
        height: Int = 2260,
        sourcePaperWidth: Float? = null,
        sourcePaperHeight: Float? = null,
        sourceDensity: Float = 2f
    ): File {
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = notebookName.replace(Regex("[^\\p{L}\\p{N}_-]"), "_")
        val outFile = File(outDir, "${safeName}_p${page.pageNumber}.png")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        renderPageOntoCanvas(
            context = context,
            canvas = canvas,
            page = page,
            width = width,
            height = height,
            sourcePaperWidth = sourcePaperWidth,
            sourcePaperHeight = sourcePaperHeight,
            sourceDensity = sourceDensity
        )
        FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return outFile
    }

    private fun renderPageOntoCanvas(
        context: Context,
        canvas: Canvas,
        page: PageEntity,
        width: Int,
        height: Int,
        sourcePaperWidth: Float?,
        sourcePaperHeight: Float?,
        sourceDensity: Float
    ) {
        val density = sourceDensity.coerceIn(1f, 4f)
        // خلفية هامشية فاتحة خارج الورقة لتظهر حدود الورقة بوضوح عند المشاركة
        canvas.drawColor(Color.parseColor("#E2E8F0"))

        val margin = (width * 0.022f).coerceAtLeast(22f)
        val sheetRect = RectF(margin, margin, width - margin, height - margin)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(38, 15, 23, 42)
        }
        canvas.drawRoundRect(
            RectF(sheetRect.left + 4f, sheetRect.top + 6f, sheetRect.right + 4f, sheetRect.bottom + 6f),
            12f,
            12f,
            shadowPaint
        )

        val paperFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = page.backgroundColor.toInt()
        }
        canvas.drawRoundRect(sheetRect, 12f, 12f, paperFillPaint)

        val images = runCatching { json.decodeFromString<List<ImageAnnotation>>(page.imageData) }.getOrDefault(emptyList())
        val strokes = runCatching { json.decodeFromString<List<InkStroke>>(page.canvasData) }.getOrDefault(emptyList())
        val texts = runCatching { json.decodeFromString<List<TextAnnotation>>(page.textData) }.getOrDefault(emptyList())

        var contentMaxX = 0f
        var contentMaxY = 0f
        strokes.forEach { s ->
            val pad = (s.baseWidth * 2f).coerceAtLeast(16f)
            s.points.forEach { p ->
                contentMaxX = maxOf(contentMaxX, p.x + s.offsetX + pad)
                contentMaxY = maxOf(contentMaxY, p.y + s.offsetY + pad)
            }
        }
        images.forEach { img ->
            contentMaxX = maxOf(contentMaxX, img.x + img.width * density + 16f)
            contentMaxY = maxOf(contentMaxY, img.y + img.height * density + 16f)
        }
        texts.forEach { t ->
            contentMaxX = maxOf(contentMaxX, t.x + t.boxWidth * density + 16f)
            contentMaxY = maxOf(contentMaxY, t.y + t.fontSize * density * 3f + 16f)
        }

        val basePaperW = (sourcePaperWidth ?: maxOf(1240f, contentMaxX)).coerceAtLeast(500f)
        val basePaperH = (sourcePaperHeight ?: (basePaperW * 1.28f)).coerceAtLeast(700f)
        val srcW = maxOf(basePaperW, contentMaxX + 24f)
        val srcH = maxOf(basePaperH, srcW * 1.28f, contentMaxY + 24f)

        val sheetW = sheetRect.width()
        val sheetH = sheetRect.height()
        val scale = minOf(sheetW / srcW, sheetH / srcH)
        val virtualW = sheetW / scale
        val virtualH = sheetH / scale

        val saveCount = canvas.save()
        val clipPath = Path().apply { addRoundRect(sheetRect, 12f, 12f, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        canvas.translate(sheetRect.left, sheetRect.top)
        canvas.scale(scale, scale)

        // 1. رسم قالب الورقة بوضوح على كامل مساحة الورقة
        drawExportTemplate(canvas, page.templateType, virtualW, virtualH)

        // 2. رسم الصور المضافة
        images.forEach { img ->
            val bmp = runCatching {
                if (img.uri.startsWith("content://")) {
                    context.contentResolver.openInputStream(Uri.parse(img.uri))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                } else {
                    val filePath = if (img.uri.startsWith("file://")) img.uri.removePrefix("file://") else img.uri
                    BitmapFactory.decodeFile(filePath)
                }
            }.getOrNull()
            if (bmp != null) {
                val dest = RectF(img.x, img.y, img.x + img.width * density, img.y + img.height * density)
                canvas.drawBitmap(bmp, null, dest, null)
                bmp.recycle()
            }
        }

        // 3. رسم الخطوط والأشكال بنفس المسارات المستمرة والأشكال الهندسية
        val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            val dx = stroke.offsetX
            val dy = stroke.offsetY
            val first = stroke.points.first()
            val last = stroke.points.last()
            val colorInt = stroke.color.toInt()

            when (stroke.tool) {
                PenTool.LINE -> {
                    shapePaint.color = colorInt
                    shapePaint.alpha = 255
                    shapePaint.strokeWidth = stroke.baseWidth
                    canvas.drawLine(first.x + dx, first.y + dy, last.x + dx, last.y + dy, shapePaint)
                }

                PenTool.RECTANGLE -> {
                    shapePaint.color = colorInt
                    shapePaint.alpha = 255
                    shapePaint.strokeWidth = stroke.baseWidth
                    canvas.drawRect(
                        minOf(first.x, last.x) + dx,
                        minOf(first.y, last.y) + dy,
                        maxOf(first.x, last.x) + dx,
                        maxOf(first.y, last.y) + dy,
                        shapePaint
                    )
                }

                PenTool.CIRCLE -> {
                    shapePaint.color = colorInt
                    shapePaint.alpha = 255
                    shapePaint.strokeWidth = stroke.baseWidth
                    canvas.drawOval(
                        RectF(
                            minOf(first.x, last.x) + dx,
                            minOf(first.y, last.y) + dy,
                            maxOf(first.x, last.x) + dx,
                            maxOf(first.y, last.y) + dy
                        ),
                        shapePaint
                    )
                }

                PenTool.ARROW -> {
                    shapePaint.color = colorInt
                    shapePaint.alpha = 255
                    shapePaint.strokeWidth = stroke.baseWidth
                    val sx = first.x + dx
                    val sy = first.y + dy
                    val ex = last.x + dx
                    val ey = last.y + dy
                    canvas.drawLine(sx, sy, ex, ey, shapePaint)
                    val angle = kotlin.math.atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                    val headLen = stroke.baseWidth * 4f + 12f
                    val a1 = angle - Math.toRadians(28.0)
                    val a2 = angle + Math.toRadians(28.0)
                    canvas.drawLine(
                        ex,
                        ey,
                        ex - (headLen * kotlin.math.cos(a1)).toFloat(),
                        ey - (headLen * kotlin.math.sin(a1)).toFloat(),
                        shapePaint
                    )
                    canvas.drawLine(
                        ex,
                        ey,
                        ex - (headLen * kotlin.math.cos(a2)).toFloat(),
                        ey - (headLen * kotlin.math.sin(a2)).toFloat(),
                        shapePaint
                    )
                }

                PenTool.HIGHLIGHTER -> {
                    fillPaint.color = colorInt
                    fillPaint.alpha = 85
                    val p = buildExportInkRibbon(
                        stroke.points, stroke.baseWidth, dx, dy,
                        stroke.cutStart, stroke.cutEnd, 3.6f, false, 6f, 80f
                    )
                    canvas.drawPath(p, fillPaint)
                }

                PenTool.PENCIL -> {
                    fillPaint.color = colorInt
                    fillPaint.alpha = 204
                    val p = buildExportInkRibbon(
                        stroke.points, stroke.baseWidth, dx, dy,
                        stroke.cutStart, stroke.cutEnd, 0.92f, false, 1.6f, 34f
                    )
                    canvas.drawPath(p, fillPaint)
                }

                else -> {
                    fillPaint.color = colorInt
                    fillPaint.alpha = 255
                    val p = buildExportInkRibbon(
                        stroke.points, stroke.baseWidth, dx, dy,
                        stroke.cutStart, stroke.cutEnd, 1.32f, true, 1.8f, 42f
                    )
                    canvas.drawPath(p, fillPaint)
                }
            }
        }

        // 4. رسم النصوص المنسقة مع التفاف الأسطر
        val textPaint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG)
        texts.forEach { item ->
            if (item.text.isEmpty()) return@forEach
            textPaint.color = item.color.toInt()
            textPaint.textSize = item.fontSize * density
            val styleFlags = when {
                item.isBold && item.isItalic -> android.graphics.Typeface.BOLD_ITALIC
                item.isBold -> android.graphics.Typeface.BOLD
                item.isItalic -> android.graphics.Typeface.ITALIC
                else -> android.graphics.Typeface.NORMAL
            }
            textPaint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, styleFlags)
            val boxW = (item.boxWidth * density).toInt().coerceAtLeast(80)
            val layout = android.text.StaticLayout.Builder
                .obtain(item.text, 0, item.text.length, textPaint, boxW)
                .setIncludePad(false)
                .build()
            canvas.save()
            canvas.translate(item.x + 6f * density, item.y + 6f * density)
            layout.draw(canvas)
            canvas.restore()
        }

        canvas.restoreToCount(saveCount)

        // 5. رسم حدود الورقة الواضحة حول صفحة التصدير بالكامل حتى لا تختفي مع الخلفية البيضاء عند المشاركة
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#64748B")
        }
        canvas.drawRoundRect(sheetRect, 12f, 12f, borderPaint)
    }

    private fun drawExportTemplate(canvas: Canvas, templateType: String, width: Float, height: Float) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#DCE3EE")
            strokeWidth = 1.5f
        }
        when (templateType) {
            "RULED" -> {
                var y = 56f * 1.5f
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += 56f
                }
            }
            "RULED_MARGIN" -> {
                var y = 56f * 1.5f
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += 56f
                }
                val marginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.parseColor("#FCA5A5")
                    strokeWidth = 2.5f
                }
                canvas.drawLine(120f, 0f, 120f, height, marginPaint)
            }
            "GRID" -> {
                linePaint.strokeWidth = 1.2f
                var x = 48f
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, linePaint)
                    x += 48f
                }
                var y = 48f
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += 48f
                }
            }
            "DOTS" -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#94A3B8")
                }
                var y = 44f
                while (y < height) {
                    var x = 44f
                    while (x < width) {
                        canvas.drawCircle(x, y, 2.4f, dotPaint)
                        x += 44f
                    }
                    y += 44f
                }
            }
            "MUSIC_STAFF" -> {
                val staffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.parseColor("#64748B")
                    strokeWidth = 1.6f
                }
                var y = 80f
                while (y + 72f < height) {
                    for (i in 0..4) {
                        val ly = y + i * 18f
                        canvas.drawLine(40f, ly, width - 40f, ly, staffPaint)
                    }
                    y += 72f + 90f
                }
            }
            "GRAPH" -> {
                val minorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.parseColor("#EAF0F7")
                    strokeWidth = 1f
                }
                val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.parseColor("#93C5FD")
                    strokeWidth = 2f
                }
                var x = 0f
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, if ((x % 120f) < 1f) majorPaint else minorPaint)
                    x += 24f
                }
                var y = 0f
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, if ((y % 120f) < 1f) majorPaint else minorPaint)
                    y += 24f
                }
            }
        }
    }

    private fun buildExportInkRibbon(
        points: List<com.smartnotebook.student.ui.canvas.StrokePoint>,
        baseWidth: Float,
        dx: Float,
        dy: Float,
        cutStart: Boolean,
        cutEnd: Boolean,
        widthMultiplier: Float,
        usePressure: Boolean,
        minWidth: Float,
        maxWidth: Float
    ): Path {
        val path = Path()
        if (points.isEmpty()) return path

        fun halfW(pVal: Float): Float {
            val f = if (usePressure) pVal else 0.95f
            return (baseWidth * f * widthMultiplier).coerceIn(minWidth, maxWidth) * 0.5f
        }

        val clean = ArrayList<com.smartnotebook.student.ui.canvas.StrokePoint>(points.size)
        points.forEachIndexed { idx, pt ->
            val sx = pt.x + dx
            val sy = pt.y + dy
            val prev = clean.lastOrNull()
            if (prev == null || idx == points.lastIndex || kotlin.math.hypot(sx - prev.x, sy - prev.y) >= 1.1f) {
                clean.add(com.smartnotebook.student.ui.canvas.StrokePoint(sx, sy, pt.pressure, pt.tilt))
            }
        }

        if (clean.size == 1 || (clean.size == 2 && kotlin.math.hypot(clean[1].x - clean[0].x, clean[1].y - clean[0].y) < 0.8f)) {
            val p0 = clean.first()
            path.addCircle(p0.x, p0.y, halfW(p0.pressure), Path.Direction.CW)
            return path
        }

        data class Spine(val x: Float, val y: Float, val hw: Float)
        val spine = ArrayList<Spine>(clean.size * 3)
        if (clean.size == 2) {
            spine.add(Spine(clean[0].x, clean[0].y, halfW(clean[0].pressure)))
            spine.add(Spine(clean[1].x, clean[1].y, halfW(clean[1].pressure)))
        } else {
            var ax = clean[0].x
            var ay = clean[0].y
            var ahw = halfW(clean[0].pressure)
            spine.add(Spine(ax, ay, ahw))
            for (i in 1 until clean.lastIndex) {
                val ctrl = clean[i]
                val next = clean[i + 1]
                val ex = (ctrl.x + next.x) * 0.5f
                val ey = (ctrl.y + next.y) * 0.5f
                val chw = halfW(ctrl.pressure)
                val ehw = (chw + halfW(next.pressure)) * 0.5f
                val dist = kotlin.math.hypot(ex - ax, ey - ay)
                val steps = if (dist > 16f) 4 else if (dist > 4f) 3 else 2
                for (s in 1..steps) {
                    val t = s / steps.toFloat()
                    val omt = 1f - t
                    val bx = omt * omt * ax + 2f * omt * t * ctrl.x + t * t * ex
                    val by = omt * omt * ay + 2f * omt * t * ctrl.y + t * t * ey
                    val bhw = omt * omt * ahw + 2f * omt * t * chw + t * t * ehw
                    val prev = spine.last()
                    if (kotlin.math.hypot(bx - prev.x, by - prev.y) >= 0.8f) {
                        spine.add(Spine(bx, by, bhw))
                    }
                }
                ax = ex; ay = ey; ahw = ehw
            }
            val fin = clean.last()
            val lastSp = spine.last()
            if (kotlin.math.hypot(fin.x - lastSp.x, fin.y - lastSp.y) >= 0.6f) {
                spine.add(Spine(fin.x, fin.y, halfW(fin.pressure)))
            }
        }

        if (spine.size < 2) {
            val p0 = clean.first()
            path.addCircle(p0.x, p0.y, halfW(p0.pressure), Path.Direction.CW)
            return path
        }

        val leftPts = ArrayList<Pair<Float, Float>>(spine.size)
        val rightPts = ArrayList<Pair<Float, Float>>(spine.size)
        var startTx = 1f; var startTy = 0f
        var endTx = 1f; var endTy = 0f

        for (i in spine.indices) {
            val curr = spine[i]
            val tx: Float
            val ty: Float
            when (i) {
                0 -> {
                    val dx0 = spine[1].x - curr.x
                    val dy0 = spine[1].y - curr.y
                    val len = kotlin.math.hypot(dx0, dy0).coerceAtLeast(1e-4f)
                    tx = dx0 / len; ty = dy0 / len
                    startTx = tx; startTy = ty
                }
                spine.lastIndex -> {
                    val dx1 = curr.x - spine[i - 1].x
                    val dy1 = curr.y - spine[i - 1].y
                    val len = kotlin.math.hypot(dx1, dy1).coerceAtLeast(1e-4f)
                    tx = dx1 / len; ty = dy1 / len
                    endTx = tx; endTy = ty
                }
                else -> {
                    val d1x = curr.x - spine[i - 1].x
                    val d1y = curr.y - spine[i - 1].y
                    val l1 = kotlin.math.hypot(d1x, d1y).coerceAtLeast(1e-4f)
                    val d2x = spine[i + 1].x - curr.x
                    val d2y = spine[i + 1].y - curr.y
                    val l2 = kotlin.math.hypot(d2x, d2y).coerceAtLeast(1e-4f)
                    val sx = d1x / l1 + d2x / l2
                    val sy = d1y / l1 + d2y / l2
                    val ls = kotlin.math.hypot(sx, sy)
                    if (ls > 1e-3f) { tx = sx / ls; ty = sy / ls } else { tx = d1x / l1; ty = d1y / l1 }
                }
            }
            val nx = -ty
            val ny = tx
            leftPts.add(curr.x + nx * curr.hw to curr.y + ny * curr.hw)
            rightPts.add(curr.x - nx * curr.hw to curr.y - ny * curr.hw)
        }

        path.moveTo(leftPts.first().first, leftPts.first().second)
        if (leftPts.size >= 3) {
            for (i in 1 until leftPts.lastIndex) {
                val mx = (leftPts[i].first + leftPts[i + 1].first) * 0.5f
                val my = (leftPts[i].second + leftPts[i + 1].second) * 0.5f
                path.quadTo(leftPts[i].first, leftPts[i].second, mx, my)
            }
        }
        path.lineTo(leftPts.last().first, leftPts.last().second)

        val lastSp = spine.last()
        if (cutEnd || lastSp.hw < 0.7f) {
            path.lineTo(rightPts.last().first, rightPts.last().second)
        } else {
            val endAngle = Math.toDegrees(kotlin.math.atan2(endTx.toDouble(), (-endTy).toDouble())).toFloat()
            path.arcTo(
                RectF(lastSp.x - lastSp.hw, lastSp.y - lastSp.hw, lastSp.x + lastSp.hw, lastSp.y + lastSp.hw),
                endAngle, -180f, false
            )
        }

        if (rightPts.size >= 3) {
            for (i in rightPts.lastIndex - 1 downTo 1) {
                val mx = (rightPts[i].first + rightPts[i - 1].first) * 0.5f
                val my = (rightPts[i].second + rightPts[i - 1].second) * 0.5f
                path.quadTo(rightPts[i].first, rightPts[i].second, mx, my)
            }
        }
        path.lineTo(rightPts.first().first, rightPts.first().second)

        val firstSp = spine.first()
        if (cutStart || firstSp.hw < 0.7f) {
            path.lineTo(leftPts.first().first, leftPts.first().second)
        } else {
            val startAngle = Math.toDegrees(kotlin.math.atan2((-startTx).toDouble(), startTy.toDouble())).toFloat()
            path.arcTo(
                RectF(firstSp.x - firstSp.hw, firstSp.y - firstSp.hw, firstSp.x + firstSp.hw, firstSp.y + firstSp.hw),
                startAngle, -180f, false
            )
        }

        path.close()
        return path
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
