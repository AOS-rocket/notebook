package com.smartnotebook.student.ui.canvas

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

// لوحة الرسم المتقدمة الداعمة لقلم Xiaomi Smart Pen بسرعة 120Hz مع فصل كامل بين الرسم والتكبير بإصبعين
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun StylusDrawingCanvas(
    strokes: List<InkStroke>,
    textAnnotations: List<TextAnnotation>,
    template: PageTemplate,
    backgroundColor: Long,
    activeTool: PenTool,
    activeColor: Long,
    strokeWidth: Float,
    palmRejectionEnabled: Boolean,
    pressureSensitivityEnabled: Boolean,
    stylusButtonEraserEnabled: Boolean,
    isTextLayerActive: Boolean,
    isPageLocked: Boolean = false,
    onStrokesChanged: (List<InkStroke>) -> Unit,
    onTextAnnotationsChanged: (List<TextAnnotation>) -> Unit,
    modifier: Modifier = Modifier,
    showZoomControls: Boolean = true,
    onViewportTransformChanged: (Float, Offset) -> Unit = { _, _ -> }
) {
    val activePoints = remember { mutableStateListOf<StrokePoint>() }
    var strokeVersion by remember { mutableIntStateOf(0) }
    var isDrawing by remember { mutableStateOf(false) }
    var effectiveTool by remember(activeTool) { mutableStateOf(activeTool) }
    var selectedStrokeId by remember { mutableStateOf<String?>(null) }
    var selectedTextId by remember { mutableStateOf<String?>(null) }
    var lastDragOffset by remember { mutableStateOf(Offset.Zero) }
    var lastStylusEventTime by remember { mutableLongStateOf(0L) }

    // حالة التكبير والتصغير والتحريك بإصبعين لصفحة الدفتر
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var isMultiTouchGesture by remember { mutableStateOf(false) }

    fun clampPanOffset(rawPan: Offset, scale: Float): Offset {
        val w = viewportSize.width.toFloat()
        val h = viewportSize.height.toFloat()
        if (w <= 0f || h <= 0f) return rawPan
        val minX = (w - w * scale).coerceAtMost(0f) - w * 0.25f
        val maxX = w * 0.25f
        val minY = (h - h * scale).coerceAtMost(0f) - h * 0.25f
        val maxY = h * 0.25f
        return Offset(
            x = rawPan.x.coerceIn(minX, maxX),
            y = rawPan.y.coerceIn(minY, maxY)
        )
    }

    val isOverlayMode = backgroundColor == 0x00000000L
    val deskBackground = if (isOverlayMode) Color.Transparent else Color(0xFFE2E8F0)
    val sheetShape = RoundedCornerShape(if (isOverlayMode) 0.dp else 10.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(deskBackground)
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(isPageLocked) {
                if (!isPageLocked) {
                    awaitEachGesture {
                        var twoFingersUsed = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                isMultiTouchGesture = false
                                break
                            }

                            // التحريك والتنقل داخل الورقة المكبرة + التكبير/التصغير بإصبعين فقط
                            if (pressed.size >= 2) {
                                twoFingersUsed = true
                                isMultiTouchGesture = true
                                activePoints.clear()
                                isDrawing = false
                                strokeVersion++

                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)

                                val prevScale = zoomScale
                                val newScale = (prevScale * zoom).coerceIn(0.6f, 3.5f)
                                val scaleChange = newScale / prevScale

                                val nextPan = if (centroid != Offset.Unspecified) {
                                    (panOffset - centroid) * scaleChange + centroid + pan
                                } else {
                                    panOffset + pan
                                }

                                zoomScale = newScale
                                panOffset = clampPanOffset(nextPan, newScale)
                                onViewportTransformChanged(zoomScale, panOffset)
                                pressed.forEach { it.consume() }
                            } else if (twoFingersUsed) {
                                // منع ترك نقطة حبر عند رفع أحد الإصبعين قبل الآخر
                                pressed.forEach { it.consume() }
                            }
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    transformOrigin = TransformOrigin(0f, 0f),
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                    translationX = panOffset.x,
                    translationY = panOffset.y
                )
                .padding(if (isOverlayMode) 0.dp else 14.dp)
                .then(
                    if (isOverlayMode) {
                        Modifier
                    } else {
                        Modifier
                            .shadow(elevation = 8.dp, shape = sheetShape)
                            .clip(sheetShape)
                            .border(1.dp, Color(0xFFCBD5E1), sheetShape)
                            .background(Color(backgroundColor))
                    }
                )
        ) {
            // 1. طبقة قالب الورق + طبقة الحبر (Ink Layer)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInteropFilter { event ->
                        val pointerCount = event.pointerCount
                        if (isMultiTouchGesture || pointerCount > 1) {
                            activePoints.clear()
                            isDrawing = false
                            strokeVersion++
                            return@pointerInteropFilter false
                        }

                        val toolType = event.getToolType(0)
                        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS ||
                            toolType == MotionEvent.TOOL_TYPE_ERASER
                        val nowMs = System.currentTimeMillis()

                        if (isStylus) {
                            lastStylusEventTime = nowMs
                        }

                        // تجاهل راحة اليد بذكاء (لمسة عريضة أو أثناء استخدام القلم خلال آخر 900ms)
                        if (palmRejectionEnabled && !isStylus) {
                            val touchMajor = event.touchMajor
                            val stylusCooldownActive = (nowMs - lastStylusEventTime) < 900L
                            if (stylusCooldownActive || touchMajor > 65f) {
                                return@pointerInteropFilter false
                            }
                        }

                        if (isTextLayerActive) return@pointerInteropFilter false

                        // دعم زر القلم الجانبي في Xiaomi Smart Pen كممحاة فورية
                        val sideButtonPressed = stylusButtonEraserEnabled &&
                            ((event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0 ||
                                (event.buttonState and MotionEvent.BUTTON_STYLUS_SECONDARY) != 0 ||
                                toolType == MotionEvent.TOOL_TYPE_ERASER)

                        val resolvedTool = if (sideButtonPressed) PenTool.ERASER else activeTool

                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                effectiveTool = resolvedTool
                                if (resolvedTool == PenTool.SELECT) {
                                    val hit = strokes.lastOrNull { stroke ->
                                        stroke.points.any {
                                            hypot(
                                                it.x + stroke.offsetX - event.x,
                                                it.y + stroke.offsetY - event.y
                                            ) < 40f
                                        }
                                    }
                                    selectedStrokeId = hit?.id
                                    lastDragOffset = Offset(event.x, event.y)
                                    isDrawing = hit != null
                                } else if (resolvedTool == PenTool.ERASER) {
                                    eraseNearPoint(event.x, event.y, strokes, onStrokesChanged)
                                    isDrawing = true
                                } else {
                                    activePoints.clear()
                                    val p = if (pressureSensitivityEnabled && isStylus) {
                                        event.pressure.coerceIn(0.2f, 1.5f)
                                    } else 0.7f
                                    activePoints.add(StrokePoint(event.x, event.y, p))
                                    isDrawing = true
                                    strokeVersion++
                                }
                                true
                            }

                            MotionEvent.ACTION_MOVE -> {
                                if (!isDrawing) return@pointerInteropFilter false
                                if (effectiveTool == PenTool.SELECT && selectedStrokeId != null) {
                                    val dx = event.x - lastDragOffset.x
                                    val dy = event.y - lastDragOffset.y
                                    lastDragOffset = Offset(event.x, event.y)
                                    onStrokesChanged(
                                        strokes.map { s ->
                                            if (s.id == selectedStrokeId) {
                                                s.copy(offsetX = s.offsetX + dx, offsetY = s.offsetY + dy)
                                            } else s
                                        }
                                    )
                                } else if (effectiveTool == PenTool.ERASER) {
                                    eraseNearPoint(event.x, event.y, strokes, onStrokesChanged)
                                } else {
                                    for (h in 0 until event.historySize) {
                                        val hx = event.getHistoricalX(0, h)
                                        val hy = event.getHistoricalY(0, h)
                                        val hp = if (pressureSensitivityEnabled && isStylus) {
                                            event.getHistoricalPressure(0, h).coerceIn(0.2f, 1.5f)
                                        } else 0.7f
                                        activePoints.add(StrokePoint(hx, hy, hp))
                                    }
                                    val p = if (pressureSensitivityEnabled && isStylus) {
                                        event.pressure.coerceIn(0.2f, 1.5f)
                                    } else 0.7f
                                    activePoints.add(StrokePoint(event.x, event.y, p))
                                    strokeVersion++
                                }
                                true
                            }

                            MotionEvent.ACTION_UP -> {
                                if (isDrawing && effectiveTool != PenTool.ERASER && effectiveTool != PenTool.SELECT) {
                                    if (activePoints.isNotEmpty()) {
                                        val newStroke = InkStroke(
                                            id = UUID.randomUUID().toString(),
                                            tool = effectiveTool,
                                            color = activeColor,
                                            baseWidth = strokeWidth,
                                            points = activePoints.toList()
                                        )
                                        onStrokesChanged(strokes + newStroke)
                                    }
                                }
                                activePoints.clear()
                                isDrawing = false
                                strokeVersion++
                                true
                            }

                            MotionEvent.ACTION_CANCEL -> {
                                activePoints.clear()
                                isDrawing = false
                                strokeVersion++
                                false
                            }

                            else -> false
                        }
                    }
            ) {
                @Suppress("UNUSED_VARIABLE")
                val renderTick = strokeVersion

                drawPageTemplate(template)
                strokes.forEach { stroke ->
                    drawInkStroke(stroke, isSelected = stroke.id == selectedStrokeId)
                }
                if (activePoints.isNotEmpty()) {
                    drawInkStroke(
                        InkStroke(
                            id = "preview",
                            tool = effectiveTool,
                            color = activeColor,
                            baseWidth = strokeWidth,
                            points = activePoints
                        ),
                        isSelected = false
                    )
                }
            }

            // 2. طبقة النصوص المنسقة مع مقبض تحريك مخصص
            textAnnotations.forEach { item ->
                val isSelected = isTextLayerActive && selectedTextId == item.id
                Column(
                    modifier = Modifier
                        .offset { IntOffset(item.x.roundToInt(), item.y.roundToInt()) }
                        .then(
                            if (isTextLayerActive) {
                                Modifier
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) Color(0xFF0284C7) else Color(0x660284C7),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .background(Color(0xE6FFFFFF), RoundedCornerShape(10.dp))
                            } else Modifier
                        )
                        .padding(6.dp)
                ) {
                    if (isTextLayerActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragIndicator,
                                contentDescription = "تحريك",
                                tint = Color(0xFF475569),
                                modifier = Modifier
                                    .size(20.dp)
                                    .pointerInput(item.id) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            selectedTextId = item.id
                                            onTextAnnotationsChanged(
                                                textAnnotations.map {
                                                    if (it.id == item.id) {
                                                        it.copy(
                                                            x = (it.x + dragAmount.x).coerceAtLeast(0f),
                                                            y = (it.y + dragAmount.y).coerceAtLeast(0f)
                                                        )
                                                    } else it
                                                }
                                            )
                                        }
                                    }
                            )
                            IconButton(
                                onClick = {
                                    onTextAnnotationsChanged(textAnnotations.filterNot { it.id == item.id })
                                },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "حذف", tint = Color(0xFFDC2626))
                            }
                        }
                    }

                    if (isTextLayerActive) {
                        BasicTextField(
                            value = item.text,
                            onValueChange = { updated ->
                                selectedTextId = item.id
                                onTextAnnotationsChanged(
                                    textAnnotations.map {
                                        if (it.id == item.id) it.copy(text = updated) else it
                                    }
                                )
                            },
                            textStyle = TextStyle(
                                color = Color(item.color),
                                fontSize = item.fontSize.sp,
                                fontWeight = if (item.isBold) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (item.isItalic) FontStyle.Italic else FontStyle.Normal
                            )
                        )
                    } else {
                        Text(
                            text = item.text,
                            color = Color(item.color),
                            fontSize = item.fontSize.sp,
                            fontWeight = if (item.isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (item.isItalic) FontStyle.Italic else FontStyle.Normal
                        )
                    }
                }
            }
        }

        // شريط التكبير والتصغير العائم لصفحات الدفتر
        if (showZoomControls) {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        zoomScale = (zoomScale - 0.2f).coerceAtLeast(0.6f)
                        onViewportTransformChanged(zoomScale, panOffset)
                    }) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "تصغير")
                    }
                    TextButton(onClick = {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                        onViewportTransformChanged(zoomScale, panOffset)
                    }) {
                        Text("${(zoomScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = {
                        zoomScale = (zoomScale + 0.2f).coerceAtMost(3.0f)
                        onViewportTransformChanged(zoomScale, panOffset)
                    }) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "تكبير")
                    }
                }
            }
        }
    }
}

private fun eraseNearPoint(
    x: Float,
    y: Float,
    strokes: List<InkStroke>,
    onStrokesChanged: (List<InkStroke>) -> Unit
) {
    val filtered = strokes.filterNot { stroke ->
        stroke.points.any { pt ->
            hypot(pt.x + stroke.offsetX - x, pt.y + stroke.offsetY - y) < 30f
        }
    }
    if (filtered.size != strokes.size) {
        onStrokesChanged(filtered)
    }
}

private fun DrawScope.drawPageTemplate(template: PageTemplate) {
    val lineColor = Color(0xFFDCE3EE)
    val accentLineColor = Color(0xFFFCA5A5)
    val minorGridColor = Color(0xFFEAF0F7)

    when (template) {
        PageTemplate.BLANK -> Unit

        PageTemplate.RULED -> {
            val step = 56f
            var y = step * 1.5f
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                y += step
            }
        }

        PageTemplate.RULED_MARGIN -> {
            val step = 56f
            var y = step * 1.5f
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                y += step
            }
            val marginX = 120f
            drawLine(accentLineColor, Offset(marginX, 0f), Offset(marginX, size.height), strokeWidth = 2.5f)
        }

        PageTemplate.GRID -> {
            val step = 48f
            var x = step
            while (x < size.width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.2f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
                y += step
            }
        }

        PageTemplate.DOTS -> {
            val step = 44f
            var y = step
            while (y < size.height) {
                var x = step
                while (x < size.width) {
                    drawCircle(Color(0xFF94A3B8), radius = 2.4f, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        PageTemplate.MUSIC_STAFF -> {
            val staffSpacing = 18f
            val groupGap = 90f
            var y = 80f
            while (y + staffSpacing * 4 < size.height) {
                for (i in 0..4) {
                    val ly = y + i * staffSpacing
                    drawLine(Color(0xFF64748B), Offset(40f, ly), Offset(size.width - 40f, ly), strokeWidth = 1.6f)
                }
                y += staffSpacing * 4 + groupGap
            }
        }

        PageTemplate.GRAPH -> {
            val minor = 24f
            val major = 120f
            var x = 0f
            while (x < size.width) {
                val isMajor = (x % major) < 1f
                drawLine(
                    if (isMajor) Color(0xFF93C5FD) else minorGridColor,
                    Offset(x, 0f),
                    Offset(x, size.height),
                    strokeWidth = if (isMajor) 2f else 1f
                )
                x += minor
            }
            var y = 0f
            while (y < size.height) {
                val isMajor = (y % major) < 1f
                drawLine(
                    if (isMajor) Color(0xFF93C5FD) else minorGridColor,
                    Offset(0f, y),
                    Offset(size.width, y),
                    strokeWidth = if (isMajor) 2f else 1f
                )
                y += minor
            }
        }
    }
}

private fun DrawScope.drawInkStroke(stroke: InkStroke, isSelected: Boolean) {
    if (stroke.points.isEmpty()) return
    val baseColor = if (isSelected) Color(0xFF0284C7) else Color(stroke.color)
    val dx = stroke.offsetX
    val dy = stroke.offsetY

    when (stroke.tool) {
        PenTool.LINE -> {
            val start = stroke.points.first()
            val end = stroke.points.last()
            drawLine(
                color = baseColor,
                start = Offset(start.x + dx, start.y + dy),
                end = Offset(end.x + dx, end.y + dy),
                strokeWidth = stroke.baseWidth,
                cap = StrokeCap.Round
            )
        }

        PenTool.RECTANGLE -> {
            val start = stroke.points.first()
            val end = stroke.points.last()
            val left = minOf(start.x, end.x) + dx
            val top = minOf(start.y, end.y) + dy
            val w = abs(end.x - start.x)
            val h = abs(end.y - start.y)
            drawRect(
                color = baseColor,
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = Stroke(width = stroke.baseWidth, join = StrokeJoin.Round)
            )
        }

        PenTool.CIRCLE -> {
            val start = stroke.points.first()
            val end = stroke.points.last()
            val left = minOf(start.x, end.x) + dx
            val top = minOf(start.y, end.y) + dy
            val w = abs(end.x - start.x)
            val h = abs(end.y - start.y)
            drawOval(
                color = baseColor,
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = Stroke(width = stroke.baseWidth)
            )
        }

        PenTool.ARROW -> {
            val start = stroke.points.first()
            val end = stroke.points.last()
            val sx = start.x + dx
            val sy = start.y + dy
            val ex = end.x + dx
            val ey = end.y + dy
            drawLine(baseColor, Offset(sx, sy), Offset(ex, ey), strokeWidth = stroke.baseWidth, cap = StrokeCap.Round)
            val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            val headLen = stroke.baseWidth * 4f + 12f
            val a1 = angle - Math.toRadians(28.0)
            val a2 = angle + Math.toRadians(28.0)
            drawLine(
                baseColor,
                Offset(ex, ey),
                Offset(ex - (headLen * cos(a1)).toFloat(), ey - (headLen * sin(a1)).toFloat()),
                strokeWidth = stroke.baseWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                baseColor,
                Offset(ex, ey),
                Offset(ex - (headLen * cos(a2)).toFloat(), ey - (headLen * sin(a2)).toFloat()),
                strokeWidth = stroke.baseWidth,
                cap = StrokeCap.Round
            )
        }

        PenTool.HIGHLIGHTER -> {
            val path = buildSmoothPath(stroke.points, dx, dy)
            drawPath(
                path = path,
                color = baseColor.copy(alpha = 0.32f),
                style = Stroke(
                    width = stroke.baseWidth * 3.6f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                ),
                blendMode = BlendMode.Multiply
            )
        }

        PenTool.PENCIL -> {
            val path = buildSmoothPath(stroke.points, dx, dy)
            drawPath(
                path = path,
                color = baseColor.copy(alpha = 0.78f),
                style = Stroke(
                    width = stroke.baseWidth * 0.9f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        else -> {
            if (stroke.points.size == 1) {
                val p = stroke.points.first()
                drawCircle(
                    color = baseColor,
                    radius = (stroke.baseWidth * p.pressure).coerceAtLeast(1.8f),
                    center = Offset(p.x + dx, p.y + dy)
                )
            } else {
                for (i in 0 until stroke.points.lastIndex) {
                    val p0 = stroke.points[i]
                    val p1 = stroke.points[i + 1]
                    val avgPressure = (p0.pressure + p1.pressure) * 0.5f
                    drawLine(
                        color = baseColor,
                        start = Offset(p0.x + dx, p0.y + dy),
                        end = Offset(p1.x + dx, p1.y + dy),
                        strokeWidth = (stroke.baseWidth * avgPressure * 1.35f).coerceIn(1.8f, 42f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun buildSmoothPath(points: List<StrokePoint>, dx: Float, dy: Float): Path {
    val path = Path()
    if (points.isEmpty()) return path
    val first = points.first()
    path.moveTo(first.x + dx, first.y + dy)
    if (points.size == 1) {
        path.lineTo(first.x + dx + 0.5f, first.y + dy + 0.5f)
        return path
    }
    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val curr = points[i]
        val midX = (prev.x + curr.x) / 2f + dx
        val midY = (prev.y + curr.y) / 2f + dy
        path.quadraticTo(prev.x + dx, prev.y + dy, midX, midY)
    }
    val last = points.last()
    path.lineTo(last.x + dx, last.y + dy)
    return path
}
