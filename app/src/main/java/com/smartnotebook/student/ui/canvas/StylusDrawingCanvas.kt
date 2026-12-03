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
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

const val PAPER_LEFT = 20f
const val PAPER_TOP = 18f

// لوحة الرسم الدقيقة 100% بدعم Xiaomi Smart Pen و 120Hz، وتحريك سلس للأشكال والخطوط والنصوص بدون تعليق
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

    // حالة متفائلة فورية داخل الذاكرة للتحريك والمسح بسرعة 120Hz ثم الحفظ مرة واحدة عند رفع القلم/الإصبع
    var localStrokes by remember { mutableStateOf(strokes) }
    var localTexts by remember { mutableStateOf(textAnnotations) }
    var selectedStrokeId by remember { mutableStateOf<String?>(null) }
    var selectedTextId by remember { mutableStateOf<String?>(null) }
    var activeSelectionDelta by remember { mutableStateOf(Offset.Zero) }
    var eraserDirty by remember { mutableStateOf(false) }
    var isDraggingTextHandle by remember { mutableStateOf(false) }

    var lastDragPaperPos by remember { mutableStateOf(Offset.Zero) }
    var lastStylusEventTime by remember { mutableLongStateOf(0L) }
    val textBoxSizesPx = remember { mutableStateMapOf<String, IntSize>() }

    var internalZoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val activeZoom = zoomScale ?: internalZoom
    val appLayoutDirection = LocalLayoutDirection.current

    LaunchedEffect(strokes, isDrawing) {
        if (!isDrawing) {
            localStrokes = strokes
        }
    }

    LaunchedEffect(textAnnotations, isDrawing, isDraggingTextHandle) {
        if (!isDrawing && !isDraggingTextHandle) {
            localTexts = textAnnotations
        }
    }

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
    val paperLeft = if (isOverlayMode) 0f else PAPER_LEFT
    val paperTop = if (isOverlayMode) 0f else PAPER_TOP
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

    // مزامنة الإزاحة مع تغيّر التكبير من الأزرار العلوية لتبقى الملصقات والنصوص ثابتة فوق الورقة
    LaunchedEffect(activeZoom, viewportSize) {
        val clamped = clampPan(panOffset, activeZoom)
        if (clamped != panOffset) {
            panOffset = clamped
        }
        onViewportTransformChanged(activeZoom, clamped)
    }

    val currentLocalStrokes by rememberUpdatedState(localStrokes)
    val currentLocalTexts by rememberUpdatedState(localTexts)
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
    val currentPaperW by rememberUpdatedState(paperW)
    val currentPaperH by rememberUpdatedState(paperH)
    val currentOnStrokesChanged by rememberUpdatedState(onStrokesChanged)
    val currentOnTextAnnotationsChanged by rememberUpdatedState(onTextAnnotationsChanged)
    val currentOnZoomScaleChange by rememberUpdatedState(onZoomScaleChange)
    val currentOnViewportChanged by rememberUpdatedState(onViewportTransformChanged)

    fun screenToPaper(screen: Offset): Offset {
        val z = currentZoom.coerceAtLeast(0.1f)
        return Offset(
            x = (screen.x - currentPan.x) / z - currentPaperLeft,
            y = (screen.y - currentPan.y) / z - currentPaperTop
        )
    }

    // تغليف منطقة الورقة باتجاه LTR حقيقي ليتطابق Canvas مع absoluteOffset وحركة الإصبع في جميع الاتجاهات
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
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
                                if (isDrawing && !twoFingersUsed) {
                                    when (effectiveTool) {
                                        PenTool.SELECT -> {
                                            if (activeSelectionDelta != Offset.Zero) {
                                                if (selectedStrokeId != null) {
                                                    val committed = currentLocalStrokes.map { s ->
                                                        if (s.id == selectedStrokeId) {
                                                            s.copy(
                                                                offsetX = s.offsetX + activeSelectionDelta.x,
                                                                offsetY = s.offsetY + activeSelectionDelta.y
                                                            )
                                                        } else s
                                                    }
                                                    localStrokes = committed
                                                    currentOnStrokesChanged(committed)
                                                } else if (selectedTextId != null) {
                                                    val maxX = (currentPaperW - 40f).coerceAtLeast(0f)
                                                    val maxY = (currentPaperH - 40f).coerceAtLeast(0f)
                                                    val committed = currentLocalTexts.map { t ->
                                                        if (t.id == selectedTextId) {
                                                            t.copy(
                                                                x = (t.x + activeSelectionDelta.x).coerceIn(0f, maxX),
                                                                y = (t.y + activeSelectionDelta.y).coerceIn(0f, maxY)
                                                            )
                                                        } else t
                                                    }
                                                    localTexts = committed
                                                    currentOnTextAnnotationsChanged(committed)
                                                }
                                            }
                                            activeSelectionDelta = Offset.Zero
                                        }

                                        PenTool.ERASER -> {
                                            if (eraserDirty) {
                                                currentOnStrokesChanged(currentLocalStrokes)
                                            }
                                            eraserDirty = false
                                        }

                                        else -> {
                                            if (activePoints.isNotEmpty()) {
                                                val newStroke = InkStroke(
                                                    id = UUID.randomUUID().toString(),
                                                    tool = effectiveTool,
                                                    color = currentColor,
                                                    baseWidth = currentWidth,
                                                    points = activePoints.toList()
                                                )
                                                val updated = currentLocalStrokes + newStroke
                                                localStrokes = updated
                                                currentOnStrokesChanged(updated)
                                            }
                                        }
                                    }
                                }
                                activePoints.clear()
                                activeSelectionDelta = Offset.Zero
                                eraserDirty = false
                                isDrawing = false
                                strokeVersion++
                                break
                            }

                            // وضع التنقل والتكبير بإصبعين فقط
                            if (pressed.size >= 2) {
                                twoFingersUsed = true
                                activePoints.clear()
                                activeSelectionDelta = Offset.Zero
                                eraserDirty = false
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
                                    val z = currentZoom.coerceAtLeast(0.45f)
                                    val hitRadius = 38f / z

                                    // 1. فحص الخطوط والأشكال الهندسية أولاً على الحواف/المسارات ثم داخل الشكل، وفحص مربعات النص أيضاً
                                    val edgeStrokeHit = currentLocalStrokes.lastOrNull { stroke ->
                                        isPointNearStroke(stroke, paperPt.x, paperPt.y, hitRadius, allowInsideShape = false)
                                    }
                                    val textHit = if (edgeStrokeHit == null) {
                                        currentLocalTexts.lastOrNull { item ->
                                            val measured = textBoxSizesPx[item.id]
                                            val boxW = if (measured != null) {
                                                measured.width / z
                                            } else {
                                                (item.text.length.coerceIn(6, 26) * item.fontSize * 0.68f + 32f)
                                            }
                                            val boxH = if (measured != null) {
                                                measured.height / z
                                            } else {
                                                (item.fontSize * 2.4f + 28f)
                                            }
                                            val pad = 16f / z
                                            paperPt.x in (item.x - pad)..(item.x + boxW + pad) &&
                                                paperPt.y in (item.y - pad)..(item.y + boxH + pad)
                                        }
                                    } else null
                                    val insideShapeHit = if (edgeStrokeHit == null && textHit == null) {
                                        currentLocalStrokes.lastOrNull { stroke ->
                                            isPointNearStroke(stroke, paperPt.x, paperPt.y, hitRadius, allowInsideShape = true)
                                        }
                                    } else null

                                    val chosenStroke = edgeStrokeHit ?: insideShapeHit
                                    selectedStrokeId = chosenStroke?.id
                                    selectedTextId = if (chosenStroke == null) textHit?.id else null
                                    activeSelectionDelta = Offset.Zero
                                    lastDragPaperPos = paperPt
                                    isDrawing = chosenStroke != null || textHit != null
                                    strokeVersion++
                                } else if (resolvedTool == PenTool.ERASER) {
                                    val r = 32f / currentZoom.coerceAtLeast(0.5f)
                                    val filtered = eraseStrokesNearPoint(paperPt.x, paperPt.y, r, currentLocalStrokes)
                                    if (filtered.size != currentLocalStrokes.size) {
                                        localStrokes = filtered
                                        eraserDirty = true
                                        strokeVersion++
                                    }
                                    isDrawing = true
                                } else {
                                    activePoints.clear()
                                    activePoints.add(StrokePoint(paperPt.x, paperPt.y, pVal))
                                    isDrawing = true
                                    strokeVersion++
                                }
                                change.consume()
                            } else {
                                if (effectiveTool == PenTool.SELECT && (selectedStrokeId != null || selectedTextId != null)) {
                                    val dx = paperPt.x - lastDragPaperPos.x
                                    val dy = paperPt.y - lastDragPaperPos.y
                                    lastDragPaperPos = paperPt
                                    activeSelectionDelta += Offset(dx, dy)
                                    strokeVersion++
                                } else if (effectiveTool == PenTool.ERASER) {
                                    val r = 32f / currentZoom.coerceAtLeast(0.5f)
                                    val filtered = eraseStrokesNearPoint(paperPt.x, paperPt.y, r, currentLocalStrokes)
                                    if (filtered.size != currentLocalStrokes.size) {
                                        localStrokes = filtered
                                        eraserDirty = true
                                        strokeVersion++
                                    }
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
                        drawRoundRect(
                            color = Color(0x1C0F172A),
                            topLeft = Offset(paperLeft + 4f, paperTop + 7f),
                            size = Size(paperW, paperH),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                        drawRoundRect(
                            color = Color(backgroundColor),
                            topLeft = Offset(paperLeft, paperTop),
                            size = Size(paperW, paperH),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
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
                                localStrokes.forEach { stroke ->
                                    val isSel = stroke.id == selectedStrokeId
                                    val extra = if (isSel) activeSelectionDelta else Offset.Zero
                                    drawInkStroke(stroke, isSelected = isSel, extraDx = extra.x, extraDy = extra.y)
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
                        localStrokes.forEach { stroke ->
                            val isSel = stroke.id == selectedStrokeId
                            val extra = if (isSel) activeSelectionDelta else Offset.Zero
                            drawInkStroke(stroke, isSelected = isSel, extraDx = extra.x, extraDy = extra.y)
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

            // 2. طبقة النصوص المنسقة مربوطة بإحداثيات الورقة الحقيقية (absoluteOffset) وحفظ سريع بدون فقدان حروف
            localTexts.forEach { item ->
                val isSelected = (isTextLayerActive || activeTool == PenTool.SELECT) && selectedTextId == item.id
                val delta = if (item.id == selectedTextId) activeSelectionDelta else Offset.Zero
                val sx = ((item.x + delta.x + paperLeft) * activeZoom + panOffset.x).roundToInt()
                val sy = ((item.y + delta.y + paperTop) * activeZoom + panOffset.y).roundToInt()

                PaperTextAnnotationItem(
                    item = item,
                    isTextLayerActive = isTextLayerActive,
                    isSelected = isSelected,
                    activeZoom = activeZoom,
                    appLayoutDirection = appLayoutDirection,
                    screenX = sx,
                    screenY = sy,
                    onSizeMeasured = { textBoxSizesPx[item.id] = it },
                    onSelect = { selectedTextId = item.id; selectedStrokeId = null },
                    onDragStart = {
                        isDraggingTextHandle = true
                        selectedTextId = item.id
                        selectedStrokeId = null
                    },
                    onDragDelta = { dragAmount ->
                        val z = currentZoom.coerceAtLeast(0.2f)
                        val maxX = (currentPaperW - 40f).coerceAtLeast(0f)
                        val maxY = (currentPaperH - 40f).coerceAtLeast(0f)
                        localTexts = currentLocalTexts.map { t ->
                            if (t.id == item.id) {
                                t.copy(
                                    x = (t.x + dragAmount.x / z).coerceIn(0f, maxX),
                                    y = (t.y + dragAmount.y / z).coerceIn(0f, maxY)
                                )
                            } else t
                        }
                    },
                    onDragEnd = {
                        isDraggingTextHandle = false
                        currentOnTextAnnotationsChanged(currentLocalTexts)
                    },
                    onCommitText = { newText ->
                        val updated = currentLocalTexts.map { t ->
                            if (t.id == item.id) t.copy(text = newText) else t
                        }
                        localTexts = updated
                        currentOnTextAnnotationsChanged(updated)
                    },
                    onDelete = {
                        val updated = currentLocalTexts.filterNot { it.id == item.id }
                        localTexts = updated
                        if (selectedTextId == item.id) selectedTextId = null
                        currentOnTextAnnotationsChanged(updated)
                    }
                )
            }

            if (showZoomControls) {
                CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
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
    }
}

@Composable
private fun PaperTextAnnotationItem(
    item: TextAnnotation,
    isTextLayerActive: Boolean,
    isSelected: Boolean,
    activeZoom: Float,
    appLayoutDirection: LayoutDirection,
    screenX: Int,
    screenY: Int,
    onSizeMeasured: (IntSize) -> Unit,
    onSelect: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onCommitText: (String) -> Unit,
    onDelete: () -> Unit
) {
    var draftText by remember(item.id) { mutableStateOf(item.text) }
    var isFocused by remember(item.id) { mutableStateOf(false) }
    var isDeleted by remember(item.id) { mutableStateOf(false) }

    val latestItemText by rememberUpdatedState(item.text)
    val latestOnCommit by rememberUpdatedState(onCommitText)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    // تحديث المسودة فقط عندما لا يكون المستخدم يكتب فيها حالياً لمنع حذف أي حرف أثناء الكتابة السريعة
    LaunchedEffect(item.text) {
        if (!isFocused && !isDeleted && item.text != draftText) {
            draftText = item.text
        }
    }

    LaunchedEffect(draftText, isFocused, isDeleted) {
        if (isFocused && !isDeleted && draftText != latestItemText) {
            delay(320)
            latestOnCommit(draftText)
        }
    }

    DisposableEffect(item.id) {
        onDispose {
            if (!isDeleted && draftText != latestItemText) {
                latestOnCommit(draftText)
            }
        }
    }

    val scaledFontSp = (item.fontSize * activeZoom).coerceIn(8f, 64f).sp
    val scaledPad = (6f * activeZoom).coerceIn(3f, 14f).dp
    val scaledMinW = (110f * activeZoom).coerceIn(60f, 360f).dp
    val scaledMaxW = (320f * activeZoom).coerceIn(160f, 900f).dp

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Column(
            modifier = Modifier
                .absoluteOffset { IntOffset(screenX, screenY) }
                .onSizeChanged(onSizeMeasured)
                .widthIn(min = scaledMinW, max = scaledMaxW)
                .then(
                    if (isTextLayerActive || isSelected) {
                        Modifier
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) Color(0xFF0284C7) else Color(0x660284C7),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .background(Color(0xF2FFFFFF), RoundedCornerShape(10.dp))
                    } else Modifier
                )
                .padding(scaledPad)
        ) {
            if (isTextLayerActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .pointerInput(item.id) {
                            detectDragGestures(
                                onDragStart = { latestOnDragStart() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    latestOnDragDelta(dragAmount)
                                },
                                onDragEnd = { latestOnDragEnd() },
                                onDragCancel = { latestOnDragEnd() }
                            )
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = "تحريك النص",
                            tint = Color(0xFF475569),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "تحريك",
                            fontSize = 10.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    IconButton(
                        onClick = {
                            isDeleted = true
                            onDelete()
                        },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "حذف",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            if (isTextLayerActive) {
                BasicTextField(
                    value = draftText,
                    onValueChange = { updated ->
                        onSelect()
                        draftText = updated
                    },
                    cursorBrush = SolidColor(Color(0xFF0284C7)),
                    textStyle = TextStyle(
                        color = Color(item.color),
                        fontSize = scaledFontSp,
                        fontWeight = if (item.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (item.isItalic) FontStyle.Italic else FontStyle.Normal
                    ),
                    modifier = Modifier.onFocusChanged { focusState ->
                        val nowFocused = focusState.isFocused
                        if (nowFocused) onSelect()
                        if (isFocused && !nowFocused && draftText != latestItemText) {
                            latestOnCommit(draftText)
                        }
                        isFocused = nowFocused
                    },
                    decorationBox = { innerTextField ->
                        Box {
                            if (draftText.isEmpty()) {
                                Text(
                                    text = "اكتب ملاحظتك هنا...",
                                    color = Color(0xFF94A3B8),
                                    fontSize = scaledFontSp
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            } else if (draftText.isNotBlank()) {
                Text(
                    text = draftText,
                    color = Color(item.color),
                    fontSize = scaledFontSp,
                    fontWeight = if (item.isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (item.isItalic) FontStyle.Italic else FontStyle.Normal
                )
            }
        }
    }
}

private fun distToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val lenSq = dx * dx + dy * dy
    if (lenSq < 0.0001f) return hypot(px - x1, py - y1)
    val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
    val projX = x1 + t * dx
    val projY = y1 + t * dy
    return hypot(px - projX, py - projY)
}

private fun isPointNearStroke(
    stroke: InkStroke,
    px: Float,
    py: Float,
    hitRadius: Float,
    allowInsideShape: Boolean
): Boolean {
    if (stroke.points.isEmpty()) return false
    val qx = px - stroke.offsetX
    val qy = py - stroke.offsetY
    val r = hitRadius + stroke.baseWidth * 0.6f
    val first = stroke.points.first()
    val last = stroke.points.last()

    return when (stroke.tool) {
        PenTool.LINE, PenTool.ARROW -> {
            distToSegment(qx, qy, first.x, first.y, last.x, last.y) <= r
        }

        PenTool.RECTANGLE -> {
            val left = minOf(first.x, last.x)
            val right = maxOf(first.x, last.x)
            val top = minOf(first.y, last.y)
            val bottom = maxOf(first.y, last.y)
            if (allowInsideShape) {
                qx in (left - r)..(right + r) && qy in (top - r)..(bottom + r)
            } else {
                distToSegment(qx, qy, left, top, right, top) <= r ||
                    distToSegment(qx, qy, right, top, right, bottom) <= r ||
                    distToSegment(qx, qy, right, bottom, left, bottom) <= r ||
                    distToSegment(qx, qy, left, bottom, left, top) <= r
            }
        }

        PenTool.CIRCLE -> {
            val cx = (first.x + last.x) * 0.5f
            val cy = (first.y + last.y) * 0.5f
            val rx = (abs(last.x - first.x) * 0.5f).coerceAtLeast(4f)
            val ry = (abs(last.y - first.y) * 0.5f).coerceAtLeast(4f)
            val normOuter = ((qx - cx) / (rx + r)).let { it * it } + ((qy - cy) / (ry + r)).let { it * it }
            if (allowInsideShape) {
                normOuter <= 1f
            } else {
                val irx = (rx - r).coerceAtLeast(0.5f)
                val iry = (ry - r).coerceAtLeast(0.5f)
                val normInner = if (rx > r && ry > r) {
                    ((qx - cx) / irx).let { it * it } + ((qy - cy) / iry).let { it * it }
                } else 0f
                normOuter <= 1f && normInner >= 1f
            }
        }

        else -> {
            if (stroke.points.size == 1) {
                hypot(qx - first.x, qy - first.y) <= r
            } else {
                (0 until stroke.points.lastIndex).any { i ->
                    val p0 = stroke.points[i]
                    val p1 = stroke.points[i + 1]
                    distToSegment(qx, qy, p0.x, p0.y, p1.x, p1.y) <= r
                }
            }
        }
    }
}

private fun eraseStrokesNearPoint(
    x: Float,
    y: Float,
    radius: Float,
    strokes: List<InkStroke>
): List<InkStroke> {
    return strokes.filterNot { stroke ->
        isPointNearStroke(stroke, x, y, radius, allowInsideShape = false)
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

private fun DrawScope.drawInkStroke(
    stroke: InkStroke,
    isSelected: Boolean,
    extraDx: Float = 0f,
    extraDy: Float = 0f
) {
    if (stroke.points.isEmpty()) return
    val baseColor = if (isSelected) Color(0xFF0284C7) else Color(stroke.color)
    val dx = stroke.offsetX + extraDx
    val dy = stroke.offsetY + extraDy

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
