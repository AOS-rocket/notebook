package com.smartnotebook.student.ui.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartnotebook.student.ui.canvas.InkStroke
import com.smartnotebook.student.ui.canvas.PageTemplate
import com.smartnotebook.student.ui.canvas.PenTool
import com.smartnotebook.student.ui.canvas.StylusDrawingCanvas
import com.smartnotebook.student.ui.viewmodel.PdfViewerViewModel
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// عارض PDF كامل الشاشة باستخدام Android PdfRenderer مع دعم القلم، الإشارات المرجعية، الوضع الليلي، و Split View
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    onBack: () -> Unit,
    viewModel: PdfViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val pdfEntity by viewModel.pdfFile.collectAsStateWithLifecycle()
    val json = remember { Json { ignoreUnknownKeys = true } }

    var currentPage by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var isNightMode by remember { mutableStateOf(false) }
    var isAnnotationMode by remember { mutableStateOf(false) }
    var showPageList by remember { mutableStateOf(false) }
    var showSplitNotes by remember { mutableStateOf(false) }
    var searchPageQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }

    var bookmarks by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var annotationsMap by remember { mutableStateOf<Map<Int, List<InkStroke>>>(emptyMap()) }
    var scratchpadStrokes by remember { mutableStateOf<List<InkStroke>>(emptyList()) }

    LaunchedEffect(pdfEntity?.id) {
        pdfEntity?.let { entity ->
            currentPage = entity.lastPage
            bookmarks = runCatching { json.decodeFromString<Set<Int>>(entity.bookmarks) }.getOrDefault(emptySet())
            annotationsMap = runCatching {
                json.decodeFromString<Map<Int, List<InkStroke>>>(entity.annotations)
            }.getOrDefault(emptyMap())
        }
    }

    val pdfRendererHolder = remember(pdfEntity?.uri) {
        val uriStr = pdfEntity?.uri ?: return@remember null
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(Uri.parse(uriStr), "r") ?: return@runCatching null
            val renderer = PdfRenderer(pfd)
            pageCount = renderer.pageCount
            Pair(pfd, renderer)
        }.getOrNull()
    }

    DisposableEffect(pdfRendererHolder) {
        onDispose {
            pdfRendererHolder?.second?.close()
            pdfRendererHolder?.first?.close()
        }
    }

    LaunchedEffect(pdfRendererHolder, currentPage) {
        val renderer = pdfRendererHolder?.second ?: return@LaunchedEffect
        if (renderer.pageCount > 0) {
            val safePage = currentPage.coerceIn(0, renderer.pageCount - 1)
            renderer.openPage(safePage).use { page ->
                val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                renderedBitmap = bmp
            }
            viewModel.saveLastPage(safePage)
        }
    }

    // مصفوفة عكس الألوان للوضع الليلي أثناء قراءة الملازم
    val nightColorFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(pdfEntity?.name ?: "عارض PDF") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (showSearchBar) {
                        OutlinedTextField(
                            value = searchPageQuery,
                            onValueChange = { q ->
                                searchPageQuery = q
                                q.toIntOrNull()?.let { p ->
                                    if (p in 1..pageCount) currentPage = p - 1
                                }
                            },
                            placeholder = { Text("رقم الصفحة") },
                            singleLine = true,
                            modifier = Modifier.width(140.dp)
                        )
                    }
                    IconButton(onClick = { showSearchBar = !showSearchBar }) {
                        Icon(Icons.Default.Search, contentDescription = "بحث")
                    }
                    IconButton(onClick = { showSplitNotes = !showSplitNotes }) {
                        Icon(Icons.Default.Splitscreen, contentDescription = "ملاحظات جانبية")
                    }
                }
            )
        },
        bottomBar = {
            BottomAppBar {
                IconButton(onClick = { showPageList = !showPageList }) {
                    Icon(Icons.Default.MenuBook, contentDescription = "قائمة الصفحات")
                }
                IconButton(onClick = {
                    val updated = if (currentPage in bookmarks) bookmarks - currentPage else bookmarks + currentPage
                    bookmarks = updated
                    viewModel.saveBookmarks(json.encodeToString(updated))
                }) {
                    Icon(
                        if (currentPage in bookmarks) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "إشارة مرجعية",
                        tint = if (currentPage in bookmarks) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { isAnnotationMode = !isAnnotationMode }) {
                    Icon(
                        Icons.Default.Draw,
                        contentDescription = "قلم التعليق",
                        tint = if (isAnnotationMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { isNightMode = !isNightMode }) {
                    Icon(Icons.Default.DarkMode, contentDescription = "الوضع الليلي")
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { if (currentPage > 0) currentPage-- },
                    enabled = currentPage > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "السابق")
                }
                Text(
                    text = "${currentPage + 1} / ${pageCount.coerceAtLeast(1)}",
                    style = MaterialTheme.typography.labelLarge
                )
                IconButton(
                    onClick = { if (currentPage < pageCount - 1) currentPage++ },
                    enabled = currentPage < pageCount - 1
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "التالي")
                }
            }
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showPageList) {
                Surface(
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .width(180.dp)
                        .fillMaxHeight()
                ) {
                    LazyColumn(modifier = Modifier.padding(8.dp)) {
                        items((0 until pageCount).toList()) { idx ->
                            TextButton(
                                onClick = { currentPage = idx },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "صفحة ${idx + 1}" + if (idx in bookmarks) " ★" else "",
                                    color = if (idx == currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // منطقة عرض الـ PDF بالتمرير المستمر (Scroll) عبر جميع الصفحات مع التكبير وطبقة القلم
            val listState = androidx.compose.foundation.lazy.rememberLazyListState(
                initialFirstVisibleItemIndex = currentPage.coerceAtLeast(0)
            )
            LaunchedEffect(listState.firstVisibleItemIndex) {
                if (pageCount > 0 && listState.firstVisibleItemIndex != currentPage) {
                    currentPage = listState.firstVisibleItemIndex
                    viewModel.saveLastPage(currentPage)
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (isNightMode) Color(0xFF0F172A) else Color(0xFFE2E8F0))
                    .pointerInput(isAnnotationMode) {
                        if (!isAnnotationMode) {
                            awaitEachGesture {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    if (pressed.size >= 2) {
                                        val zoom = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        scale = (scale * zoom).coerceIn(1f, 4f)
                                        offset += pan
                                        pressed.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                    }
            ) {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                ) {
                    items((0 until pageCount.coerceAtLeast(1)).toList()) { pageIdx ->
                        val pageBmp = remember(pdfRendererHolder, pageIdx) {
                            val renderer = pdfRendererHolder?.second ?: return@remember null
                            if (pageIdx !in 0 until renderer.pageCount) return@remember null
                            renderer.openPage(pageIdx).use { page ->
                                Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888).also { bmp ->
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillParentMaxWidth()
                                .background(Color.White, RoundedCornerShape(8.dp))
                        ) {
                            pageBmp?.let { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "صفحة PDF ${pageIdx + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    colorFilter = if (isNightMode) nightColorFilter else null,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (isAnnotationMode) {
                                StylusDrawingCanvas(
                                    strokes = annotationsMap[pageIdx].orEmpty(),
                                    textAnnotations = emptyList(),
                                    template = PageTemplate.BLANK,
                                    backgroundColor = 0x00000000,
                                    activeTool = PenTool.PEN,
                                    activeColor = 0xFFDC2626,
                                    strokeWidth = 4f,
                                    palmRejectionEnabled = true,
                                    pressureSensitivityEnabled = true,
                                    stylusButtonEraserEnabled = true,
                                    isTextLayerActive = false,
                                    showZoomControls = false,
                                    modifier = Modifier.matchParentSize(),
                                    onStrokesChanged = { updatedStrokes ->
                                        val updatedMap = annotationsMap.toMutableMap().apply {
                                            put(pageIdx, updatedStrokes)
                                        }
                                        annotationsMap = updatedMap
                                        viewModel.saveAnnotations(json.encodeToString(updatedMap))
                                    },
                                    onTextAnnotationsChanged = {}
                                )
                            }
                        }
                    }
                }
            }

            // شريط ملاحظات جانبي في وضع Split View للتابلت
            if (showSplitNotes) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                        .padding(8.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = "مسودة ملاحظات سريعة",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(8.dp)
                    )
                    StylusDrawingCanvas(
                        strokes = scratchpadStrokes,
                        textAnnotations = emptyList(),
                        template = PageTemplate.RULED,
                        backgroundColor = 0xFFFFFBEB,
                        activeTool = PenTool.PEN,
                        activeColor = 0xFF1E3A8A,
                        strokeWidth = 3.5f,
                        palmRejectionEnabled = true,
                        pressureSensitivityEnabled = true,
                        stylusButtonEraserEnabled = true,
                        isTextLayerActive = false,
                        onStrokesChanged = { scratchpadStrokes = it },
                        onTextAnnotationsChanged = {}
                    )
                }
            }
        }
    }
}
