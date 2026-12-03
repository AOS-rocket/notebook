package com.smartnotebook.student.ui.canvas

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

const val PAPER_LEFT = 20f
const val PAPER_TOP = 18f

// لوحة الرسم الدقيقة 100% بدعم Xiaomi Smart Pen و 120Hz، وتحريك سلس للأشكال والخطوط والنصوص والصور النظيفة بدون حواف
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
    eraserMode: EraserMode = EraserMode.PARTIAL,
    selectMode: SelectMode = SelectMode.LASSO,
    stabilizerLevel: Int = 0,
    colorSelectTick: Int = 0,
    onStrokesChanged: (List<InkStroke>) -> Unit,
    onTextAnnotationsChanged: (List<TextAnnotation>) -> Unit,
    modifier: Modifier = Modifier,
    imageAnnotations: List<ImageAnnotation> = emptyList(),
    onImageAnnotationsChanged: (List<ImageAnnotation>) -> Unit = {},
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
    var localImages by remember { mutableStateOf(imageAnnotations) }
    var prevImageCount by remember { mutableIntStateOf(imageAnnotations.size) }

    var selectedStrokeIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTextIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedImageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val lassoPoints = remember { mutableStateListOf<Offset>() }
    var isDrawingLasso by remember { mutableStateOf(false) }
    var isDraggingSelection by remember { mutableStateOf(false) }
    var activeSelectionDelta by remember { mutableStateOf(Offset.Zero) }
    var eraserDirty by remember { mutableStateOf(false) }
    var isDraggingTextHandle by remember { mutableStateOf(false) }
    var isDraggingImageHandle by remember { mutableStateOf(false) }

    var lastDragPaperPos by remember { mutableStateOf(Offset.Zero) }
    var stabilizedPaperPos by remember { mutableStateOf(Offset.Zero) }
    var rawStylusPaperPos by remember { mutableStateOf(Offset.Zero) }
    var lastStylusEventTime by remember { mutableLongStateOf(0L) }
    val textBoxSizesPx = remember { mutableStateMapOf<String, IntSize>() }

    var internalZoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val activeZoom = zoomScale ?: internalZoom
    val appLayoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    LaunchedEffect(activeTool, isTextLayerActive) {
        if (activeTool != PenTool.SELECT) {
            selectedStrokeIds = emptySet()
            selectedImageIds = emptySet()
            lassoPoints.clear()
            isDrawingLasso = false
            isDraggingSelection = false
        }
        if (!isTextLayerActive && activeTool != PenTool.SELECT) {
            selectedTextIds = emptySet()
        }
    }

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

    LaunchedEffect(imageAnnotations, isDrawing, isDraggingImageHandle) {
        if (!isDrawing && !isDraggingImageHandle) {
            if (imageAnnotations.size > prevImageCount && imageAnnotations.isNotEmpty()) {
                selectedImageIds = setOf(imageAnnotations.last().id)
                selectedStrokeIds = emptySet()
                selectedTextIds = emptySet()
            }
            prevImageCount = imageAnnotations.size
            localImages = imageAnnotations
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

    // مزامنة الإزاحة مع تغيّر التكبير من الأزرار العلوية لتبقى الملصقات والنصوص والصور ثابتة فوق الورقة
    LaunchedEffect(activeZoom, viewportSize) {
        val clamped = clampPan(panOffset, activeZoom)
        if (clamped != panOffset) {
            panOffset = clamped
        }
        onViewportTransformChanged(activeZoom, clamped)
    }

    LaunchedEffect(colorSelectTick) {
        if (colorSelectTick > 0 && isTextLayerActive && selectedTextIds.isNotEmpty()) {
            val updated = localTexts.map { t ->
                if (t.id in selectedTextIds) t.copy(color = activeColor) else t
            }
            if (updated != localTexts) {
                localTexts = updated
                onTextAnnotationsChanged(updated)
            }
        }
    }

    val currentLocalStrokes by rememberUpdatedState(localStrokes)
    val currentLocalTexts by rememberUpdatedState(localTexts)
    val currentLocalImages by rememberUpdatedState(localImages)
    val currentTool by rememberUpdatedState(activeTool)
    val currentEraserMode by rememberUpdatedState(eraserMode)
    val currentSelectMode by rememberUpdatedState(selectMode)
    val currentStabilizer by rememberUpdatedState(stabilizerLevel)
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
    val currentDensity by rememberUpdatedState(density.density)
    val currentOnStrokesChanged by rememberUpdatedState(onStrokesChanged)
    val currentOnTextAnnotationsChanged by rememberUpdatedState(onTextAnnotationsChanged)
    val currentOnImageAnnotationsChanged by rememberUpdatedState(onImageAnnotationsChanged)
    val currentOnZoomScaleChange by rememberUpdatedState(onZoomScaleChange)
    val currentOnViewportChanged by rememberUpdatedState(onViewportTransformChanged)

    fun screenToPaper(screen: Offset): Offset {
        val z = currentZoom.coerceAtLeast(0.1f)
        return Offset(
            x = (screen.x - currentPan.x) / z - currentPaperLeft,
            y = (screen.y - currentPan.y) / z - currentPaperTop
        )
    }

    fun computeSelectionBounds(delta: Offset = activeSelectionDelta): Rect? {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var hasAny = false

        fun expand(l: Float, t: Float, r: Float, b: Float) {
            hasAny = true
            if (l < minX) minX = l
            if (t < minY) minY = t
            if (r > maxX) maxX = r
            if (b > maxY) maxY = b
        }

        currentLocalStrokes.forEach { stroke ->
            if (stroke.id in selectedStrokeIds) {
                strokeBoundingRect(stroke, delta.x, delta.y)?.let { rect ->
                    expand(rect.left, rect.top, rect.right, rect.bottom)
                }
            }
        }
        currentLocalTexts.forEach { item ->
            if (item.id in selectedTextIds) {
                val measured = textBoxSizesPx[item.id]
                val w = measured?.width?.toFloat() ?: (item.boxWidth * currentDensity)
                val h = measured?.height?.toFloat() ?: (item.fontSize * currentDensity * 2.4f)
                expand(item.x + delta.x, item.y + delta.y, item.x + delta.x + w, item.y + delta.y + h)
            }
        }
        currentLocalImages.forEach { img ->
            if (img.id in selectedImageIds) {
                val w = img.width * currentDensity
                val h = img.height * currentDensity
                expand(img.x + delta.x, img.y + delta.y, img.x + delta.x + w, img.y + delta.y + h)
            }
        }

        return if (hasAny) Rect(minX, minY, maxX, maxY) else null
    }

    fun performSingleTapPick(pt: Offset) {
        val z = currentZoom.coerceAtLeast(0.45f)
        val hitRadius = 38f / z
        val edgeStrokeHit = currentLocalStrokes.lastOrNull { stroke ->
            isPointNearStroke(stroke, pt.x, pt.y, hitRadius, allowInsideShape = false)
        }
        val textHit = if (edgeStrokeHit == null) {
            currentLocalTexts.lastOrNull { item ->
                val measured = textBoxSizesPx[item.id]
                val boxW = measured?.width?.toFloat() ?: (item.boxWidth * currentDensity)
                val boxH = measured?.height?.toFloat() ?: (item.fontSize * currentDensity * 2.5f)
                val pad = 16f / z
                pt.x in (item.x - pad)..(item.x + boxW + pad) &&
                    pt.y in (item.y - pad)..(item.y + boxH + pad)
            }
        } else null
        val insideShapeHit = if (edgeStrokeHit == null && textHit == null) {
            currentLocalStrokes.lastOrNull { stroke ->
                isPointNearStroke(stroke, pt.x, pt.y, hitRadius, allowInsideShape = true)
            }
        } else null
        val imageHit = if (edgeStrokeHit == null && textHit == null && insideShapeHit == null) {
            val cornerGuard = 30f * currentDensity / z
            currentLocalImages.lastOrNull { img ->
                val wPx = img.width * currentDensity
                val hPx = img.height * currentDensity
                val pad = 10f / z
                val onSelectedCorner = (img.id in selectedImageIds) && (
                    hypot(pt.x - (img.x + wPx), pt.y - (img.y + hPx)) <= cornerGuard ||
                        hypot(pt.x - img.x, pt.y - img.y) <= cornerGuard * 0.85f
                    )
                !onSelectedCorner &&
                    pt.x in (img.x - pad)..(img.x + wPx + pad) &&
                    pt.y in (img.y - pad)..(img.y + hPx + pad)
            }
        } else null

        val chosenStroke = edgeStrokeHit ?: insideShapeHit
        selectedStrokeIds = if (chosenStroke != null) setOf(chosenStroke.id) else emptySet()
        selectedTextIds = if (chosenStroke == null && textHit != null) setOf(textHit.id) else emptySet()
        selectedImageIds = if (chosenStroke == null && textHit == null && imageHit != null) setOf(imageHit.id) else emptySet()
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
                                            if (isDrawingLasso) {
                                                val z = currentZoom.coerceAtLeast(0.45f)
                                                var pathLen = 0f
                                                for (i in 0 until lassoPoints.lastIndex) {
                                                    pathLen += hypot(
                                                        lassoPoints[i + 1].x - lassoPoints[i].x,
                                                        lassoPoints[i + 1].y - lassoPoints[i].y
                                                    )
                                                }
                                                if (pathLen < 18f / z && lassoPoints.isNotEmpty()) {
                                                    performSingleTapPick(lassoPoints.first())
                                                } else if (lassoPoints.size >= 3) {
                                                    val poly = lassoPoints.toList()
                                                    var minX = Float.POSITIVE_INFINITY
                                                    var minY = Float.POSITIVE_INFINITY
                                                    var maxX = Float.NEGATIVE_INFINITY
                                                    var maxY = Float.NEGATIVE_INFINITY
                                                    poly.forEach { p ->
                                                        if (p.x < minX) minX = p.x
                                                        if (p.y < minY) minY = p.y
                                                        if (p.x > maxX) maxX = p.x
                                                        if (p.y > maxY) maxY = p.y
                                                    }
                                                    val polyBounds = Rect(minX, minY, maxX, maxY)
                                                    selectedStrokeIds = currentLocalStrokes
                                                        .filter { doesStrokeIntersectLasso(it, poly, polyBounds) }
                                                        .map { it.id }
                                                        .toSet()
                                                    selectedTextIds = currentLocalTexts
                                                        .filter { item ->
                                                            val measured = textBoxSizesPx[item.id]
                                                            val w = measured?.width?.toFloat() ?: (item.boxWidth * currentDensity)
                                                            val h = measured?.height?.toFloat() ?: (item.fontSize * currentDensity * 2.4f)
                                                            rectTouchesLasso(Rect(item.x, item.y, item.x + w, item.y + h), poly, polyBounds)
                                                        }
                                                        .map { it.id }
                                                        .toSet()
                                                    selectedImageIds = currentLocalImages
                                                        .filter { img ->
                                                            val w = img.width * currentDensity
                                                            val h = img.height * currentDensity
                                                            rectTouchesLasso(Rect(img.x, img.y, img.x + w, img.y + h), poly, polyBounds)
                                                        }
                                                        .map { it.id }
                                                        .toSet()
                                                }
                                                lassoPoints.clear()
                                                isDrawingLasso = false
                                            } else if (isDraggingSelection && activeSelectionDelta != Offset.Zero) {
                                                if (selectedStrokeIds.isNotEmpty()) {
                                                    val committed = currentLocalStrokes.map { s ->
                                                        if (s.id in selectedStrokeIds) {
                                                            s.copy(
                                                                offsetX = s.offsetX + activeSelectionDelta.x,
                                                                offsetY = s.offsetY + activeSelectionDelta.y
                                                            )
                                                        } else s
                                                    }
                                                    localStrokes = committed
                                                    currentOnStrokesChanged(committed)
                                                }
                                                if (selectedTextIds.isNotEmpty()) {
                                                    val maxX = (currentPaperW - 40f).coerceAtLeast(0f)
                                                    val maxY = (currentPaperH - 40f).coerceAtLeast(0f)
                                                    val committed = currentLocalTexts.map { t ->
                                                        if (t.id in selectedTextIds) {
                                                            t.copy(
                                                                x = (t.x + activeSelectionDelta.x).coerceIn(0f, maxX),
                                                                y = (t.y + activeSelectionDelta.y).coerceIn(0f, maxY)
                                                            )
                                                        } else t
                                                    }
                                                    localTexts = committed
                                                    currentOnTextAnnotationsChanged(committed)
                                                }
                                                if (selectedImageIds.isNotEmpty()) {
                                                    val maxX = (currentPaperW - 40f).coerceAtLeast(0f)
                                                    val maxY = (currentPaperH - 40f).coerceAtLeast(0f)
                                                    val committed = currentLocalImages.map { img ->
                                                        if (img.id in selectedImageIds) {
                                                            img.copy(
                                                                x = (img.x + activeSelectionDelta.x).coerceIn(0f, maxX),
                                                                y = (img.y + activeSelectionDelta.y).coerceIn(0f, maxY)
                                                            )
                                                        } else img
                                                    }
                                                    localImages = committed
                                                    currentOnImageAnnotationsChanged(committed)
                                                }
                                            }
                                            activeSelectionDelta = Offset.Zero
                                            isDraggingSelection = false
                                            isDrawingLasso = false
                                        }

                                        PenTool.ERASER -> {
                                            if (eraserDirty) {
                                                currentOnStrokesChanged(currentLocalStrokes)
                                            }
                                            eraserDirty = false
                                        }

                                        else -> {
                                            if (activePoints.isNotEmpty()) {
                                                val isFreehand = effectiveTool == PenTool.PEN ||
                                                    effectiveTool == PenTool.PENCIL ||
                                                    effectiveTool == PenTool.HIGHLIGHTER
                                                val finalPoints = if (isFreehand && currentStabilizer > 0 && activePoints.size >= 3) {
                                                    val pts = activePoints.toMutableList()
                                                    val endPt = pts.last()
                                                    val gap = hypot(rawStylusPaperPos.x - endPt.x, rawStylusPaperPos.y - endPt.y)
                                                    if (gap > 2.5f) {
                                                        pts.add(
                                                            StrokePoint(
                                                                x = endPt.x + (rawStylusPaperPos.x - endPt.x) * 0.45f,
                                                                y = endPt.y + (rawStylusPaperPos.y - endPt.y) * 0.45f,
                                                                pressure = endPt.pressure
                                                            )
                                                        )
                                                    }
                                                    if (currentStabilizer >= 2) smoothStrokePoints(pts) else pts
                                                } else {
                                                    activePoints.toList()
                                                }
                                                val newStroke = InkStroke(
                                                    id = UUID.randomUUID().toString(),
                                                    tool = effectiveTool,
                                                    color = currentColor,
                                                    baseWidth = currentWidth,
                                                    points = finalPoints
                                                )
                                                val updated = currentLocalStrokes + newStroke
                                                localStrokes = updated
                                                currentOnStrokesChanged(updated)
                                            }
                                        }
                                    }
                                }
                                activePoints.clear()
                                lassoPoints.clear()
                                isDrawingLasso = false
                                isDraggingSelection = false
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

                            if (currentTextActive || isDraggingImageHandle || isDraggingTextHandle || pressed.all { it.isConsumed }) {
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
                                    if (currentSelectMode == SelectMode.LASSO) {
                                        val existingBounds = computeSelectionBounds(Offset.Zero)
                                        if (existingBounds != null && existingBounds.inflate(18f / z).contains(paperPt)) {
                                            isDraggingSelection = true
                                            isDrawingLasso = false
                                            activeSelectionDelta = Offset.Zero
                                            lastDragPaperPos = paperPt
                                            isDrawing = true
                                        } else {
                                            selectedStrokeIds = emptySet()
                                            selectedTextIds = emptySet()
                                            selectedImageIds = emptySet()
                                            lassoPoints.clear()
                                            lassoPoints.add(paperPt)
                                            isDrawingLasso = true
                                            isDraggingSelection = false
                                            activeSelectionDelta = Offset.Zero
                                            isDrawing = true
                                        }
                                    } else {
                                        performSingleTapPick(paperPt)
                                        isDraggingSelection = selectedStrokeIds.isNotEmpty() ||
                                            selectedTextIds.isNotEmpty() ||
                                            selectedImageIds.isNotEmpty()
                                        isDrawingLasso = false
                                        activeSelectionDelta = Offset.Zero
                                        lastDragPaperPos = paperPt
                                        isDrawing = isDraggingSelection
                                    }
                                    strokeVersion++
                                } else if (resolvedTool == PenTool.ERASER) {
                                    val r = ((currentWidth * 2.8f).coerceIn(18f, 68f)) / currentZoom.coerceAtLeast(0.5f)
                                    val updated = if (currentEraserMode == EraserMode.PARTIAL) {
                                        partiallyEraseStrokesNearPoint(paperPt.x, paperPt.y, r, currentLocalStrokes)
                                    } else {
                                        eraseStrokesNearPoint(paperPt.x, paperPt.y, r, currentLocalStrokes)
                                    }
                                    if (updated != currentLocalStrokes) {
                                        localStrokes = updated
                                        eraserDirty = true
                                        strokeVersion++
                                    }
                                    isDrawing = true
                                } else {
                                    activePoints.clear()
                                    stabilizedPaperPos = paperPt
                                    rawStylusPaperPos = paperPt
                                    activePoints.add(StrokePoint(paperPt.x, paperPt.y, pVal))
                                    isDrawing = true
                                    strokeVersion++
                                }
                                change.consume()
                            } else {
                                if (effectiveTool == PenTool.SELECT) {
                                    if (isDrawingLasso) {
                                        val minStep = 3f / currentZoom.coerceAtLeast(0.5f)
                                        change.historical.forEach { hist ->
                                            val hp = screenToPaper(hist.position)
                                            val lastLp = lassoPoints.lastOrNull()
                                            if (lastLp == null || hypot(hp.x - lastLp.x, hp.y - lastLp.y) >= minStep) {
                                                lassoPoints.add(hp)
                                            }
                                        }
                                        val lastLp = lassoPoints.lastOrNull()
                                        if (lastLp == null || hypot(paperPt.x - lastLp.x, paperPt.y - lastLp.y) >= minStep) {
                                            lassoPoints.add(paperPt)
                                        }
                                        strokeVersion++
                                    } else if (isDraggingSelection) {
                                        val dx = paperPt.x - lastDragPaperPos.x
                                        val dy = paperPt.y - lastDragPaperPos.y
                                        lastDragPaperPos = paperPt
                                        activeSelectionDelta += Offset(dx, dy)
                                        strokeVersion++
                                    }
                                } else if (effectiveTool == PenTool.ERASER) {
                                    val r = ((currentWidth * 2.8f).coerceIn(18f, 68f)) / currentZoom.coerceAtLeast(0.5f)
                                    val updated = if (currentEraserMode == EraserMode.PARTIAL) {
                                        partiallyEraseStrokesNearPoint(paperPt.x, paperPt.y, r, currentLocalStrokes)
                                    } else {
                                        eraseStrokesNearPoint(paperPt.x, paperPt.y, r, currentLocalStrokes)
                                    }
                                    if (updated != currentLocalStrokes) {
                                        localStrokes = updated
                                        eraserDirty = true
                                        strokeVersion++
                                    }
                                } else {
                                    val isFreehand = effectiveTool == PenTool.PEN ||
                                        effectiveTool == PenTool.PENCIL ||
                                        effectiveTool == PenTool.HIGHLIGHTER
                                    val stab = currentStabilizer
                                    fun appendSample(samplePt: Offset) {
                                        rawStylusPaperPos = samplePt
                                        if (isFreehand && stab > 0) {
                                            val alpha = (1f / (1f + stab * 0.95f)).coerceIn(0.08f, 1f)
                                            val nextX = stabilizedPaperPos.x + (samplePt.x - stabilizedPaperPos.x) * alpha
                                            val nextY = stabilizedPaperPos.y + (samplePt.y - stabilizedPaperPos.y) * alpha
                                            stabilizedPaperPos = Offset(nextX, nextY)
                                            val lastPt = activePoints.lastOrNull()
                                            if (lastPt == null || hypot(nextX - lastPt.x, nextY - lastPt.y) >= 1.2f) {
                                                val prevP = lastPt?.pressure ?: pVal
                                                val smoothP = prevP + (pVal - prevP) * (alpha * 1.4f).coerceAtMost(1f)
                                                activePoints.add(StrokePoint(nextX, nextY, smoothP))
                                            }
                                        } else {
                                            val lastPt = activePoints.lastOrNull()
                                            if (lastPt == null || hypot(samplePt.x - lastPt.x, samplePt.y - lastPt.y) >= 0.5f) {
                                                activePoints.add(StrokePoint(samplePt.x, samplePt.y, pVal))
                                            }
                                        }
                                    }
                                    change.historical.forEach { hist ->
                                        appendSample(screenToPaper(hist.position))
                                    }
                                    appendSample(paperPt)
                                    strokeVersion++
                                }
                                change.consume()
                            }
                        }
                    }
                }
        ) {
            // 1. طبقة خلفية الورقة والقالب (أسفل الصور والرسومات)
            Canvas(modifier = Modifier.fillMaxSize()) {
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
                            color = Color(0xFF94A3B8),
                            topLeft = Offset(paperLeft, paperTop),
                            size = Size(paperW, paperH),
                            cornerRadius = CornerRadius(14f, 14f),
                            style = Stroke(width = 2.4f)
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
                            }
                        }
                    }
                }
            }

            // 2. طبقة الصور النظيفة بدون أي حواف أو إطارات (تُظهر حدود التحديد فقط عند استخدام أداة التحريك)
            localImages.forEach { img ->
                val isSelected = activeTool == PenTool.SELECT && (img.id in selectedImageIds)
                val delta = if (img.id in selectedImageIds) activeSelectionDelta else Offset.Zero
                val sx = ((img.x + delta.x + paperLeft) * activeZoom + panOffset.x).roundToInt()
                val sy = ((img.y + delta.y + paperTop) * activeZoom + panOffset.y).roundToInt()

                PaperImageAnnotationItem(
                    item = img,
                    isSelected = isSelected,
                    activeZoom = activeZoom,
                    screenX = sx,
                    screenY = sy
                )
            }

            // 3. طبقة الحبر والأشكال + تحديد الحبل وصندوق التحديد الجماعي
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_VARIABLE")
                val renderTick = strokeVersion

                withTransform({
                    translate(left = panOffset.x, top = panOffset.y)
                    scale(scaleX = activeZoom, scaleY = activeZoom, pivot = Offset.Zero)
                }) {
                    if (!isOverlayMode) {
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
                                localStrokes.forEach { stroke ->
                                    val isSel = stroke.id in selectedStrokeIds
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
                                    val isFreehand = effectiveTool == PenTool.PEN ||
                                        effectiveTool == PenTool.PENCIL ||
                                        effectiveTool == PenTool.HIGHLIGHTER
                                    if (isDrawing && stabilizerLevel > 0 && isFreehand) {
                                        drawLine(
                                            color = Color(0x880284C7),
                                            start = stabilizedPaperPos,
                                            end = rawStylusPaperPos,
                                            strokeWidth = 1.6f / activeZoom.coerceAtLeast(0.5f)
                                        )
                                        drawCircle(
                                            color = Color(0xAA0284C7),
                                            radius = 5f / activeZoom.coerceAtLeast(0.5f),
                                            center = rawStylusPaperPos,
                                            style = Stroke(width = 1.6f / activeZoom.coerceAtLeast(0.5f))
                                        )
                                    }
                                }
                                if (isDrawingLasso && lassoPoints.size >= 2) {
                                    val z = activeZoom.coerceAtLeast(0.45f)
                                    val lassoPath = Path().apply {
                                        moveTo(lassoPoints.first().x, lassoPoints.first().y)
                                        for (i in 1 until lassoPoints.size) {
                                            lineTo(lassoPoints[i].x, lassoPoints[i].y)
                                        }
                                        close()
                                    }
                                    drawPath(lassoPath, color = Color(0x182563EB), style = Fill)
                                    drawPath(
                                        lassoPath,
                                        color = Color(0xFF2563EB),
                                        style = Stroke(
                                            width = 2.2f / z,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f / z, 8f / z), 0f)
                                        )
                                    )
                                }
                                if (!isTextLayerActive && activeTool == PenTool.SELECT && !isDrawingLasso) {
                                    val onlySingleImage = selectedImageIds.size == 1 &&
                                        selectedStrokeIds.isEmpty() &&
                                        selectedTextIds.isEmpty()
                                    if (!onlySingleImage) {
                                        computeSelectionBounds()?.let { b ->
                                            val z = activeZoom.coerceAtLeast(0.45f)
                                            val pad = 8f / z
                                            drawRoundRect(
                                                color = Color(0xFF0284C7),
                                                topLeft = Offset(b.left - pad, b.top - pad),
                                                size = Size(b.width + pad * 2f, b.height + pad * 2f),
                                                cornerRadius = CornerRadius(8f / z, 8f / z),
                                                style = Stroke(
                                                    width = 1.8f / z,
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f / z, 7f / z), 0f)
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        localStrokes.forEach { stroke ->
                            val isSel = stroke.id in selectedStrokeIds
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

            // 3.5 شريط إجراءات التحديد الجماعي بالحبل (حذف المحدد / إلغاء) أو مقابض تكبير وحذف الصورة المنفردة
            if (!isTextLayerActive && activeTool == PenTool.SELECT && !isDrawingLasso) {
                val totalSelected = selectedStrokeIds.size + selectedTextIds.size + selectedImageIds.size
                val onlySingleImage = selectedImageIds.size == 1 &&
                    selectedStrokeIds.isEmpty() &&
                    selectedTextIds.isEmpty()

                if (totalSelected > 0 && !onlySingleImage) {
                    computeSelectionBounds()?.let { b ->
                        val pillX = ((b.left + paperLeft) * activeZoom + panOffset.x).coerceAtLeast(12f)
                        val rawPillY = (b.top + paperTop) * activeZoom + panOffset.y - with(density) { 44.dp.toPx() }
                        val pillY = if (rawPillY >= 8f) rawPillY else (b.bottom + paperTop) * activeZoom + panOffset.y + 8f
                        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                            Surface(
                                color = Color(0xEB0F172A),
                                shape = RoundedCornerShape(10.dp),
                                shadowElevation = 4.dp,
                                modifier = Modifier.absoluteOffset { IntOffset(pillX.roundToInt(), pillY.roundToInt()) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "محدد ($totalSelected) — اسحب للتحريك",
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 11.sp
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFFDC2626))
                                            .pointerInput(selectedStrokeIds, selectedTextIds, selectedImageIds) {
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    down.consume()
                                                    val up = waitForUpOrCancellation()
                                                    if (up != null) {
                                                        up.consume()
                                                        if (selectedStrokeIds.isNotEmpty()) {
                                                            val nextStrokes = currentLocalStrokes.filterNot { it.id in selectedStrokeIds }
                                                            localStrokes = nextStrokes
                                                            currentOnStrokesChanged(nextStrokes)
                                                        }
                                                        if (selectedTextIds.isNotEmpty()) {
                                                            val nextTexts = currentLocalTexts.filterNot { it.id in selectedTextIds }
                                                            localTexts = nextTexts
                                                            currentOnTextAnnotationsChanged(nextTexts)
                                                        }
                                                        if (selectedImageIds.isNotEmpty()) {
                                                            val nextImgs = currentLocalImages.filterNot { it.id in selectedImageIds }
                                                            localImages = nextImgs
                                                            currentOnImageAnnotationsChanged(nextImgs)
                                                        }
                                                        selectedStrokeIds = emptySet()
                                                        selectedTextIds = emptySet()
                                                        selectedImageIds = emptySet()
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text("حذف", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF334155))
                                            .pointerInput(Unit) {
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    down.consume()
                                                    val up = waitForUpOrCancellation()
                                                    if (up != null) {
                                                        up.consume()
                                                        selectedStrokeIds = emptySet()
                                                        selectedTextIds = emptySet()
                                                        selectedImageIds = emptySet()
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text("إلغاء", color = Color.White, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (onlySingleImage) {
                    val singleImgId = selectedImageIds.first()
                    localImages.firstOrNull { it.id == singleImgId }?.let { selImg ->
                        val delta = activeSelectionDelta
                        val imgLeftPx = (selImg.x + delta.x + paperLeft) * activeZoom + panOffset.x
                        val imgTopPx = (selImg.y + delta.y + paperTop) * activeZoom + panOffset.y
                        val imgRightPx = imgLeftPx + selImg.width * density.density * activeZoom
                        val imgBottomPx = imgTopPx + selImg.height * density.density * activeZoom

                        val delHitHalf = with(density) { 24.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .absoluteOffset {
                                    IntOffset((imgLeftPx - delHitHalf).roundToInt(), (imgTopPx - delHitHalf).roundToInt())
                                }
                                .size(48.dp)
                                .pointerInput(selImg.id) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        val up = waitForUpOrCancellation()
                                        if (up != null) {
                                            up.consume()
                                            val updated = currentLocalImages.filterNot { it.id == selImg.id }
                                            localImages = updated
                                            selectedImageIds = emptySet()
                                            currentOnImageAnnotationsChanged(updated)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFDC2626))
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "حذف الصورة",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        val resHitHalf = with(density) { 28.dp.toPx() }
                        val curResHandleX by rememberUpdatedState(imgRightPx - resHitHalf)
                        val curResHandleY by rememberUpdatedState(imgBottomPx - resHitHalf)
                        Box(
                            modifier = Modifier
                                .absoluteOffset {
                                    IntOffset(curResHandleX.roundToInt(), curResHandleY.roundToInt())
                                }
                                .size(56.dp)
                                .pointerInput(selImg.id) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        isDraggingImageHandle = true
                                        val startParentPos = Offset(
                                            curResHandleX + down.position.x,
                                            curResHandleY + down.position.y
                                        )
                                        val origImg = currentLocalImages.firstOrNull { it.id == selImg.id }
                                        if (origImg == null) {
                                            isDraggingImageHandle = false
                                            return@awaitEachGesture
                                        }
                                        val origW = origImg.width
                                        val origH = origImg.height
                                        while (true) {
                                            val ev = awaitPointerEvent(PointerEventPass.Main)
                                            val active = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                            if (active == null || !active.pressed) {
                                                ev.changes.forEach { it.consume() }
                                                break
                                            }
                                            active.consume()
                                            val curParentPos = Offset(
                                                curResHandleX + active.position.x,
                                                curResHandleY + active.position.y
                                            )
                                            val deltaScreen = curParentPos - startParentPos
                                            val z = currentZoom.coerceAtLeast(0.2f)
                                            val pxPerDp = currentDensity
                                            localImages = currentLocalImages.map { current ->
                                                if (current.id == selImg.id) {
                                                    current.copy(
                                                        width = (origW + deltaScreen.x / (z * pxPerDp)).coerceIn(60f, 820f),
                                                        height = (origH + deltaScreen.y / (z * pxPerDp)).coerceIn(60f, 820f)
                                                    )
                                                } else current
                                            }
                                        }
                                        isDraggingImageHandle = false
                                        currentOnImageAnnotationsChanged(currentLocalImages)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0284C7))
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.OpenWith,
                                    contentDescription = "تغيير حجم الصورة",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. طبقة النصوص المنسقة (تُحجّم بنفس نسبة الورقة بالضبط via graphicsLayer دون أي انزياح عند التكبير والتصغير + تحكم كامل بالحجم والعرض)
            localTexts.forEach { item ->
                val isSelected = (isTextLayerActive || activeTool == PenTool.SELECT) && (item.id in selectedTextIds)
                val delta = if (item.id in selectedTextIds) activeSelectionDelta else Offset.Zero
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
                    onSelect = {
                        selectedTextIds = setOf(item.id)
                        selectedStrokeIds = emptySet()
                        selectedImageIds = emptySet()
                    },
                    onDragStart = {
                        isDraggingTextHandle = true
                        selectedTextIds = setOf(item.id)
                        selectedStrokeIds = emptySet()
                        selectedImageIds = emptySet()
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
                    onResizeBoxDelta = { dragAmount ->
                        val z = currentZoom.coerceAtLeast(0.2f)
                        val dirSign = if (appLayoutDirection == LayoutDirection.Rtl) -1f else 1f
                        localTexts = currentLocalTexts.map { t ->
                            if (t.id == item.id) {
                                t.copy(
                                    boxWidth = (t.boxWidth + (dragAmount.x * dirSign) / (z * currentDensity)).coerceIn(95f, 640f)
                                )
                            } else t
                        }
                    },
                    onUpdateStyle = { transform ->
                        val updated = currentLocalTexts.map { t ->
                            if (t.id == item.id) transform(t) else t
                        }
                        localTexts = updated
                        currentOnTextAnnotationsChanged(updated)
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
                        selectedTextIds = selectedTextIds - item.id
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
                            IconButtonWithTap(onClick = {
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
                            IconButtonWithTap(onClick = {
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
private fun IconButtonWithTap(onClick: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick, content = content)
}

@Composable
private fun PaperImageAnnotationItem(
    item: ImageAnnotation,
    isSelected: Boolean,
    activeZoom: Float,
    screenX: Int,
    screenY: Int
) {
    val context = LocalContext.current

    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, item.uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bmp: Bitmap? = if (item.uri.startsWith("content://")) {
                    context.contentResolver.openInputStream(Uri.parse(item.uri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } else {
                    val path = if (item.uri.startsWith("file://")) item.uri.removePrefix("file://") else item.uri
                    BitmapFactory.decodeFile(path)
                }
                bmp?.asImageBitmap()
            }.getOrNull()
        }
    }

    // الصورة تبقى نظيفة 100% بدون أي إطار أو خلفية، وتظهر حدود التحديد فقط عند تحديدها بأداة التحريك
    Box(
        modifier = Modifier
            .absoluteOffset { IntOffset(screenX, screenY) }
            .graphicsLayer {
                scaleX = activeZoom
                scaleY = activeZoom
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .size(item.width.dp, item.height.dp)
            .then(
                if (isSelected) {
                    Modifier.border(1.5.dp, Color(0xFF0284C7), RoundedCornerShape(4.dp))
                } else Modifier
            )
    ) {
        imageBitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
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
    onResizeBoxDelta: (Offset) -> Unit,
    onUpdateStyle: ((TextAnnotation) -> TextAnnotation) -> Unit,
    onCommitText: (String) -> Unit,
    onDelete: () -> Unit
) {
    var draftText by remember(item.id) { mutableStateOf(item.text) }
    var isFocused by remember(item.id) { mutableStateOf(false) }
    var isDeleted by remember(item.id) { mutableStateOf(false) }
    var showColorPalette by remember(item.id) { mutableStateOf(false) }

    val latestItemText by rememberUpdatedState(item.text)
    val latestOnCommit by rememberUpdatedState(onCommitText)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnResizeBoxDelta by rememberUpdatedState(onResizeBoxDelta)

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

    val showControls = isTextLayerActive || isSelected

    // التحجيم المتناسب عبر graphicsLayer(transformOrigin = 0,0) يطابق تحجيم Canvas الحبر بدقة تامة دون أي انزياح
    Box(
        modifier = Modifier
            .absoluteOffset { IntOffset(screenX, screenY) }
            .graphicsLayer {
                scaleX = activeZoom
                scaleY = activeZoom
                transformOrigin = TransformOrigin(0f, 0f)
            }
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
            Box(
                modifier = Modifier
                    .width(item.boxWidth.dp)
                    .onSizeChanged(onSizeMeasured)
                    .then(
                        if (showControls) {
                            Modifier
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) Color(0xFF0284C7) else Color(0x660284C7),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .background(Color(0xEEFFFFFF), RoundedCornerShape(8.dp))
                        } else Modifier
                    )
                    .padding(6.dp)
            ) {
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
                            fontSize = item.fontSize.sp,
                            fontWeight = if (item.isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (item.isItalic) FontStyle.Italic else FontStyle.Normal
                        ),
                        modifier = Modifier
                            .width((item.boxWidth - 12f).coerceAtLeast(60f).dp)
                            .onFocusChanged { focusState ->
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
                                        fontSize = item.fontSize.sp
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
                        fontSize = item.fontSize.sp,
                        fontWeight = if (item.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (item.isItalic) FontStyle.Italic else FontStyle.Normal,
                        modifier = Modifier.width((item.boxWidth - 12f).coerceAtLeast(60f).dp)
                    )
                }

                // مقبض توسيع/تضييق عرض صندوق النص
                if (showControls) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 8.dp, y = 8.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0284C7))
                            .border(1.5.dp, Color.White, CircleShape)
                            .pointerInput(item.id) {
                                detectDragGestures(
                                    onDragStart = { latestOnDragStart() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        latestOnResizeBoxDelta(dragAmount)
                                    },
                                    onDragEnd = { latestOnDragEnd() },
                                    onDragCancel = { latestOnDragEnd() }
                                )
                            }
                    )
                }
            }
        }

        // شريط أدوات النص العائم فوق المربع (خارج تدفق النص حتى لا يتحرك النص نهائياً بين وضع التعديل والعرض)
        if (showControls) {
            val barOffsetY = if (item.y < 42f) 42.dp else (-36).dp
            CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                Surface(
                    color = Color(0xFF0F172A),
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = barOffsetY)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .padding(end = 4.dp)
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
                            Icon(
                                imageVector = Icons.Default.DragIndicator,
                                contentDescription = "تحريك النص",
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.size(15.dp)
                            )
                            Text("تحريك", fontSize = 10.sp, color = Color.White)
                        }

                        // تصغير حجم الخط
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    onSelect()
                                    onUpdateStyle { it.copy(fontSize = (it.fontSize - 2f).coerceAtLeast(10f)) }
                                }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("A-", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        Text(
                            text = "${item.fontSize.roundToInt()}",
                            fontSize = 10.sp,
                            color = Color(0xFFCBD5E1),
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )

                        // تكبير حجم الخط
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    onSelect()
                                    onUpdateStyle { it.copy(fontSize = (it.fontSize + 2f).coerceAtMost(72f)) }
                                }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("A+", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        // خط عريض
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (item.isBold) Color(0xFF2563EB) else Color.Transparent)
                                .clickable {
                                    onSelect()
                                    onUpdateStyle { it.copy(isBold = !it.isBold) }
                                }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("B", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        // خط مائل
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (item.isItalic) Color(0xFF2563EB) else Color.Transparent)
                                .clickable {
                                    onSelect()
                                    onUpdateStyle { it.copy(isItalic = !it.isItalic) }
                                }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("I", fontSize = 11.sp, color = Color.White, fontStyle = FontStyle.Italic)
                        }

                        // اختيار لون النص
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(item.color))
                                .border(1.5.dp, Color.White, CircleShape)
                                .clickable {
                                    onSelect()
                                    showColorPalette = !showColorPalette
                                }
                        )

                        // حذف
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    isDeleted = true
                                    onDelete()
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "حذف",
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            if (showColorPalette) {
                val paletteOffsetY = if (item.y < 42f) 78.dp else (-98).dp
                CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(8.dp),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(y = paletteOffsetY)
                    ) {
                        androidx.compose.foundation.layout.Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            NotebookPalette.colors16.chunked(8).forEach { rowColors ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rowColors.forEach { hex ->
                                        val selectedColor = item.color == hex
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                                .border(
                                                    width = if (selectedColor) 2.dp else 1.dp,
                                                    color = if (selectedColor) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.7f),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    onSelect()
                                                    onUpdateStyle { it.copy(color = hex) }
                                                    showColorPalette = false
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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

private fun smoothStrokePoints(points: List<StrokePoint>): List<StrokePoint> {
    if (points.size < 3) return points
    val out = ArrayList<StrokePoint>(points.size)
    out.add(points.first())
    for (i in 1 until points.lastIndex) {
        val prev = points[i - 1]
        val curr = points[i]
        val next = points[i + 1]
        out.add(
            StrokePoint(
                x = prev.x * 0.25f + curr.x * 0.5f + next.x * 0.25f,
                y = prev.y * 0.25f + curr.y * 0.5f + next.y * 0.25f,
                pressure = prev.pressure * 0.25f + curr.pressure * 0.5f + next.pressure * 0.25f,
                tilt = curr.tilt
            )
        )
    }
    out.add(points.last())
    return out
}

private data class ErasedFragment(
    val points: List<StrokePoint>,
    val cutStart: Boolean,
    val cutEnd: Boolean
)

private fun lerpPoint(a: StrokePoint, b: StrokePoint, t: Float): StrokePoint =
    StrokePoint(
        x = a.x + (b.x - a.x) * t,
        y = a.y + (b.y - a.y) * t,
        pressure = a.pressure + (b.pressure - a.pressure) * t,
        tilt = a.tilt
    )

private fun strokeToExactPaths(stroke: InkStroke): List<List<StrokePoint>> {
    if (stroke.points.isEmpty()) return emptyList()
    val dx = stroke.offsetX
    val dy = stroke.offsetY
    val first = stroke.points.first()
    val last = stroke.points.last()

    return when (stroke.tool) {
        PenTool.LINE -> listOf(
            listOf(
                StrokePoint(first.x + dx, first.y + dy, 0.72f),
                StrokePoint(last.x + dx, last.y + dy, 0.72f)
            )
        )

        PenTool.ARROW -> {
            val sx = first.x + dx
            val sy = first.y + dy
            val ex = last.x + dx
            val ey = last.y + dy
            val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            val headLen = stroke.baseWidth * 4f + 12f
            val a1 = angle - Math.toRadians(28.0)
            val a2 = angle + Math.toRadians(28.0)
            listOf(
                listOf(StrokePoint(sx, sy, 0.72f), StrokePoint(ex, ey, 0.72f)),
                listOf(
                    StrokePoint(ex, ey, 0.72f),
                    StrokePoint(ex - (headLen * cos(a1)).toFloat(), ey - (headLen * sin(a1)).toFloat(), 0.72f)
                ),
                listOf(
                    StrokePoint(ex, ey, 0.72f),
                    StrokePoint(ex - (headLen * cos(a2)).toFloat(), ey - (headLen * sin(a2)).toFloat(), 0.72f)
                )
            )
        }

        PenTool.RECTANGLE -> {
            val left = minOf(first.x, last.x) + dx
            val right = maxOf(first.x, last.x) + dx
            val top = minOf(first.y, last.y) + dy
            val bottom = maxOf(first.y, last.y) + dy
            listOf(
                listOf(
                    StrokePoint(left, top, 0.72f),
                    StrokePoint(right, top, 0.72f),
                    StrokePoint(right, bottom, 0.72f),
                    StrokePoint(left, bottom, 0.72f),
                    StrokePoint(left, top, 0.72f)
                )
            )
        }

        PenTool.CIRCLE -> {
            val cx = (first.x + last.x) * 0.5f + dx
            val cy = (first.y + last.y) * 0.5f + dy
            val rx = (abs(last.x - first.x) * 0.5f).coerceAtLeast(4f)
            val ry = (abs(last.y - first.y) * 0.5f).coerceAtLeast(4f)
            val pts = (0..72).map { idx ->
                val theta = (idx / 72.0) * Math.PI * 2.0
                StrokePoint(
                    x = cx + (rx * cos(theta)).toFloat(),
                    y = cy + (ry * sin(theta)).toFloat(),
                    pressure = 0.72f
                )
            }
            listOf(pts)
        }

        else -> listOf(
            stroke.points.map { pt -> pt.copy(x = pt.x + dx, y = pt.y + dy) }
        )
    }
}

private fun clipPathOutsideCircle(
    pathPts: List<StrokePoint>,
    cx: Float,
    cy: Float,
    radius: Float,
    origCutStart: Boolean,
    origCutEnd: Boolean
): Pair<Boolean, List<ErasedFragment>> {
    if (pathPts.isEmpty()) return false to emptyList()
    val rSq = radius * radius
    if (pathPts.size == 1) {
        val p = pathPts.first()
        val hit = (p.x - cx) * (p.x - cx) + (p.y - cy) * (p.y - cy) <= rSq
        return if (hit) true to emptyList() else false to listOf(ErasedFragment(pathPts, origCutStart, origCutEnd))
    }

    var anyHit = false
    val out = ArrayList<ErasedFragment>()
    var run = ArrayList<StrokePoint>()
    var runCutStart = origCutStart

    fun appendPt(pt: StrokePoint) {
        val last = run.lastOrNull()
        if (last == null || hypot(pt.x - last.x, pt.y - last.y) >= 0.4f) {
            run.add(pt)
        }
    }

    fun flushRun(cutEnd: Boolean) {
        if (run.size >= 2) {
            val len = hypot(run.last().x - run.first().x, run.last().y - run.first().y)
            if (run.size > 2 || len >= 1.5f) {
                out.add(ErasedFragment(run, runCutStart, cutEnd))
            }
        }
        run = ArrayList()
    }

    for (i in 0 until pathPts.lastIndex) {
        val a = pathPts[i]
        val b = pathPts[i + 1]
        val ux = b.x - a.x
        val uy = b.y - a.y
        val fx = a.x - cx
        val fy = a.y - cy
        val aa = ux * ux + uy * uy

        if (aa < 1e-4f) {
            if (fx * fx + fy * fy <= rSq) {
                anyHit = true
                if (run.isNotEmpty()) flushRun(cutEnd = true)
                runCutStart = true
            } else {
                appendPt(a)
                appendPt(b)
            }
            continue
        }

        val bb = 2f * (fx * ux + fy * uy)
        val cc = fx * fx + fy * fy - rSq
        val disc = bb * bb - 4f * aa * cc

        if (disc <= 0f) {
            appendPt(a)
            appendPt(b)
        } else {
            val sqrtD = sqrt(disc)
            val t1 = (-bb - sqrtD) / (2f * aa)
            val t2 = (-bb + sqrtD) / (2f * aa)

            when {
                t2 <= 0f || t1 >= 1f -> {
                    appendPt(a)
                    appendPt(b)
                }
                t1 <= 0f && t2 >= 1f -> {
                    anyHit = true
                    if (run.isNotEmpty()) flushRun(cutEnd = true)
                    runCutStart = true
                }
                t1 > 0f && t1 < 1f && t2 >= 1f -> {
                    anyHit = true
                    appendPt(a)
                    appendPt(lerpPoint(a, b, t1))
                    flushRun(cutEnd = true)
                    runCutStart = true
                }
                t1 <= 0f && t2 > 0f && t2 < 1f -> {
                    anyHit = true
                    if (run.isNotEmpty()) flushRun(cutEnd = true)
                    runCutStart = true
                    appendPt(lerpPoint(a, b, t2))
                    appendPt(b)
                }
                else -> {
                    anyHit = true
                    appendPt(a)
                    appendPt(lerpPoint(a, b, t1))
                    flushRun(cutEnd = true)
                    runCutStart = true
                    appendPt(lerpPoint(a, b, t2))
                    appendPt(b)
                }
            }
        }
    }

    if (run.isNotEmpty()) {
        flushRun(cutEnd = origCutEnd)
    }

    return anyHit to out
}

private fun partiallyEraseStrokesNearPoint(
    x: Float,
    y: Float,
    radius: Float,
    strokes: List<InkStroke>
): List<InkStroke> {
    var anyChanged = false
    val result = ArrayList<InkStroke>(strokes.size)

    for (stroke in strokes) {
        if (!isPointNearStroke(stroke, x, y, radius, allowInsideShape = false)) {
            result.add(stroke)
            continue
        }

        val hitR = radius + stroke.baseWidth * 0.25f
        val exactPaths = strokeToExactPaths(stroke)
        var strokeHit = false
        val splitTool = when (stroke.tool) {
            PenTool.HIGHLIGHTER, PenTool.PENCIL -> stroke.tool
            else -> PenTool.PEN
        }
        val allFragments = ArrayList<ErasedFragment>()

        for (pathPts in exactPaths) {
            val (hit, frags) = clipPathOutsideCircle(
                pathPts = pathPts,
                cx = x,
                cy = y,
                radius = hitR,
                origCutStart = stroke.cutStart,
                origCutEnd = stroke.cutEnd
            )
            if (hit) strokeHit = true
            allFragments.addAll(frags)
        }

        if (!strokeHit) {
            result.add(stroke)
        } else {
            anyChanged = true
            allFragments.forEach { frag ->
                result.add(
                    InkStroke(
                        id = UUID.randomUUID().toString(),
                        tool = splitTool,
                        color = stroke.color,
                        baseWidth = stroke.baseWidth,
                        points = frag.points,
                        offsetX = 0f,
                        offsetY = 0f,
                        cutStart = frag.cutStart,
                        cutEnd = frag.cutEnd
                    )
                )
            }
        }
    }
    return if (anyChanged) result else strokes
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
            val ribbon = buildInkRibbonPath(
                points = stroke.points,
                baseWidth = stroke.baseWidth,
                dx = dx,
                dy = dy,
                cutStart = stroke.cutStart,
                cutEnd = stroke.cutEnd,
                widthMultiplier = 3.6f,
                usePressure = false,
                minWidth = 6f,
                maxWidth = 80f
            )
            drawPath(
                path = ribbon,
                color = baseColor.copy(alpha = 0.32f),
                style = Fill,
                blendMode = BlendMode.Multiply
            )
        }

        PenTool.PENCIL -> {
            val ribbon = buildInkRibbonPath(
                points = stroke.points,
                baseWidth = stroke.baseWidth,
                dx = dx,
                dy = dy,
                cutStart = stroke.cutStart,
                cutEnd = stroke.cutEnd,
                widthMultiplier = 0.92f,
                usePressure = false,
                minWidth = 1.6f,
                maxWidth = 34f
            )
            drawPath(
                path = ribbon,
                color = baseColor.copy(alpha = 0.80f),
                style = Fill
            )
        }

        else -> {
            val ribbon = buildInkRibbonPath(
                points = stroke.points,
                baseWidth = stroke.baseWidth,
                dx = dx,
                dy = dy,
                cutStart = stroke.cutStart,
                cutEnd = stroke.cutEnd,
                widthMultiplier = 1.32f,
                usePressure = true,
                minWidth = 1.8f,
                maxWidth = 42f
            )
            drawPath(
                path = ribbon,
                color = baseColor,
                style = Fill
            )
        }
    }
}

private data class RibbonSpinePt(
    val x: Float,
    val y: Float,
    val halfW: Float
)

private fun buildInkRibbonPath(
    points: List<StrokePoint>,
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

    fun pointHalfW(pVal: Float): Float {
        val factor = if (usePressure) pVal else 0.95f
        return (baseWidth * factor * widthMultiplier).coerceIn(minWidth, maxWidth) * 0.5f
    }

    val clean = ArrayList<StrokePoint>(points.size)
    points.forEachIndexed { idx, pt ->
        val sx = pt.x + dx
        val sy = pt.y + dy
        val prev = clean.lastOrNull()
        if (prev == null || idx == points.lastIndex || hypot(sx - prev.x, sy - prev.y) >= 1.1f) {
            clean.add(StrokePoint(sx, sy, pt.pressure, pt.tilt))
        }
    }

    if (clean.size == 1) {
        val p0 = clean.first()
        val r = pointHalfW(p0.pressure)
        path.addOval(Rect(p0.x - r, p0.y - r, p0.x + r, p0.y + r))
        return path
    }

    if (clean.size == 2 && hypot(clean[1].x - clean[0].x, clean[1].y - clean[0].y) < 0.8f) {
        val p0 = clean.first()
        val r = pointHalfW(p0.pressure)
        path.addOval(Rect(p0.x - r, p0.y - r, p0.x + r, p0.y + r))
        return path
    }

    // بناء العمود الفقري المنحني (Quadratic Midpoint Bezier Subdivision) لخطوط ناعمة متصلة بدون أي تقطيع أو نقاط
    val spine = ArrayList<RibbonSpinePt>(clean.size * 3)
    if (clean.size == 2) {
        spine.add(RibbonSpinePt(clean[0].x, clean[0].y, pointHalfW(clean[0].pressure)))
        spine.add(RibbonSpinePt(clean[1].x, clean[1].y, pointHalfW(clean[1].pressure)))
    } else {
        var anchorX = clean[0].x
        var anchorY = clean[0].y
        var anchorHW = pointHalfW(clean[0].pressure)
        spine.add(RibbonSpinePt(anchorX, anchorY, anchorHW))

        for (i in 1 until clean.lastIndex) {
            val ctrl = clean[i]
            val next = clean[i + 1]
            val endX = (ctrl.x + next.x) * 0.5f
            val endY = (ctrl.y + next.y) * 0.5f
            val ctrlHW = pointHalfW(ctrl.pressure)
            val endHW = (ctrlHW + pointHalfW(next.pressure)) * 0.5f

            val segDist = hypot(endX - anchorX, endY - anchorY)
            val steps = if (segDist > 16f) 4 else if (segDist > 4f) 3 else 2
            for (s in 1..steps) {
                val t = s / steps.toFloat()
                val omt = 1f - t
                val bx = omt * omt * anchorX + 2f * omt * t * ctrl.x + t * t * endX
                val by = omt * omt * anchorY + 2f * omt * t * ctrl.y + t * t * endY
                val bhw = omt * omt * anchorHW + 2f * omt * t * ctrlHW + t * t * endHW
                val prevSp = spine.last()
                if (hypot(bx - prevSp.x, by - prevSp.y) >= 0.8f) {
                    spine.add(RibbonSpinePt(bx, by, bhw))
                }
            }
            anchorX = endX
            anchorY = endY
            anchorHW = endHW
        }

        val finalPt = clean.last()
        val lastSp = spine.last()
        if (hypot(finalPt.x - lastSp.x, finalPt.y - lastSp.y) >= 0.6f) {
            spine.add(RibbonSpinePt(finalPt.x, finalPt.y, pointHalfW(finalPt.pressure)))
        }
    }

    if (spine.size < 2) {
        val p0 = clean.first()
        val r = pointHalfW(p0.pressure)
        path.addOval(Rect(p0.x - r, p0.y - r, p0.x + r, p0.y + r))
        return path
    }

    val leftPts = ArrayList<Offset>(spine.size)
    val rightPts = ArrayList<Offset>(spine.size)
    var startTangent = Offset(1f, 0f)
    var endTangent = Offset(1f, 0f)

    for (i in spine.indices) {
        val curr = spine[i]
        val tx: Float
        val ty: Float
        when (i) {
            0 -> {
                val dx0 = spine[1].x - curr.x
                val dy0 = spine[1].y - curr.y
                val len = hypot(dx0, dy0).coerceAtLeast(1e-4f)
                tx = dx0 / len
                ty = dy0 / len
                startTangent = Offset(tx, ty)
            }
            spine.lastIndex -> {
                val dx1 = curr.x - spine[i - 1].x
                val dy1 = curr.y - spine[i - 1].y
                val len = hypot(dx1, dy1).coerceAtLeast(1e-4f)
                tx = dx1 / len
                ty = dy1 / len
                endTangent = Offset(tx, ty)
            }
            else -> {
                val d1x = curr.x - spine[i - 1].x
                val d1y = curr.y - spine[i - 1].y
                val l1 = hypot(d1x, d1y).coerceAtLeast(1e-4f)
                val d2x = spine[i + 1].x - curr.x
                val d2y = spine[i + 1].y - curr.y
                val l2 = hypot(d2x, d2y).coerceAtLeast(1e-4f)
                val sx = d1x / l1 + d2x / l2
                val sy = d1y / l1 + d2y / l2
                val ls = hypot(sx, sy)
                if (ls > 1e-3f) {
                    tx = sx / ls
                    ty = sy / ls
                } else {
                    tx = d1x / l1
                    ty = d1y / l1
                }
            }
        }
        val nx = -ty
        val ny = tx
        leftPts.add(Offset(curr.x + nx * curr.halfW, curr.y + ny * curr.halfW))
        rightPts.add(Offset(curr.x - nx * curr.halfW, curr.y - ny * curr.halfW))
    }

    // الحافة اليسرى للأمام
    path.moveTo(leftPts.first().x, leftPts.first().y)
    if (leftPts.size >= 3) {
        for (i in 1 until leftPts.lastIndex) {
            val midX = (leftPts[i].x + leftPts[i + 1].x) * 0.5f
            val midY = (leftPts[i].y + leftPts[i + 1].y) * 0.5f
            path.quadraticTo(leftPts[i].x, leftPts[i].y, midX, midY)
        }
        path.lineTo(leftPts.last().x, leftPts.last().y)
    } else {
        path.lineTo(leftPts.last().x, leftPts.last().y)
    }

    // غطاء النهاية: قص مستقيم حاد إذا كان مقصوصاً بالممحاة، أو نصف دائرة ناعمة
    val lastSp = spine.last()
    if (cutEnd || lastSp.halfW < 0.7f) {
        path.lineTo(rightPts.last().x, rightPts.last().y)
    } else {
        val endNormalAngle = Math.toDegrees(atan2(endTangent.x.toDouble(), (-endTangent.y).toDouble())).toFloat()
        path.arcTo(
            rect = Rect(
                lastSp.x - lastSp.halfW,
                lastSp.y - lastSp.halfW,
                lastSp.x + lastSp.halfW,
                lastSp.y + lastSp.halfW
            ),
            startAngleDegrees = endNormalAngle,
            sweepAngleDegrees = -180f,
            forceMoveTo = false
        )
    }

    // الحافة اليمنى للخلف
    if (rightPts.size >= 3) {
        for (i in rightPts.lastIndex - 1 downTo 1) {
            val midX = (rightPts[i].x + rightPts[i - 1].x) * 0.5f
            val midY = (rightPts[i].y + rightPts[i - 1].y) * 0.5f
            path.quadraticTo(rightPts[i].x, rightPts[i].y, midX, midY)
        }
        path.lineTo(rightPts.first().x, rightPts.first().y)
    } else {
        path.lineTo(rightPts.first().x, rightPts.first().y)
    }

    // غطاء البداية: قص مستقيم حاد إذا كان مقصوصاً بالممحاة، أو نصف دائرة ناعمة
    val firstSp = spine.first()
    if (cutStart || firstSp.halfW < 0.7f) {
        path.lineTo(leftPts.first().x, leftPts.first().y)
    } else {
        val startRightAngle = Math.toDegrees(atan2((-startTangent.x).toDouble(), startTangent.y.toDouble())).toFloat()
        path.arcTo(
            rect = Rect(
                firstSp.x - firstSp.halfW,
                firstSp.y - firstSp.halfW,
                firstSp.x + firstSp.halfW,
                firstSp.y + firstSp.halfW
            ),
            startAngleDegrees = startRightAngle,
            sweepAngleDegrees = -180f,
            forceMoveTo = false
        )
    }

    path.close()
    return path
}

private fun strokeBoundingRect(stroke: InkStroke, extraDx: Float, extraDy: Float): Rect? {
    if (stroke.points.isEmpty()) return null
    val dx = stroke.offsetX + extraDx
    val dy = stroke.offsetY + extraDy
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    stroke.points.forEach { p ->
        val px = p.x + dx
        val py = p.y + dy
        if (px < minX) minX = px
        if (py < minY) minY = py
        if (px > maxX) maxX = px
        if (py > maxY) maxY = py
    }
    val pad = (stroke.baseWidth * 1.5f).coerceAtLeast(6f)
    return Rect(minX - pad, minY - pad, maxX + pad, maxY + pad)
}

private fun isPointInPolygon(px: Float, py: Float, poly: List<Offset>): Boolean {
    if (poly.size < 3) return false
    var inside = false
    var j = poly.lastIndex
    for (i in poly.indices) {
        val xi = poly[i].x
        val yi = poly[i].y
        val xj = poly[j].x
        val yj = poly[j].y
        val intersect = ((yi > py) != (yj > py)) &&
            (px < (xj - xi) * (py - yi) / ((yj - yi).let { if (abs(it) < 1e-5f) 1e-5f else it }) + xi)
        if (intersect) inside = !inside
        j = i
    }
    return inside
}

private fun rectTouchesLasso(rect: Rect, poly: List<Offset>, polyBounds: Rect): Boolean {
    if (!rect.overlaps(polyBounds)) return false
    val samples = listOf(
        Offset((rect.left + rect.right) * 0.5f, (rect.top + rect.bottom) * 0.5f),
        Offset(rect.left, rect.top),
        Offset(rect.right, rect.top),
        Offset(rect.right, rect.bottom),
        Offset(rect.left, rect.bottom)
    )
    if (samples.any { isPointInPolygon(it.x, it.y, poly) }) return true
    return poly.any { it.x in rect.left..rect.right && it.y in rect.top..rect.bottom }
}

private fun doesStrokeIntersectLasso(stroke: InkStroke, poly: List<Offset>, polyBounds: Rect): Boolean {
    val sb = strokeBoundingRect(stroke, 0f, 0f) ?: return false
    if (!sb.overlaps(polyBounds)) return false
    val paths = strokeToExactPaths(stroke)
    return paths.any { pathPts ->
        if (pathPts.any { isPointInPolygon(it.x, it.y, poly) }) {
            true
        } else {
            (0 until pathPts.lastIndex).any { idx ->
                val mx = (pathPts[idx].x + pathPts[idx + 1].x) * 0.5f
                val my = (pathPts[idx].y + pathPts[idx + 1].y) * 0.5f
                isPointInPolygon(mx, my, poly)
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
