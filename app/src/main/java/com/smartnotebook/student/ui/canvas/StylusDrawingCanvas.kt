package com.smartnotebook.student.ui.canvas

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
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

// لوحة الرسم الدقيقة 100% بدعم Xiaomi Smart Pen و 120Hz والتنقل بإصبعين بدون أي إزاحة للإحداثيات عند التكبير/التصغير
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
    onViewportTransformChanged: (Float, Offset) -> Unit = { _, _ -> },
    zoomScale: Float? = null,
    onZoomScaleChange: ((Float) -> Unit)? = null,
    resetZoomTrigger: Int = 0
) {
    val activePoints = remember { mutableStateListOf<StrokePoint>() }
    var strokeVersion by remember { mutableIntStateOf(0) }
    var isDrawing by remember { mutableStateOf(false) }
    var effectiveTool by remember(activeTool) { mutableStateOf(activeTool) }
    var selectedStrokeId by remember { mutableStateOf<String?>(null) }
    var selectedTextId by remember { mutableStateOf<String?>(null) }
    var lastDragPaperPos by remember { mutableStateOf(Offset.Zero) }
    var lastStylusEventTime by remember { mutableLongStateOf(0L) }

    var internalZoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val activeZoom = zoomScale ?: internalZoom

    LaunchedEffect(resetZoomTrigger) {
        if (resetZoomTrigger > 0) {
            internalZoom = 1f
            panOffset = Offset.Zero
            onZoomScaleChange?.invoke(1f)
            onViewportTransformChanged(1f, Offset.Zero)
        }
    }

    val isOverlayMode = backgroundColor == 0x00000000L
    val deskBackground = if (isOverlayMode) Color.Transparent else Color(0xFFE2E8F0)

    val viewW = viewportSize.width.toFloat().coerceAtLeast(1f)
    val viewH = viewportSize.height.toFloat().coerceAtLeast(1f)
    val paperLeft = if (isOverlayMode) 0f else 20f
    val paperTop = if (isOverlayMode) 0f else 18f
    val paperW = if (isOverlayMode) viewW else (viewW - 40f).coerceAtLeast(500f)
    val paperH = if (isOverlayMode) viewH else (paperW * 1.28f).coerceAtLeast((viewH - 36f).coerceAtLeast(700f))

    fun clampPan(rawPan: Offset, scale: Float): Offset {
        if (isOverlayMode) return Offset.Zero
        val scaledW = (paperLeft * 2f + paperW) * scale
        val scaledH = (paperTop * 2f + paperH) * scale
        val minX = (viewW - scaledW).coerceAtMost(0f) - viewW * 0.2f
        val maxX = viewW * 0.25f
        val minY = (viewH - scaledH).coerceAtMost(0f) - viewH * 0.25f
        val maxY = viewH * 0.25f
        return Offset(
            x = rawPan.x.coerceIn(minX, maxX),
            y = rawPan.y.coerceIn(minY, maxY)
        )
    }

    // المراجع المحدثة دائماً لضمان قراءة الحالة الحالية داخل pointerInput بدون إعادة تشغيل الإيماءة
    val currentStrokes by rememberUpdatedState(strokes)
    val currentTool by rememberUpdatedState(activeTool)
    val currentColor by rememberUpdatedState(activeColor)
    val currentWidth by rememberUpdatedState(strokeWidth)
    val currentPalmRejection by rememberUpdatedState(palmRejectionEnabled)
    val currentPressure by rememberUpdatedState(pressureSensitivityEnabled)
    val currentSideEraser by rememberUpdatedState(stylusButtonEraserEnabled)
    val currentTextActive by rememberUpdatedState(isTextLayerActive)
    val currentPageLocked by rememberUpdatedState(isPageLocked)
    val currentZoom by rememberUpdatedState(activeZoom)
    val currentPan by rememberUpdatedState(panOffset)
    val currentPaperLeft by rememberUpdatedState(paperLeft)
    val currentPaperTop by rememberUpdatedState(paperTop)
    val currentOnStrokesChanged by rememberUpdatedState(onStrokesChanged)
    val currentOnZoomScaleChange by rememberUpdatedState(onZoomScaleChange)
    val currentOnViewportChanged by rememberUpdatedState(onViewportTransformChanged)

    fun screenToPaper(screen: Offset): Offset {
        val z = currentZoom.coerceAtLeast(0.1f)
        return Offset(
            x = (screen.x - currentPan.x) / z - currentPaperLeft,
            y = (screen.y - currentPan.y) / z - currentPaperTop
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(deskBackground)
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    var twoFingersUsed = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressed = event.changes.filter { it.pressed }

                        if (pressed.isEmpty()) {
                            if (isDrawing && !twoFingersUsed &&
                                effectiveTool != PenTool.ERASER &&
                                effectiveTool != PenTool.SELECT &&
                                activePoints.isNotEmpty()
                            ) {
                                val newStroke = InkStroke(
                                    id = UUID.randomUUID().toString(),
                                    tool = effectiveTool,
                                    color = currentColor,
                                    baseWidth = currentWidth,
                                    points = activePoints.toList()
                                )
                                currentOnStrokesChanged(currentStrokes + newStroke)
                            }
                            activePoints.clear()
                            isDrawing = false
                            strokeVersion++
                            break
                        }

                        // وضع التنقل والتكبير بإصبعين فقط
                        if (pressed.size >= 2) {
                            twoFingersUsed = true
                            activePoints.clear()
                            isDrawing = false
                            strokeVersion++

                            if (!currentPageLocked && !isOverlayMode) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val prevZ = currentZoom
                                val newZ = (prevZ * zoom).coerceIn(0.55f, 3.5f)
                                val scaleChange = newZ / prevZ

                                val nextPan = clampPan(
                                    if (centroid != Offset.Unspecified) {
                                        (currentPan - centroid) * scaleChange + centroid + pan
                                    } else {
                                        currentPan + pan
                                    },
                                    newZ
                                )
                                internalZoom = newZ
                                panOffset = nextPan
                                currentOnZoomScaleChange?.invoke(newZ)
                                currentOnViewportChanged(newZ, nextPan)
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        // عند رفع أحد الإصبعين لا نسمح بترك نقطة حبر
                        if (twoFingersUsed) {
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        if (currentTextActive) {
                            continue
                        }

                        val change = pressed.first()
                        val isStylus = change.type == PointerType.Stylus || change.type == PointerType.Eraser
                        val nowMs = System.currentTimeMillis()
                        if (isStylus) {
                            lastStylusEventTime = nowMs
                        }

                        // تجاهل راحة اليد بذكاء لمدة 900ms بعد استخدام القلم
                        if (currentPalmRejection && !isStylus && (nowMs - lastStylusEventTime) < 900L) {
                            continue
                        }

                        val sideButtonPressed = currentSideEraser &&
                            (event.buttons.isSecondaryPressed ||
                                event.buttons.isTertiaryPressed ||
                                change.type == PointerType.Eraser)
                        val resolvedTool = if (sideButtonPressed) PenTool.ERASER else currentTool
                        val paperPt = screenToPaper(change.position)
                        val pVal = if (currentPressure && isStylus) {
                            change.pressure.coerceIn(0.22f, 1.5f)
                        } else 0.72f

                        if (!isDrawing) {
                            effectiveTool = resolvedTool
                            if (resolvedTool == PenTool.SELECT) {
                                val hitRadius = 40f / currentZoom.coerceAtLeast(0.5f)
                                val hit = currentStrokes.lastOrNull { stroke ->
                                    stroke.points.any {
                                        hypot(
                                            it.x + stroke.offsetX - paperPt.x,
                                            it.y + stroke.offsetY - paperPt.y
                                        ) < hitRadius
                                    }
                                }
                                selectedStrokeId = hit?.id
                                lastDragPaperPos = paperPt
                                isDrawing = hit != null
                            } else if (resolvedTool == PenTool.ERASER) {
                                eraseNearPoint(
                                    paperPt.x,
                                    paperPt.y,
                                    32f / currentZoom.coerceAtLeast(0.5f),
                                    currentStrokes,
                                    currentOnStrokesChanged
                                )
                                isDrawing = true
                            } else {
                                activePoints.clear()
                                activePoints.add(StrokePoint(paperPt.x, paperPt.y, pVal))
                                isDrawing = true
                                strokeVersion++
                            }
                            change.consume()
                        } else {
                            if (effectiveTool == PenTool.SELECT && selectedStrokeId != null) {
                                val dx = paperPt.x - lastDragPaperPos.x
                                val dy = paperPt.y - lastDragPaperPos.y
                                lastDragPaperPos = paperPt
                                currentOnStrokesChanged(
                                    currentStrokes.map { s ->
                                        if (s.id == selectedStrokeId) {
                                            s.copy(offsetX = s.offsetX + dx, offsetY = s.offsetY + dy)
                                        } else s
                                    }
                                )
                            } else if (effectiveTool == PenTool.ERASER) {
                                eraseNearPoint(
                                    paperPt.x,
                                    paperPt.y,
                                    32f / currentZoom.coerceAtLeast(0.5f),
                                    currentStrokes,
                                    currentOnStrokesChanged
                                )
                            } else {
                                change.historical.forEach { hist ->
                                    val hPt = screenToPaper(hist.position)
                                    activePoints.add(StrokePoint(hPt.x, hPt.y, pVal))
                                }
                                activePoints.add(StrokePoint(paperPt.x, paperPt.y, pVal))
                                strokeVersion++
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        // 1. طبقة الرسم الموحدة (ورقة الدفتر + القالب + الحبر) بنفس التحويل الدقيق
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val renderTick = strokeVersion

            withTransform({
                translate(left = panOffset.x, top = panOffset.y)
                scale(scaleX = activeZoom, scaleY = activeZoom, pivot = Offset.Zero)
            }) {
                if (!isOverlayMode) {
                    // ظل خفيف للورقة على المكتب
                    drawRoundRect(
                        color = Color(0x1C0F172A),
                        topLeft = Offset(paperLeft + 4f, paperTop + 7f),
                        size = Size(paperW, paperH),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    // جسم الورقة
                    drawRoundRect(
                        color = Color(backgroundColor),
                        topLeft = Offset(paperLeft, paperTop),
                        size = Size(paperW, paperH),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    // إطار الورقة
                    drawRoundRect(
                        color = Color(0xFFCBD5E1),
                        topLeft = Offset(paperLeft, paperTop),
                        size = Size(paperW, paperH),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = 1.6f)
                    )

                    val clipShape = Path().apply {
                        addRoundRect(
                            RoundRect(
                                paperLeft,
                                paperTop,
                                paperLeft + paperW,
                                paperTop + paperH,
                                CornerRadius(14f, 14f)
                            )
                        )
                    }
                    clipPath(clipShape) {
                        translate(left = paperLeft, top = paperTop) {
                            drawPageTemplate(template, paperW, paperH)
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
                    }
                } else {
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
            }
        }

        // 2. طبقة النصوص المنسقة مربوطة مباشرة بإحداثيات الورقة
        textAnnotations.forEach { item ->
            val isSelected = isTextLayerActive && selectedTextId == item.id
            val sx = ((item.x + paperLeft) * activeZoom + panOffset.x).roundToInt()
            val sy = ((item.y + paperTop) * activeZoom + panOffset.y).roundToInt()
            Column(
                modifier = Modifier
                    .offset { IntOffset(sx, sy) }
                    .then(
                        if (isTextLayerActive) {
                            Modifier
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) Color(0xFF0284C7) else Color(0x660284C7),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .background(Color(0xF2FFFFFF), RoundedCornerShape(10.dp))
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
                                        val z = currentZoom.coerceAtLeast(0.2f)
                                        onTextAnnotationsChanged(
                                            textAnnotations.map {
                                                if (it.id == item.id) {
                                                    it.copy(
                                                        x = (it.x + dragAmount.x / z).coerceAtLeast(0f),
                                                        y = (it.y + dragAmount.y / z).coerceAtLeast(0f)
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
                            fontSize = (item.fontSize * activeZoom.coerceIn(0.7f, 1.5f)).sp,
                            fontWeight = if (item.isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (item.isItalic) FontStyle.Italic else FontStyle.Normal
                        )
                    )
                } else {
                    Text(
                        text = item.text,
                        color = Color(item.color),
                        fontSize = (item.fontSize * activeZoom.coerceIn(0.7f, 1.5f)).sp,
                        fontWeight = if (item.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (item.isItalic) FontStyle.Italic else FontStyle.Normal
                    )
                }
            }
        }

        // شريط التكبير الاختياري (مخفي عندما تكون عناصر التكبير في الشريط العلوي)
        if (showZoomControls) {
            Surface(
                color = Color.White,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        val next = (activeZoom - 0.15f).coerceAtLeast(0.55f)
                        internalZoom = next
                        onZoomScaleChange?.invoke(next)
                        onViewportTransformChanged(next, panOffset)
                    }) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "تصغير", tint = Color(0xFF334155))
                    }
                    TextButton(onClick = {
                        internalZoom = 1f
                        panOffset = Offset.Zero
                        onZoomScaleChange?.invoke(1f)
                        onViewportTransformChanged(1f, Offset.Zero)
                    }) {
                        Text(
                            "${(activeZoom * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF0F172A)
                        )
                    }
                    IconButton(onClick = {
                        val next = (activeZoom + 0.15f).coerceAtMost(3.5f)
                        internalZoom = next
                        onZoomScaleChange?.invoke(next)
                        onViewportTransformChanged(next, panOffset)
                    }) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "تكبير", tint = Color(0xFF334155))
                    }
                }
            }
        }
    }
}

private fun eraseNearPoint(
    x: Float,
    y: Float,
    radius: Float,
    strokes: List<InkStroke>,
    onStrokesChanged: (List<InkStroke>) -> Unit
) {
    val filtered = strokes.filterNot { stroke ->
        stroke.points.any { pt ->
            hypot(pt.x + stroke.offsetX - x, pt.y + stroke.offsetY - y) < radius
        }
    }
    if (filtered.size != strokes.size) {
        onStrokesChanged(filtered)
    }
}

private fun DrawScope.drawPageTemplate(template: PageTemplate, width: Float, height: Float) {
    val lineColor = Color(0xFFDCE3EE)
    val accentLineColor = Color(0xFFFCA5A5)
    val minorGridColor = Color(0xFFEAF0F7)

    when (template) {
        PageTemplate.BLANK -> Unit

        PageTemplate.RULED -> {
            val step = 56f
            var y = step * 1.5f
            while (y < height) {
                drawLine(lineColor, Offset(0f, y), Offset(width, y), strokeWidth = 1.5f)
                y += step
            }
        }

        PageTemplate.RULED_MARGIN -> {
            val step = 56f
            var y = step * 1.5f
            while (y < height) {
                drawLine(lineColor, Offset(0f, y), Offset(width, y), strokeWidth = 1.5f)
                y += step
            }
            val marginX = 120f
            drawLine(accentLineColor, Offset(marginX, 0f), Offset(marginX, height), strokeWidth = 2.5f)
        }

        PageTemplate.GRID -> {
            val step = 48f
            var x = step
            while (x < width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, height), strokeWidth = 1.2f)
                x += step
            }
            var y = step
            while (y < height) {
                drawLine(lineColor, Offset(0f, y), Offset(width, y), strokeWidth = 1.2f)
                y += step
            }
        }

        PageTemplate.DOTS -> {
            val step = 44f
            var y = step
            while (y < height) {
                var x = step
                while (x < width) {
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
            while (y + staffSpacing * 4 < height) {
                for (i in 0..4) {
                    val ly = y + i * staffSpacing
                    drawLine(Color(0xFF64748B), Offset(40f, ly), Offset(width - 40f, ly), strokeWidth = 1.6f)
                }
                y += staffSpacing * 4 + groupGap
            }
        }

        PageTemplate.GRAPH -> {
            val minor = 24f
            val major = 120f
            var x = 0f
            while (x < width) {
                val isMajor = (x % major) < 1f
                drawLine(
                    if (isMajor) Color(0xFF93C5FD) else minorGridColor,
                    Offset(x, 0f),
                    Offset(x, height),
                    strokeWidth = if (isMajor) 2f else 1f
                )
                x += minor
            }
            var y = 0f
            while (y < height) {
                val isMajor = (y % major) < 1f
                drawLine(
                    if (isMajor) Color(0xFF93C5FD) else minorGridColor,
                    Offset(0f, y),
                    Offset(width, y),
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
