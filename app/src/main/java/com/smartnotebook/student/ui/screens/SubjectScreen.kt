package com.smartnotebook.student.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import com.smartnotebook.student.data.local.entity.VideoType
import com.smartnotebook.student.data.repository.NotebookRepository
import com.smartnotebook.student.ui.canvas.NotebookPalette
import com.smartnotebook.student.ui.canvas.PageTemplate
import com.smartnotebook.student.ui.canvas.PenTool
import com.smartnotebook.student.ui.canvas.StylusDrawingCanvas
import com.smartnotebook.student.ui.canvas.TextAnnotation
import com.smartnotebook.student.ui.viewmodel.SubjectViewModel
import com.smartnotebook.student.util.PdfAndBackupExporter
import java.util.UUID
import kotlin.math.roundToInt

// استوديو الدراسة الكامل للمادة: دفتر محفوظ في Room + شريط أدوات القلم + نوافذ PDF والفيديو العائمة
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectScreen(
    onBack: () -> Unit,
    onOpenPdf: (Long) -> Unit,
    onOpenVideo: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit,
    viewModel: SubjectViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val subject by viewModel.subject.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    val activeNotebook by viewModel.activeNotebook.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val pdfs by viewModel.pdfs.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()

    // حالة أدوات القلم والصفحة الحالية
    var currentPageIdx by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(PenTool.PEN) }
    var activeColor by remember { mutableLongStateOf(settings.defaultPenColor) }
    var strokeWidth by remember { mutableFloatStateOf(settings.defaultPenSize.coerceIn(2f, 24f)) }
    var isTextLayerActive by remember { mutableStateOf(false) }
    var isPageLocked by remember { mutableStateOf(false) }
    var pagePanOffset by remember { mutableStateOf(Offset.Zero) }
    var showTemplateMenu by remember { mutableStateOf(false) }
    var showNotebookMenu by remember { mutableStateOf(false) }
    var showNewNotebookDialog by remember { mutableStateOf(false) }

    val safeIndex = currentPageIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val currentPage = pages.getOrNull(safeIndex)

    // حالة نافذة الفيديو العائمة
    var showFloatingVideo by remember { mutableStateOf(false) }
    var isVideoLocked by remember { mutableStateOf(false) }
    var videoX by remember { mutableFloatStateOf(24f) }
    var videoY by remember { mutableFloatStateOf(24f) }
    var videoW by remember { mutableFloatStateOf(360f) }
    var videoH by remember { mutableFloatStateOf(220f) }

    // حالة نافذة PDF العائمة
    var showFloatingPdf by remember { mutableStateOf(false) }
    var isPdfLocked by remember { mutableStateOf(false) }
    var pdfX by remember { mutableFloatStateOf(24f) }
    var pdfY by remember { mutableFloatStateOf(260f) }
    var pdfW by remember { mutableFloatStateOf(410f) }
    var pdfH by remember { mutableFloatStateOf(340f) }

    var showAddYouTubeDialog by remember { mutableStateOf(false) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = it.lastPathSegment?.substringAfterLast('/') ?: "ملف PDF.pdf"
            viewModel.importPdf(name, it.toString())
            showFloatingPdf = true
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = it.lastPathSegment?.substringAfterLast('/') ?: "فيديو محلي"
            viewModel.addLocalVideo(it.toString(), name, "محاضرات مسجلة")
            showFloatingVideo = true
        }
    }

    val activeVideo = videos.firstOrNull()
    val activePdf = pdfs.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = subject?.name ?: "دفتر المادة",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box {
                            Surface(
                                onClick = { showNotebookMenu = true },
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = activeNotebook?.name ?: "الدفتر",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            DropdownMenu(
                                expanded = showNotebookMenu,
                                onDismissRequest = { showNotebookMenu = false }
                            ) {
                                notebooks.forEach { nb ->
                                    DropdownMenuItem(
                                        text = { Text(nb.name) },
                                        onClick = {
                                            viewModel.selectNotebook(nb.id)
                                            currentPageIdx = 0
                                            showNotebookMenu = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("+ دفتر جديد") },
                                    onClick = {
                                        showNotebookMenu = false
                                        showNewNotebookDialog = true
                                    }
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = isTextLayerActive,
                            onClick = {
                                isTextLayerActive = !isTextLayerActive
                                if (isTextLayerActive && currentPage != null) {
                                    val existing = viewModel.decodeTexts(currentPage)
                                    if (existing.isEmpty()) {
                                        viewModel.updatePageTexts(
                                            currentPage,
                                            listOf(
                                                TextAnnotation(
                                                    UUID.randomUUID().toString(),
                                                    "اكتب نصك هنا...",
                                                    100f,
                                                    100f
                                                )
                                            )
                                        )
                                    }
                                }
                            },
                            leadingIcon = { Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text("نص") }
                        )
                        FilterChip(
                            selected = showFloatingVideo,
                            onClick = { showFloatingVideo = !showFloatingVideo },
                            leadingIcon = { Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text("فيديو") }
                        )
                        FilterChip(
                            selected = showFloatingPdf,
                            onClick = { showFloatingPdf = !showFloatingPdf },
                            leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text("PDF") }
                        )
                        FilterChip(
                            selected = isPageLocked,
                            onClick = { isPageLocked = !isPageLocked },
                            leadingIcon = {
                                Icon(
                                    if (isPageLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text(if (isPageLocked) "مثبت" else "تثبيت") }
                        )
                        IconButton(
                            onClick = {
                                if (pages.isNotEmpty()) {
                                    val pdfFile = PdfAndBackupExporter.exportNotebookToPdf(
                                        context,
                                        activeNotebook?.name ?: subject?.name ?: "Notebook",
                                        pages
                                    )
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        pdfFile
                                    )
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "تصدير الدفتر PDF"))
                                }
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "تصدير PDF")
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp, shadowElevation = 8.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    // شريط أدوات القلم والأشكال والقوالب والصفحات
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StudioToolChip("قلم", activeTool == PenTool.PEN && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.PEN
                        }
                        StudioToolChip("رصاص", activeTool == PenTool.PENCIL && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.PENCIL
                        }
                        StudioToolChip("تحديد", activeTool == PenTool.HIGHLIGHTER && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.HIGHLIGHTER
                        }
                        StudioToolChip("ممحاة", activeTool == PenTool.ERASER && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.ERASER
                        }
                        StudioToolChip("خط", activeTool == PenTool.LINE && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.LINE
                        }
                        StudioToolChip("سهم", activeTool == PenTool.ARROW && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.ARROW
                        }
                        StudioToolChip("مستطيل", activeTool == PenTool.RECTANGLE && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.RECTANGLE
                        }
                        StudioToolChip("دائرة", activeTool == PenTool.CIRCLE && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.CIRCLE
                        }
                        StudioToolChip("تحريك", activeTool == PenTool.SELECT && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.SELECT
                        }

                        if (currentPage != null) {
                            StudioToolChip("+ مربع نص", false) {
                                isTextLayerActive = true
                                val texts = viewModel.decodeTexts(currentPage)
                                viewModel.updatePageTexts(
                                    currentPage,
                                    texts + TextAnnotation(
                                        UUID.randomUUID().toString(),
                                        "ملاحظة جديدة...",
                                        120f + (texts.size * 24f),
                                        120f + (texts.size * 30f)
                                    )
                                )
                            }

                            IconButton(onClick = { viewModel.undo(currentPage) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "تراجع")
                            }
                            IconButton(onClick = { viewModel.redo(currentPage) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "إعادة")
                            }

                            Box {
                                IconButton(onClick = { showTemplateMenu = true }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.GridOn, contentDescription = "قالب الورقة")
                                }
                                DropdownMenu(
                                    expanded = showTemplateMenu,
                                    onDismissRequest = { showTemplateMenu = false }
                                ) {
                                    PageTemplate.entries.forEach { tpl ->
                                        DropdownMenuItem(
                                            text = { Text(tpl.titleAr) },
                                            onClick = {
                                                viewModel.changePageTemplate(currentPage, tpl)
                                                showTemplateMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    val tpl = runCatching { PageTemplate.valueOf(currentPage.templateType) }
                                        .getOrDefault(PageTemplate.RULED_MARGIN)
                                    viewModel.addNewPage(tpl)
                                    currentPageIdx = pages.size
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "صفحة جديدة")
                            }

                            IconButton(
                                onClick = { if (safeIndex > 0) currentPageIdx = safeIndex - 1 },
                                enabled = safeIndex > 0,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "السابقة")
                            }
                            Text(
                                text = "${safeIndex + 1}/${pages.size.coerceAtLeast(1)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            IconButton(
                                onClick = { if (safeIndex < pages.lastIndex) currentPageIdx = safeIndex + 1 },
                                enabled = safeIndex < pages.lastIndex,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "التالية")
                            }
                        }
                    }

                    // شريط الألوان الـ 16 + شريط السماكة
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        NotebookPalette.colors16.forEach { hex ->
                            val isSelected = activeColor == hex
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 26.dp else 20.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        } else Modifier
                                    )
                                    .clickable { activeColor = hex }
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size((strokeWidth * 0.9f).coerceIn(6f, 22f).dp)
                                .clip(CircleShape)
                                .background(Color(activeColor))
                        )
                        Slider(
                            value = strokeWidth,
                            onValueChange = { strokeWidth = it },
                            valueRange = 2f..24f,
                            modifier = Modifier.width(140.dp)
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (currentPage == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val template = runCatching { PageTemplate.valueOf(currentPage.templateType) }
                    .getOrDefault(PageTemplate.RULED_MARGIN)

                StylusDrawingCanvas(
                    strokes = viewModel.decodeStrokes(currentPage),
                    textAnnotations = viewModel.decodeTexts(currentPage),
                    template = template,
                    backgroundColor = currentPage.backgroundColor,
                    activeTool = activeTool,
                    activeColor = activeColor,
                    strokeWidth = strokeWidth,
                    palmRejectionEnabled = settings.palmRejectionEnabled,
                    pressureSensitivityEnabled = settings.pressureSensitivityEnabled,
                    stylusButtonEraserEnabled = settings.stylusSideButtonEraser,
                    isTextLayerActive = isTextLayerActive,
                    isPageLocked = isPageLocked,
                    onStrokesChanged = { viewModel.updatePageStrokes(currentPage, it) },
                    onTextAnnotationsChanged = { viewModel.updatePageTexts(currentPage, it) },
                    onViewportTransformChanged = { _, pan -> pagePanOffset = pan }
                )
            }

            // نافذة الفيديو العائمة: عند القفل تُربط بإحداثيات الورقة نفسها فتتحرك معها
            if (showFloatingVideo) {
                val displayVideoX = if (isVideoLocked) videoX + pagePanOffset.x else videoX
                val displayVideoY = if (isVideoLocked) videoY + pagePanOffset.y else videoY
                Box(
                    modifier = Modifier
                        .offset { IntOffset(displayVideoX.roundToInt(), displayVideoY.roundToInt()) }
                        .size(videoW.dp, videoH.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xCC0F172A))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragIndicator,
                                contentDescription = "تحريك",
                                tint = Color.White,
                                modifier = Modifier.pointerInput(isVideoLocked) {
                                    if (!isVideoLocked) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            videoX = (videoX + dragAmount.x).coerceAtLeast(0f)
                                            videoY = (videoY + dragAmount.y).coerceAtLeast(0f)
                                        }
                                    }
                                }
                            )
                            Text(
                                text = activeVideo?.title ?: "فيديو المحاضرة",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                            )
                            Row {
                                TextButton(onClick = { showAddYouTubeDialog = true }) {
                                    Text("+", color = Color.White)
                                }
                                IconButton(
                                    onClick = {
                                        if (!isVideoLocked) {
                                            videoX -= pagePanOffset.x
                                            videoY -= pagePanOffset.y
                                            isVideoLocked = true
                                        } else {
                                            videoX += pagePanOffset.x
                                            videoY += pagePanOffset.y
                                            isVideoLocked = false
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        if (isVideoLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = "تثبيت على الورقة",
                                        tint = if (isVideoLocked) Color(0xFFFBBF24) else Color.White
                                    )
                                }
                                IconButton(
                                    onClick = { showFloatingVideo = false },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.VisibilityOff, contentDescription = "إخفاء", tint = Color.White)
                                }
                            }
                        }

                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            if (activeVideo != null) {
                                if (activeVideo.type == VideoType.YOUTUBE) {
                                    val ytId = NotebookRepository.extractYouTubeId(activeVideo.url)
                                    AndroidView(
                                        factory = { ctx ->
                                            YouTubePlayerView(ctx).apply {
                                                layoutParams = ViewGroup.LayoutParams(
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                    ViewGroup.LayoutParams.MATCH_PARENT
                                                )
                                                lifecycleOwner.lifecycle.addObserver(this)
                                                addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
                                                    override fun onReady(youTubePlayer: YouTubePlayer) {
                                                        youTubePlayer.cueVideo(ytId, activeVideo.lastPosition / 1000f)
                                                    }
                                                })
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val exo = remember(activeVideo.uri) {
                                        ExoPlayer.Builder(context).build().apply {
                                            setMediaItem(MediaItem.fromUri(Uri.parse(activeVideo.uri)))
                                            seekTo(activeVideo.lastPosition)
                                            prepare()
                                        }
                                    }
                                    DisposableEffect(exo) {
                                        onDispose { exo.release() }
                                    }
                                    AndroidView(
                                        factory = { ctx -> PlayerView(ctx).apply { player = exo } },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                TextButton(
                                    onClick = { showAddYouTubeDialog = true },
                                    modifier = Modifier.align(Alignment.Center)
                                ) {
                                    Text("+ أضف فيديو يوتيوب أو من الجهاز", color = Color.White)
                                }
                            }
                        }
                    }

                    if (!isVideoLocked) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .background(Color(0x990F172A), RoundedCornerShape(topStart = 8.dp))
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        videoW = (videoW + drag.x / 2f).coerceIn(240f, 840f)
                                        videoH = (videoH + drag.y / 2f).coerceIn(150f, 540f)
                                    }
                                }
                        )
                    }
                }
            }

            // نافذة الـ PDF العائمة: تعرض صفحات PDF مباشرة بالتمرير المستمر داخل النافذة عبر PdfRenderer
            if (showFloatingPdf) {
                val displayPdfX = if (isPdfLocked) pdfX + pagePanOffset.x else pdfX
                val displayPdfY = if (isPdfLocked) pdfY + pagePanOffset.y else pdfY
                val floatingRendererHolder = remember(activePdf?.uri) {
                    val uriStr = activePdf?.uri ?: return@remember null
                    runCatching {
                        val pfd = context.contentResolver.openFileDescriptor(Uri.parse(uriStr), "r")
                            ?: return@runCatching null
                        val renderer = PdfRenderer(pfd)
                        Pair(pfd, renderer)
                    }.getOrNull()
                }
                DisposableEffect(floatingRendererHolder) {
                    onDispose {
                        floatingRendererHolder?.second?.close()
                        floatingRendererHolder?.first?.close()
                    }
                }

                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .offset { IntOffset(displayPdfX.roundToInt(), displayPdfY.roundToInt()) }
                        .size(pdfW.dp, pdfH.dp)
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0F172A))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragIndicator,
                                    contentDescription = "تحريك",
                                    tint = Color.White,
                                    modifier = Modifier.pointerInput(isPdfLocked) {
                                        if (!isPdfLocked) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                pdfX = (pdfX + drag.x).coerceAtLeast(0f)
                                                pdfY = (pdfY + drag.y).coerceAtLeast(0f)
                                            }
                                        }
                                    }
                                )
                                Text(
                                    text = activePdf?.name ?: "ملزمة PDF",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                                        Text("+PDF", color = Color.White)
                                    }
                                    if (activePdf != null) {
                                        IconButton(
                                            onClick = { onOpenPdf(activePdf.id) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.OpenInFull, contentDescription = "ملء الشاشة", tint = Color.White)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            if (!isPdfLocked) {
                                                pdfX -= pagePanOffset.x
                                                pdfY -= pagePanOffset.y
                                                isPdfLocked = true
                                            } else {
                                                pdfX += pagePanOffset.x
                                                pdfY += pagePanOffset.y
                                                isPdfLocked = false
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            if (isPdfLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                            contentDescription = "تثبيت على الورقة",
                                            tint = if (isPdfLocked) Color(0xFFFBBF24) else Color.White
                                        )
                                    }
                                    IconButton(
                                        onClick = { showFloatingPdf = false },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.VisibilityOff, contentDescription = "إخفاء", tint = Color.White)
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(Color(0xFFE2E8F0)),
                                contentAlignment = Alignment.Center
                            ) {
                                val renderer = floatingRendererHolder?.second
                                if (activePdf != null && renderer != null && renderer.pageCount > 0) {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize().padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items((0 until renderer.pageCount).toList()) { pageIdx ->
                                            val bmp = remember(floatingRendererHolder, pageIdx) {
                                                runCatching {
                                                    renderer.openPage(pageIdx).use { p ->
                                                        Bitmap.createBitmap(
                                                            (p.width * 1.6f).roundToInt().coerceAtLeast(1),
                                                            (p.height * 1.6f).roundToInt().coerceAtLeast(1),
                                                            Bitmap.Config.ARGB_8888
                                                        ).also { b ->
                                                            p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                                        }
                                                    }
                                                }.getOrNull()
                                            }
                                            bmp?.let {
                                                Image(
                                                    bitmap = it.asImageBitmap(),
                                                    contentDescription = "صفحة ${pageIdx + 1}",
                                                    contentScale = ContentScale.FillWidth,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.White)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    TextButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                                        Text("+ استيراد ملف PDF من الجهاز")
                                    }
                                }
                            }
                        }

                        if (!isPdfLocked) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(24.dp)
                                    .background(Color(0x990F172A), RoundedCornerShape(topStart = 8.dp))
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            pdfW = (pdfW + drag.x / 2f).coerceIn(260f, 880f)
                                            pdfH = (pdfH + drag.y / 2f).coerceIn(200f, 640f)
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddYouTubeDialog) {
        var url by remember { mutableStateOf("") }
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddYouTubeDialog = false },
            title = { Text("إضافة فيديو") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("رابط يوتيوب") })
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الدرس") })
                    TextButton(onClick = {
                        showAddYouTubeDialog = false
                        videoPicker.launch(arrayOf("video/*"))
                    }) { Text("أو اختر فيديو محلي") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addYouTubeVideo(url, title, "المحاضرات")
                    showFloatingVideo = true
                    showAddYouTubeDialog = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddYouTubeDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showNewNotebookDialog) {
        var nbName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewNotebookDialog = false },
            title = { Text("إنشاء دفتر جديد") },
            text = {
                OutlinedTextField(
                    value = nbName,
                    onValueChange = { nbName = it },
                    label = { Text("اسم الدفتر") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createNotebook(
                        nbName,
                        subject?.color ?: 0xFF1D4ED8,
                        PageTemplate.RULED_MARGIN
                    )
                    currentPageIdx = 0
                    showNewNotebookDialog = false
                }) { Text("إنشاء") }
            },
            dismissButton = { TextButton(onClick = { showNewNotebookDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun StudioToolChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
