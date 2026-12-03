package com.smartnotebook.student.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.view.LayoutInflater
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.delay
import com.smartnotebook.student.R
import com.smartnotebook.student.data.local.entity.VideoType
import com.smartnotebook.student.data.repository.NotebookRepository
import com.smartnotebook.student.ui.canvas.EraserMode
import com.smartnotebook.student.ui.canvas.ImageAnnotation
import com.smartnotebook.student.ui.canvas.NotebookPalette
import com.smartnotebook.student.ui.canvas.PAPER_LEFT
import com.smartnotebook.student.ui.canvas.PAPER_TOP
import com.smartnotebook.student.ui.canvas.PageTemplate
import com.smartnotebook.student.ui.canvas.PenTool
import com.smartnotebook.student.ui.canvas.SelectMode
import com.smartnotebook.student.ui.canvas.StylusDrawingCanvas
import com.smartnotebook.student.ui.canvas.TextAnnotation
import com.smartnotebook.student.ui.viewmodel.SubjectViewModel
import com.smartnotebook.student.util.PdfAndBackupExporter
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

// استوديو التابلت الكامل بنفس تجربة المحاكي: جميع الأدوات بالأعلى لحماية راحة اليد + ورقة دفتر حرة أسفلها + نوافذ PDF والفيديو العائمة
@Composable
fun SubjectScreen(
    onBack: () -> Unit,
    onOpenPdf: (Long) -> Unit,
    onOpenVideo: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit,
    viewModel: SubjectViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val appLayoutDirection = LocalLayoutDirection.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val subject by viewModel.subject.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    val activeNotebook by viewModel.activeNotebook.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val pdfs by viewModel.pdfs.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val quickNotes by viewModel.quickNotes.collectAsStateWithLifecycle()
    val historyTick by viewModel.historyTick.collectAsStateWithLifecycle()

    var currentPageIdx by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(PenTool.PEN) }
    var eraserMode by remember { mutableStateOf(EraserMode.PARTIAL) }
    var selectMode by remember { mutableStateOf(SelectMode.LASSO) }
    var activeColor by remember { mutableLongStateOf(settings.defaultPenColor) }
    var colorSelectTick by remember { mutableIntStateOf(0) }
    var strokeWidth by remember { mutableFloatStateOf(settings.defaultPenSize.coerceIn(2f, 20f)) }
    var stabilizerLevel by remember { mutableIntStateOf(0) }
    var isTextLayerActive by remember { mutableStateOf(false) }
    var isPageLocked by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var resetZoomTrigger by remember { mutableIntStateOf(0) }
    var pagePanOffset by remember { mutableStateOf(Offset.Zero) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    val videoPositionCache = remember { mutableStateMapOf<Long, Long>() }
    val pdfScrollCache = remember { mutableStateMapOf<Long, Pair<Int, Int>>() }

    var showTemplateMenu by remember { mutableStateOf(false) }
    var showNotebookMenu by remember { mutableStateOf(false) }
    var showNewNotebookDialog by remember { mutableStateOf(false) }
    var showQuickNotesDialog by remember { mutableStateOf(false) }
    var notebookToDelete by remember { mutableStateOf<com.smartnotebook.student.data.local.entity.NotebookEntity?>(null) }
    var pageToDelete by remember { mutableStateOf<com.smartnotebook.student.data.local.entity.PageEntity?>(null) }

    val safeIndex = currentPageIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val currentPage = pages.getOrNull(safeIndex)

    // حالة نافذة الفيديو العائمة (موضع الشاشة بالبكسل والحجم بـ dp، أو إحداثيات الورقة عند القفل)
    var showFloatingVideo by remember { mutableStateOf(false) }
    var isVideoLocked by remember { mutableStateOf(false) }
    var videoX by remember { mutableFloatStateOf(40f) }
    var videoY by remember { mutableFloatStateOf(40f) }
    var videoW by remember { mutableFloatStateOf(350f) }
    var videoH by remember { mutableFloatStateOf(220f) }
    var lockedVideoPaperX by remember { mutableFloatStateOf(0f) }
    var lockedVideoPaperY by remember { mutableFloatStateOf(0f) }
    var lockedVideoPaperW by remember { mutableFloatStateOf(350f) }
    var lockedVideoPaperH by remember { mutableFloatStateOf(220f) }

    // حالة نافذة PDF العائمة
    var showFloatingPdf by remember { mutableStateOf(false) }
    var isPdfLocked by remember { mutableStateOf(false) }
    var pdfX by remember { mutableFloatStateOf(40f) }
    var pdfY by remember { mutableFloatStateOf(280f) }
    var pdfW by remember { mutableFloatStateOf(400f) }
    var pdfH by remember { mutableFloatStateOf(340f) }
    var lockedPdfPaperX by remember { mutableFloatStateOf(0f) }
    var lockedPdfPaperY by remember { mutableFloatStateOf(0f) }
    var lockedPdfPaperW by remember { mutableFloatStateOf(400f) }
    var lockedPdfPaperH by remember { mutableFloatStateOf(340f) }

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

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val page = currentPage ?: return@rememberLauncherForActivityResult
        uri?.let { pickedUri ->
            savePickedImageToInternalStorage(context, pickedUri)?.let { saved ->
                val currentImages = viewModel.decodeImages(page)
                val offsetIdx = currentImages.size % 5
                isTextLayerActive = false
                activeTool = PenTool.SELECT
                viewModel.updatePageImages(
                    page,
                    currentImages + ImageAnnotation(
                        id = UUID.randomUUID().toString(),
                        uri = saved.path,
                        x = 90f + offsetIdx * 24f,
                        y = 90f + offsetIdx * 28f,
                        width = saved.widthDp,
                        height = saved.heightDp
                    )
                )
            }
        }
    }

    val activeVideo = videos.firstOrNull()
    val activePdf = pdfs.firstOrNull()

    Scaffold(
        containerColor = Color(0xFFE2E8F0),
        topBar = {
            Surface(
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                    // السطر 1: العنوان + الدفاتر + تنقل الصفحات + الملاحظات + التصدير
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "رجوع",
                                    tint = Color(0xFF0F172A)
                                )
                            }
                            Text(
                                text = subject?.name ?: "دفتر المادة",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box {
                                Surface(
                                    onClick = { showNotebookMenu = true },
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = activeNotebook?.name ?: "الدفتر الرئيسي",
                                            fontSize = 12.sp,
                                            color = Color(0xFF334155),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            tint = Color(0xFF475569),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showNotebookMenu,
                                    onDismissRequest = { showNotebookMenu = false }
                                ) {
                                    notebooks.forEach { nb ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = nb.name,
                                                    fontWeight = if (nb.id == activeNotebook?.id) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (nb.id == activeNotebook?.id) Color(0xFF1D4ED8) else Color(0xFF0F172A),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = {
                                                        showNotebookMenu = false
                                                        notebookToDelete = nb
                                                    },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "حذف الدفتر",
                                                        tint = Color(0xFFDC2626),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            },
                                            onClick = {
                                                viewModel.selectNotebook(nb.id)
                                                currentPageIdx = 0
                                                showNotebookMenu = false
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("+ دفتر جديد", fontWeight = FontWeight.Medium, color = Color(0xFF1D4ED8)) },
                                        onClick = {
                                            showNotebookMenu = false
                                            showNewNotebookDialog = true
                                        }
                                    )
                                    activeNotebook?.let { curNb ->
                                        DropdownMenuItem(
                                            text = { Text("حذف الدفتر الحالي", color = Color(0xFFDC2626), fontWeight = FontWeight.Medium) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = null,
                                                    tint = Color(0xFFDC2626),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            onClick = {
                                                showNotebookMenu = false
                                                notebookToDelete = curNb
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { if (safeIndex > 0) currentPageIdx = safeIndex - 1 },
                                enabled = safeIndex > 0,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "السابقة",
                                    tint = if (safeIndex > 0) Color(0xFF334155) else Color(0xFFCBD5E1)
                                )
                            }
                            Text(
                                text = "${safeIndex + 1} / ${pages.size.coerceAtLeast(1)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF334155)
                            )
                            IconButton(
                                onClick = { if (safeIndex < pages.lastIndex) currentPageIdx = safeIndex + 1 },
                                enabled = safeIndex < pages.lastIndex,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "التالية",
                                    tint = if (safeIndex < pages.lastIndex) Color(0xFF334155) else Color(0xFFCBD5E1)
                                )
                            }

                            Surface(
                                onClick = {
                                    if (activeNotebook == null) {
                                        showNewNotebookDialog = true
                                    } else {
                                        val tpl = currentPage?.let {
                                            runCatching { PageTemplate.valueOf(it.templateType) }.getOrNull()
                                        } ?: PageTemplate.RULED_MARGIN
                                        viewModel.addNewPage(tpl)
                                        currentPageIdx = pages.size
                                    }
                                },
                                color = Color(0xFF1D4ED8),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text("صفحة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            if (currentPage != null) {
                                IconButton(
                                    onClick = { pageToDelete = currentPage },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "حذف الصفحة",
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { showQuickNotesDialog = true },
                                color = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.StickyNote2, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(14.dp))
                                    Text("ملاحظات", fontSize = 12.sp, color = Color(0xFF334155))
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (pages.isNotEmpty()) {
                                        val viewW = stageSize.width.toFloat().coerceAtLeast(1f)
                                        val viewH = stageSize.height.toFloat().coerceAtLeast(1f)
                                        val paperW = (viewW - 40f).coerceAtLeast(500f)
                                        val paperH = (paperW * 1.28f).coerceAtLeast((viewH - 36f).coerceAtLeast(700f))
                                        val pdfFile = PdfAndBackupExporter.exportNotebookToPdf(
                                            context = context,
                                            notebookName = activeNotebook?.name ?: subject?.name ?: "Notebook",
                                            pages = pages,
                                            sourcePaperWidth = paperW,
                                            sourcePaperHeight = paperH,
                                            sourceDensity = density.density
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
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "تصدير PDF", tint = Color(0xFF475569), modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                    // السطر 2: أزرار التراجع والإعادة مثبتة دائماً + أدوات القلم والنص والصور والفيديو والـ PDF
                    @Suppress("UNUSED_VARIABLE")
                    val canUndoNow = historyTick >= 0 && currentPage != null && viewModel.canUndo(currentPage.id)
                    val canRedoNow = historyTick >= 0 && currentPage != null && viewModel.canRedo(currentPage.id)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // أزرار التراجع والإعادة ظاهرة دائماً دون تمرير جانبي
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = { currentPage?.let { viewModel.undo(it) } },
                                enabled = canUndoNow,
                                color = if (canUndoNow) Color(0xFFF1F5F9) else Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    if (canUndoNow) Color(0xFFCBD5E1) else Color(0xFFE2E8F0),
                                    RoundedCornerShape(8.dp)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "تراجع",
                                        tint = if (canUndoNow) Color(0xFF0F172A) else Color(0xFF94A3B8),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        "تراجع",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (canUndoNow) Color(0xFF0F172A) else Color(0xFF94A3B8)
                                    )
                                }
                            }
                            Surface(
                                onClick = { currentPage?.let { viewModel.redo(it) } },
                                enabled = canRedoNow,
                                color = if (canRedoNow) Color(0xFFF1F5F9) else Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    if (canRedoNow) Color(0xFFCBD5E1) else Color(0xFFE2E8F0),
                                    RoundedCornerShape(8.dp)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Redo,
                                        contentDescription = "إعادة",
                                        tint = if (canRedoNow) Color(0xFF0F172A) else Color(0xFF94A3B8),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        "إعادة",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (canRedoNow) Color(0xFF0F172A) else Color(0xFF94A3B8)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudioLightTool("قلم", activeTool == PenTool.PEN && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.PEN
                            }
                            StudioLightTool("رصاص", activeTool == PenTool.PENCIL && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.PENCIL
                            }
                            StudioLightTool("تحديد", activeTool == PenTool.HIGHLIGHTER && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.HIGHLIGHTER
                            }
                            StudioLightTool("ممحاة", activeTool == PenTool.ERASER && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.ERASER
                            }
                            StudioLightTool("خط", activeTool == PenTool.LINE && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.LINE
                            }
                            StudioLightTool("مربع", activeTool == PenTool.RECTANGLE && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.RECTANGLE
                            }
                            StudioLightTool("دائرة", activeTool == PenTool.CIRCLE && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.CIRCLE
                            }
                            StudioLightTool("سهم", activeTool == PenTool.ARROW && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.ARROW
                            }
                            StudioLightTool("تحريك", activeTool == PenTool.SELECT && !isTextLayerActive) {
                                isTextLayerActive = false; activeTool = PenTool.SELECT
                            }

                            // تحرير النص + مربع نص + صورة نظيفة + فيديو + PDF + تثبيت الصفحة
                            StudioLightChip(
                                label = "تحرير النص",
                                selected = isTextLayerActive,
                                activeBg = Color(0xFF0D9488),
                                icon = Icons.Default.TextFields
                            ) {
                                isTextLayerActive = !isTextLayerActive
                            }

                            if (currentPage != null) {
                                StudioLightChip(
                                    label = "+ مربع نص",
                                    selected = false,
                                    activeBg = Color(0xFF0D9488),
                                    customBg = Color(0xFFF0FDFA),
                                    customFg = Color(0xFF0F766E),
                                    customBorder = Color(0xFF99F6E4)
                                ) {
                                    isTextLayerActive = true
                                    val texts = viewModel.decodeTexts(currentPage)
                                    val offsetIdx = texts.size % 6
                                    viewModel.updatePageTexts(
                                        currentPage,
                                        texts + TextAnnotation(
                                            id = UUID.randomUUID().toString(),
                                            text = "",
                                            x = 100f + offsetIdx * 28f,
                                            y = 100f + offsetIdx * 36f
                                        )
                                    )
                                }

                                StudioLightChip(
                                    label = "صورة",
                                    selected = false,
                                    activeBg = Color(0xFF0284C7),
                                    customBg = Color(0xFFF0F9FF),
                                    customFg = Color(0xFF0369A1),
                                    customBorder = Color(0xFFBAE6FD),
                                    icon = Icons.Default.Image
                                ) {
                                    imagePicker.launch("image/*")
                                }
                            }

                            StudioLightChip(
                                label = "فيديو",
                                selected = showFloatingVideo,
                                activeBg = Color(0xFF1D4ED8),
                                customBg = if (showFloatingVideo) Color(0xFF1D4ED8) else Color(0xFFEFF6FF),
                                customFg = if (showFloatingVideo) Color.White else Color(0xFF1D4ED8),
                                customBorder = Color(0xFFBFDBFE),
                                icon = Icons.Default.PlayCircle
                            ) {
                                showFloatingVideo = !showFloatingVideo
                            }

                            StudioLightChip(
                                label = "PDF",
                                selected = showFloatingPdf,
                                activeBg = Color(0xFFE11D48),
                                customBg = if (showFloatingPdf) Color(0xFFE11D48) else Color(0xFFFFF1F2),
                                customFg = if (showFloatingPdf) Color.White else Color(0xFFBE123C),
                                customBorder = Color(0xFFFECDD3),
                                icon = Icons.Default.PictureAsPdf
                            ) {
                                showFloatingPdf = !showFloatingPdf
                            }

                            StudioLightChip(
                                label = if (isPageLocked) "الصفحة مثبتة" else "تثبيت الصفحة",
                                selected = isPageLocked,
                                activeBg = Color(0xFFF59E0B),
                                activeFg = Color(0xFF0F172A),
                                icon = if (isPageLocked) Icons.Default.Lock else Icons.Default.LockOpen
                            ) {
                                isPageLocked = !isPageLocked
                            }

                            if (currentPage != null) {
                                // شريط التكبير والتصغير المدمج
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFF8FAFC))
                                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 4.dp)
                                ) {
                                    IconButton(
                                        onClick = { if (!isPageLocked) zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.55f) },
                                        enabled = !isPageLocked,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ZoomOut, contentDescription = "تصغير", tint = Color(0xFF475569), modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = "${(zoomScale * 100).roundToInt()}%",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF334155),
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = { if (!isPageLocked) zoomScale = (zoomScale + 0.15f).coerceAtMost(3.5f) },
                                        enabled = !isPageLocked,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ZoomIn, contentDescription = "تكبير", tint = Color(0xFF475569), modifier = Modifier.size(16.dp))
                                    }
                                    if (zoomScale != 1f) {
                                        IconButton(
                                            onClick = { resetZoomTrigger++ },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = "ضبط 100%", tint = Color(0xFF475569), modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }

                                // اختيار قالب الورقة
                                Box {
                                    val tpl = runCatching { PageTemplate.valueOf(currentPage.templateType) }
                                        .getOrDefault(PageTemplate.RULED_MARGIN)
                                    Surface(
                                        onClick = { showTemplateMenu = true },
                                        color = Color(0xFFF8FAFC),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.GridOn, contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(14.dp))
                                            Text(tpl.titleAr, fontSize = 12.sp, color = Color(0xFF334155))
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showTemplateMenu,
                                        onDismissRequest = { showTemplateMenu = false }
                                    ) {
                                        PageTemplate.entries.forEach { itemTpl ->
                                            DropdownMenuItem(
                                                text = { Text(itemTpl.titleAr) },
                                                onClick = {
                                                    viewModel.changePageTemplate(currentPage, itemTpl)
                                                    showTemplateMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                    // السطر 3: الألوان الـ 16 + السُمك + خيار وضع الممحاة (جزئي / كامل)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NotebookPalette.colors16.forEach { hex ->
                            val isSelected = activeColor == hex
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 24.dp else 19.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.5.dp, Color(0xFF2563EB), CircleShape)
                                        } else {
                                            Modifier.border(1.dp, Color(0x22000000), CircleShape)
                                        }
                                    )
                                    .clickable {
                                        activeColor = hex
                                        colorSelectTick++
                                    }
                            )
                        }

                        if (activeTool == PenTool.ERASER && !isTextLayerActive) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = { eraserMode = EraserMode.PARTIAL },
                                color = if (eraserMode == EraserMode.PARTIAL) Color(0xFF1D4ED8) else Color.White,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    if (eraserMode == EraserMode.PARTIAL) Color(0xFF1D4ED8) else Color(0xFFCBD5E1),
                                    RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(
                                    "مسح جزئي",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (eraserMode == EraserMode.PARTIAL) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                onClick = { eraserMode = EraserMode.WHOLE },
                                color = if (eraserMode == EraserMode.WHOLE) Color(0xFF1D4ED8) else Color.White,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    if (eraserMode == EraserMode.WHOLE) Color(0xFF1D4ED8) else Color(0xFFCBD5E1),
                                    RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(
                                    "مسح كامل",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (eraserMode == EraserMode.WHOLE) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (activeTool == PenTool.SELECT && !isTextLayerActive) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = { selectMode = SelectMode.LASSO },
                                color = if (selectMode == SelectMode.LASSO) Color(0xFF1D4ED8) else Color.White,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    if (selectMode == SelectMode.LASSO) Color(0xFF1D4ED8) else Color(0xFFCBD5E1),
                                    RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(
                                    "تحديد بالحبل",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (selectMode == SelectMode.LASSO) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                onClick = { selectMode = SelectMode.SINGLE },
                                color = if (selectMode == SelectMode.SINGLE) Color(0xFF1D4ED8) else Color.White,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    if (selectMode == SelectMode.SINGLE) Color(0xFF1D4ED8) else Color(0xFFCBD5E1),
                                    RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(
                                    "عنصر واحد",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (selectMode == SelectMode.SINGLE) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (activeTool == PenTool.ERASER && !isTextLayerActive) "حجم الممحاة" else "السُمك",
                            fontSize = 12.sp,
                            color = Color(0xFF475569)
                        )
                        Slider(
                            value = strokeWidth,
                            onValueChange = { strokeWidth = it },
                            valueRange = 2f..18f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF1D4ED8),
                                activeTrackColor = Color(0xFF1D4ED8)
                            ),
                            modifier = Modifier.width(110.dp).height(26.dp)
                        )
                        Text(
                            text = "${strokeWidth.roundToInt()}px",
                            fontSize = 11.sp,
                            color = Color(0xFF475569)
                        )

                        if (!isTextLayerActive && (activeTool == PenTool.PEN || activeTool == PenTool.PENCIL || activeTool == PenTool.HIGHLIGHTER)) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "ثبات الخط",
                                fontSize = 12.sp,
                                color = Color(0xFF475569)
                            )
                            Slider(
                                value = stabilizerLevel.toFloat(),
                                onValueChange = { stabilizerLevel = it.roundToInt().coerceIn(0, 10) },
                                valueRange = 0f..10f,
                                steps = 9,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF0D9488),
                                    activeTrackColor = Color(0xFF0D9488)
                                ),
                                modifier = Modifier.width(96.dp).height(26.dp)
                            )
                            Text(
                                text = "$stabilizerLevel",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (stabilizerLevel > 0) Color(0xFF0F766E) else Color(0xFF64748B)
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0xFFCBD5E1), thickness = 1.dp)
                }
            }
        }
    ) { padding ->
        val currentZoomState by rememberUpdatedState(zoomScale)
        val currentPanState by rememberUpdatedState(pagePanOffset)
        val currentStageSize by rememberUpdatedState(stageSize)

        // تغليف ساحة الورقة والنوافذ العائمة بإحداثيات LTR فعلية لمنع انعكاس اليمين واليسار عند السحب والتكبير
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .navigationBarsPadding()
                    .clipToBounds()
                    .onSizeChanged { stageSize = it }
            ) {
                if (activeNotebook == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "لا يوجد دفتر في هذه المادة",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF334155)
                            )
                            Button(
                                onClick = { showNewNotebookDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8))
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إنشاء دفتر جديد")
                            }
                        }
                    }
                } else if (currentPage == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF1D4ED8))
                    }
                } else {
                    val template = runCatching { PageTemplate.valueOf(currentPage.templateType) }
                        .getOrDefault(PageTemplate.RULED_MARGIN)

                    androidx.compose.runtime.key(currentPage.id) {
                        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                            StylusDrawingCanvas(
                                strokes = viewModel.decodeStrokes(currentPage),
                                textAnnotations = viewModel.decodeTexts(currentPage),
                                imageAnnotations = viewModel.decodeImages(currentPage),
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
                                eraserMode = eraserMode,
                                selectMode = selectMode,
                                stabilizerLevel = stabilizerLevel,
                                colorSelectTick = colorSelectTick,
                                showZoomControls = false,
                                zoomScale = zoomScale,
                                onZoomScaleChange = { zoomScale = it },
                                resetZoomTrigger = resetZoomTrigger,
                                onStrokesChanged = { viewModel.updatePageStrokes(currentPage, it) },
                                onTextAnnotationsChanged = { viewModel.updatePageTexts(currentPage, it) },
                                onImageAnnotationsChanged = { viewModel.updatePageImages(currentPage, it) },
                                onViewportTransformChanged = { _, pan -> pagePanOffset = pan }
                            )
                        }
                    }
                }

                // نافذة الفيديو النظيفة بدون إطار أو شريط علوي مزعج + شريط تحكم خارجي عائم فقط عند فك القفل
                if (showFloatingVideo) {
                    val displayVideoX = if (isVideoLocked) {
                        (lockedVideoPaperX + PAPER_LEFT) * zoomScale + pagePanOffset.x
                    } else videoX
                    val displayVideoY = if (isVideoLocked) {
                        (lockedVideoPaperY + PAPER_TOP) * zoomScale + pagePanOffset.y
                    } else videoY
                    val baseVideoW = if (isVideoLocked) {
                        with(density) { lockedVideoPaperW.toDp() }.coerceAtLeast(24.dp)
                    } else videoW.dp
                    val baseVideoH = if (isVideoLocked) {
                        with(density) { lockedVideoPaperH.toDp() }.coerceAtLeast(18.dp)
                    } else videoH.dp
                    val visualVideoWpx = if (isVideoLocked) lockedVideoPaperW * zoomScale else with(density) { videoW.dp.toPx() }
                    val visualVideoHpx = if (isVideoLocked) lockedVideoPaperH * zoomScale else with(density) { videoH.dp.toPx() }

                    Box(
                        modifier = Modifier
                            .absoluteOffset { IntOffset(displayVideoX.roundToInt(), displayVideoY.roundToInt()) }
                            .then(
                                if (isVideoLocked) {
                                    Modifier.graphicsLayer {
                                        scaleX = zoomScale
                                        scaleY = zoomScale
                                        transformOrigin = TransformOrigin(0f, 0f)
                                    }
                                } else Modifier
                            )
                            .size(baseVideoW, baseVideoH)
                            .background(Color.Black)
                            .then(
                                if (!isVideoLocked) {
                                    Modifier.border(1.dp, Color(0xFF0284C7))
                                } else Modifier
                            )
                    ) {
                        if (activeVideo != null) {
                            if (activeVideo.type == VideoType.YOUTUBE) {
                                val ytId = NotebookRepository.extractYouTubeId(activeVideo.url)
                                androidx.compose.runtime.key(activeVideo.id, activeVideo.url) {
                                    var ytViewRef by remember { mutableStateOf<YouTubePlayerView?>(null) }
                                    DisposableEffect(activeVideo.id) {
                                        onDispose {
                                            videoPositionCache[activeVideo.id]?.let { savedMs ->
                                                viewModel.updateVideoPosition(activeVideo, savedMs)
                                            }
                                            ytViewRef?.let { view ->
                                                lifecycleOwner.lifecycle.removeObserver(view)
                                                view.release()
                                            }
                                            ytViewRef = null
                                        }
                                    }
                                    AndroidView(
                                        factory = { ctx ->
                                            val startSec = ((videoPositionCache[activeVideo.id] ?: activeVideo.lastPosition) / 1000f).coerceAtLeast(0f)
                                            YouTubePlayerView(ctx).apply {
                                                layoutParams = ViewGroup.LayoutParams(
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                    ViewGroup.LayoutParams.MATCH_PARENT
                                                )
                                                lifecycleOwner.lifecycle.addObserver(this)
                                                addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
                                                    override fun onReady(youTubePlayer: YouTubePlayer) {
                                                        youTubePlayer.cueVideo(ytId, startSec)
                                                    }

                                                    override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                                                        val ms = (second * 1000f).toLong()
                                                        if (ms > 0L) {
                                                            videoPositionCache[activeVideo.id] = ms
                                                        }
                                                    }

                                                    override fun onStateChange(
                                                        youTubePlayer: YouTubePlayer,
                                                        state: PlayerConstants.PlayerState
                                                    ) {
                                                        if (state == PlayerConstants.PlayerState.PAUSED || state == PlayerConstants.PlayerState.ENDED) {
                                                            videoPositionCache[activeVideo.id]?.let { savedMs ->
                                                                viewModel.updateVideoPosition(activeVideo, savedMs)
                                                            }
                                                        }
                                                    }
                                                })
                                                ytViewRef = this
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                val initialPos = videoPositionCache[activeVideo.id] ?: activeVideo.lastPosition
                                val exo = remember(activeVideo.id, activeVideo.uri) {
                                    ExoPlayer.Builder(context).build().apply {
                                        setMediaItem(MediaItem.fromUri(Uri.parse(activeVideo.uri)))
                                        if (initialPos > 0L) seekTo(initialPos)
                                        prepare()
                                    }
                                }
                                LaunchedEffect(exo, activeVideo.id) {
                                    while (true) {
                                        delay(400L)
                                        val pos = exo.currentPosition
                                        if (pos > 0L || (exo.playbackState == Player.STATE_READY && exo.isPlaying)) {
                                            videoPositionCache[activeVideo.id] = pos
                                        }
                                    }
                                }
                                DisposableEffect(exo, activeVideo.id) {
                                    onDispose {
                                        val pos = exo.currentPosition
                                        val finalPos = if (pos > 0L || exo.playbackState == Player.STATE_ENDED) {
                                            pos
                                        } else {
                                            videoPositionCache[activeVideo.id] ?: activeVideo.lastPosition
                                        }
                                        videoPositionCache[activeVideo.id] = finalPos
                                        viewModel.updateVideoPosition(activeVideo, finalPos)
                                        exo.release()
                                    }
                                }
                                AndroidView(
                                    factory = { ctx ->
                                        (LayoutInflater.from(ctx).inflate(
                                            R.layout.texture_player_view,
                                            null,
                                            false
                                        ) as PlayerView).apply {
                                            player = exo
                                        }
                                    },
                                    update = { pv ->
                                        if (pv.player !== exo) pv.player = exo
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            TextButton(
                                onClick = { showAddYouTubeDialog = true },
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Text("+ أضف فيديو", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }

                    // أزرار التحكم الخارجية (خارج حدود الفيديو تماماً حتى لا تغطي الفيديو أو تصنع إطاراً)
                    val toggleVideoLock = {
                        val z = currentZoomState.coerceAtLeast(0.1f)
                        val pan = currentPanState
                        if (!isVideoLocked) {
                            val wPx = with(density) { videoW.dp.toPx() }
                            val hPx = with(density) { videoH.dp.toPx() }
                            lockedVideoPaperX = (videoX - pan.x) / z - PAPER_LEFT
                            lockedVideoPaperY = (videoY - pan.y) / z - PAPER_TOP
                            lockedVideoPaperW = wPx / z
                            lockedVideoPaperH = hPx / z
                            isVideoLocked = true
                        } else {
                            val nextW = with(density) { (lockedVideoPaperW * z).toDp().value }.coerceIn(110f, 880f)
                            val nextH = with(density) { (lockedVideoPaperH * z).toDp().value }.coerceIn(80f, 640f)
                            val wPx = with(density) { nextW.dp.toPx() }
                            val hPx = with(density) { nextH.dp.toPx() }
                            val sw = currentStageSize.width.toFloat()
                            val sh = currentStageSize.height.toFloat()
                            val maxX = if (sw > 0f) (sw - wPx).coerceAtLeast(0f) else 2400f
                            val maxY = if (sh > 0f) (sh - hPx).coerceAtLeast(0f) else 2400f
                            videoW = nextW
                            videoH = nextH
                            videoX = ((lockedVideoPaperX + PAPER_LEFT) * z + pan.x).coerceIn(0f, maxX)
                            videoY = ((lockedVideoPaperY + PAPER_TOP) * z + pan.y).coerceIn(0f, maxY)
                            isVideoLocked = false
                        }
                    }

                    val barGapPx = with(density) { 32.dp.toPx() }
                    val controlBarY = if (displayVideoY >= barGapPx) displayVideoY - barGapPx else displayVideoY + visualVideoHpx + 4f

                    if (isVideoLocked) {
                        Box(
                            modifier = Modifier
                                .absoluteOffset { IntOffset(displayVideoX.roundToInt(), controlBarY.roundToInt()) }
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0x990F172A))
                                .clickable { toggleVideoLock() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = "فك تثبيت الفيديو",
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                            Surface(
                                color = Color(0xEB0F172A),
                                shape = RoundedCornerShape(8.dp),
                                shadowElevation = 4.dp,
                                modifier = Modifier.absoluteOffset {
                                    IntOffset(displayVideoX.roundToInt(), controlBarY.roundToInt())
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.pointerInput(Unit) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val wPx = with(density) { videoW.dp.toPx() }
                                                val hPx = with(density) { videoH.dp.toPx() }
                                                val sw = currentStageSize.width.toFloat()
                                                val sh = currentStageSize.height.toFloat()
                                                val maxX = if (sw > 0f) (sw - wPx).coerceAtLeast(0f) else 2400f
                                                val maxY = if (sh > 0f) (sh - hPx).coerceAtLeast(0f) else 2400f
                                                videoX = (videoX + dragAmount.x).coerceIn(0f, maxX)
                                                videoY = (videoY + dragAmount.y).coerceIn(0f, maxY)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.DragIndicator,
                                            contentDescription = "تحريك",
                                            tint = Color(0xFF93C5FD),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text("تحريك", color = Color.White, fontSize = 10.sp)
                                    }
                                    TextButton(
                                        onClick = { showAddYouTubeDialog = true },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 24.dp)
                                    ) {
                                        Text("+", color = Color.White, fontSize = 13.sp)
                                    }
                                    if (activeVideo != null) {
                                        IconButton(
                                            onClick = {
                                                val cached = videoPositionCache[activeVideo.id]
                                                if (cached != null) viewModel.updateVideoPosition(activeVideo, cached)
                                                onOpenVideo(activeVideo.id)
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.OpenInFull, contentDescription = "ملء الشاشة", tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = toggleVideoLock,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.LockOpen, contentDescription = "تثبيت", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (activeVideo != null) {
                                                videoPositionCache[activeVideo.id]?.let { savedMs ->
                                                    viewModel.updateVideoPosition(activeVideo, savedMs)
                                                }
                                            }
                                            showFloatingVideo = false
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.VisibilityOff, contentDescription = "إخفاء", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }

                        // مقبض تغيير الحجم الدائري على الزاوية السفلية مثل الصور
                        val handleOffsetPx = with(density) { 12.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .absoluteOffset {
                                    IntOffset(
                                        (displayVideoX + visualVideoWpx - handleOffsetPx).roundToInt(),
                                        (displayVideoY + visualVideoHpx - handleOffsetPx).roundToInt()
                                    )
                                }
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0284C7))
                                .border(1.5.dp, Color.White, CircleShape)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        videoW = (videoW + drag.x / density.density).coerceIn(110f, 880f)
                                        videoH = (videoH + drag.y / density.density).coerceIn(80f, 620f)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.OpenWith, contentDescription = "تغيير الحجم", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }

                // نافذة الـ PDF النظيفة بدون إطار مزعج وبنفس سلوك الصور عند التثبيت والتكبير
                if (showFloatingPdf) {
                    val displayPdfX = if (isPdfLocked) {
                        (lockedPdfPaperX + PAPER_LEFT) * zoomScale + pagePanOffset.x
                    } else pdfX
                    val displayPdfY = if (isPdfLocked) {
                        (lockedPdfPaperY + PAPER_TOP) * zoomScale + pagePanOffset.y
                    } else pdfY
                    val basePdfW = if (isPdfLocked) {
                        with(density) { lockedPdfPaperW.toDp() }.coerceAtLeast(24.dp)
                    } else pdfW.dp
                    val basePdfH = if (isPdfLocked) {
                        with(density) { lockedPdfPaperH.toDp() }.coerceAtLeast(24.dp)
                    } else pdfH.dp
                    val visualPdfWpx = if (isPdfLocked) lockedPdfPaperW * zoomScale else with(density) { pdfW.dp.toPx() }
                    val visualPdfHpx = if (isPdfLocked) lockedPdfPaperH * zoomScale else with(density) { pdfH.dp.toPx() }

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

                    Box(
                        modifier = Modifier
                            .absoluteOffset { IntOffset(displayPdfX.roundToInt(), displayPdfY.roundToInt()) }
                            .then(
                                if (isPdfLocked) {
                                    Modifier.graphicsLayer {
                                        scaleX = zoomScale
                                        scaleY = zoomScale
                                        transformOrigin = TransformOrigin(0f, 0f)
                                    }
                                } else Modifier
                            )
                            .size(basePdfW, basePdfH)
                            .background(Color.White)
                            .then(
                                if (!isPdfLocked) {
                                    Modifier.border(1.dp, Color(0xFF0284C7))
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val renderer = floatingRendererHolder?.second
                        if (activePdf != null && renderer != null && renderer.pageCount > 0) {
                            androidx.compose.runtime.key(activePdf.id) {
                                val cachedScroll = pdfScrollCache[activePdf.id]
                                val initialIdx = (cachedScroll?.first ?: activePdf.lastPage).coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                                val initialOff = (cachedScroll?.second ?: 0).coerceAtLeast(0)
                                val pdfListState = rememberLazyListState(
                                    initialFirstVisibleItemIndex = initialIdx,
                                    initialFirstVisibleItemScrollOffset = initialOff
                                )
                                LaunchedEffect(pdfListState.firstVisibleItemIndex, pdfListState.firstVisibleItemScrollOffset) {
                                    pdfScrollCache[activePdf.id] =
                                        pdfListState.firstVisibleItemIndex to pdfListState.firstVisibleItemScrollOffset
                                }
                                DisposableEffect(activePdf.id) {
                                    onDispose {
                                        val idx = pdfListState.firstVisibleItemIndex
                                        val off = pdfListState.firstVisibleItemScrollOffset
                                        pdfScrollCache[activePdf.id] = idx to off
                                        viewModel.updatePdfLastPage(activePdf, idx)
                                    }
                                }
                                LazyColumn(
                                    state = pdfListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                                    .background(Color.White)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            TextButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                                Text("+ PDF", fontSize = 12.sp)
                            }
                        }
                    }

                    val togglePdfLock = {
                        val z = currentZoomState.coerceAtLeast(0.1f)
                        val pan = currentPanState
                        if (!isPdfLocked) {
                            val wPx = with(density) { pdfW.dp.toPx() }
                            val hPx = with(density) { pdfH.dp.toPx() }
                            lockedPdfPaperX = (pdfX - pan.x) / z - PAPER_LEFT
                            lockedPdfPaperY = (pdfY - pan.y) / z - PAPER_TOP
                            lockedPdfPaperW = wPx / z
                            lockedPdfPaperH = hPx / z
                            isPdfLocked = true
                        } else {
                            val nextW = with(density) { (lockedPdfPaperW * z).toDp().value }.coerceIn(130f, 880f)
                            val nextH = with(density) { (lockedPdfPaperH * z).toDp().value }.coerceIn(110f, 640f)
                            val wPx = with(density) { nextW.dp.toPx() }
                            val hPx = with(density) { nextH.dp.toPx() }
                            val sw = currentStageSize.width.toFloat()
                            val sh = currentStageSize.height.toFloat()
                            val maxX = if (sw > 0f) (sw - wPx).coerceAtLeast(0f) else 2400f
                            val maxY = if (sh > 0f) (sh - hPx).coerceAtLeast(0f) else 2400f
                            pdfW = nextW
                            pdfH = nextH
                            pdfX = ((lockedPdfPaperX + PAPER_LEFT) * z + pan.x).coerceIn(0f, maxX)
                            pdfY = ((lockedPdfPaperY + PAPER_TOP) * z + pan.y).coerceIn(0f, maxY)
                            isPdfLocked = false
                        }
                    }

                    val barGapPx = with(density) { 32.dp.toPx() }
                    val controlBarY = if (displayPdfY >= barGapPx) displayPdfY - barGapPx else displayPdfY + visualPdfHpx + 4f

                    if (isPdfLocked) {
                        Box(
                            modifier = Modifier
                                .absoluteOffset { IntOffset(displayPdfX.roundToInt(), controlBarY.roundToInt()) }
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0x990F172A))
                                .clickable { togglePdfLock() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = "فك تثبيت PDF",
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                            Surface(
                                color = Color(0xEB0F172A),
                                shape = RoundedCornerShape(8.dp),
                                shadowElevation = 4.dp,
                                modifier = Modifier.absoluteOffset {
                                    IntOffset(displayPdfX.roundToInt(), controlBarY.roundToInt())
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.pointerInput(Unit) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val wPx = with(density) { pdfW.dp.toPx() }
                                                val hPx = with(density) { pdfH.dp.toPx() }
                                                val sw = currentStageSize.width.toFloat()
                                                val sh = currentStageSize.height.toFloat()
                                                val maxX = if (sw > 0f) (sw - wPx).coerceAtLeast(0f) else 2400f
                                                val maxY = if (sh > 0f) (sh - hPx).coerceAtLeast(0f) else 2400f
                                                pdfX = (pdfX + drag.x).coerceIn(0f, maxX)
                                                pdfY = (pdfY + drag.y).coerceIn(0f, maxY)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.DragIndicator,
                                            contentDescription = "تحريك",
                                            tint = Color(0xFF93C5FD),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text("تحريك", color = Color.White, fontSize = 10.sp)
                                    }
                                    TextButton(
                                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.defaultMinSize(minWidth = 26.dp, minHeight = 24.dp)
                                    ) {
                                        Text("+PDF", color = Color.White, fontSize = 10.sp)
                                    }
                                    if (activePdf != null) {
                                        IconButton(
                                            onClick = {
                                                pdfScrollCache[activePdf.id]?.first?.let { idx ->
                                                    viewModel.updatePdfLastPage(activePdf, idx)
                                                }
                                                onOpenPdf(activePdf.id)
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.OpenInFull, contentDescription = "ملء الشاشة", tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = togglePdfLock,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.LockOpen, contentDescription = "تثبيت", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (activePdf != null) {
                                                pdfScrollCache[activePdf.id]?.first?.let { idx ->
                                                    viewModel.updatePdfLastPage(activePdf, idx)
                                                }
                                            }
                                            showFloatingPdf = false
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.VisibilityOff, contentDescription = "إخفاء", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }

                        val handleOffsetPx = with(density) { 12.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .absoluteOffset {
                                    IntOffset(
                                        (displayPdfX + visualPdfWpx - handleOffsetPx).roundToInt(),
                                        (displayPdfY + visualPdfHpx - handleOffsetPx).roundToInt()
                                    )
                                }
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0284C7))
                                .border(1.5.dp, Color.White, CircleShape)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        pdfW = (pdfW + drag.x / density.density).coerceIn(130f, 880f)
                                        pdfH = (pdfH + drag.y / density.density).coerceIn(110f, 640f)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.OpenWith, contentDescription = "تغيير الحجم", tint = Color.White, modifier = Modifier.size(13.dp))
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

    notebookToDelete?.let { targetNb ->
        AlertDialog(
            onDismissRequest = { notebookToDelete = null },
            title = { Text("حذف الدفتر") },
            text = { Text("هل أنت متأكد من حذف دفتر \"${targetNb.name}\" وجميع صفحاته نهائياً؟") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteNotebook(targetNb)
                    currentPageIdx = 0
                    notebookToDelete = null
                }) { Text("حذف", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { notebookToDelete = null }) { Text("إلغاء") }
            }
        )
    }

    pageToDelete?.let { targetPage ->
        AlertDialog(
            onDismissRequest = { pageToDelete = null },
            title = { Text("حذف الصفحة") },
            text = {
                Text(
                    if (pages.size <= 1) {
                        "هذه هي الصفحة الوحيدة في الدفتر. عند حذفها سيتم تفريغها وبدء صفحة جديدة نظيفة، هل تريد المتابعة؟"
                    } else {
                        "هل أنت متأكد من حذف الصفحة رقم ${safeIndex + 1}؟"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePage(targetPage)
                    currentPageIdx = (safeIndex - 1).coerceAtLeast(0)
                    pageToDelete = null
                }) { Text("حذف", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pageToDelete = null }) { Text("إلغاء") }
            }
        )
    }

    if (showQuickNotesDialog) {
        var newNoteText by remember { mutableStateOf("") }
        var newTaskText by remember { mutableStateOf("") }
        val existingTodoNote = quickNotes.firstOrNull { isTodoNoteContent(it.content) }
        val todoTasks = existingTodoNote?.let { decodeTodoItems(it.content) }.orEmpty()
        val regularNotes = quickNotes.filterNot { isTodoNoteContent(it.content) }

        AlertDialog(
            onDismissRequest = { showQuickNotesDialog = false },
            title = { Text("الملاحظات السريعة وقائمة المهام") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 1. إضافة ملاحظة سريعة
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newNoteText,
                            onValueChange = { newNoteText = it },
                            placeholder = { Text("اكتب ملاحظة سريعة...") },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (newNoteText.isNotBlank()) {
                                    viewModel.addQuickNote(context, newNoteText.trim(), 0xFFFEF3C7, null)
                                    newNoteText = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8))
                        ) { Text("حفظ") }
                    }

                    // 2. إضافة مهمة إلى قائمة المهام أسفل إضافة الملاحظة مباشرة
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newTaskText,
                            onValueChange = { newTaskText = it },
                            placeholder = { Text("أضف مهمة إلى قائمة المهام...") },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val trimmed = newTaskText.trim()
                                if (trimmed.isNotEmpty()) {
                                    val updatedTasks = todoTasks + TodoTaskItem(trimmed, done = false)
                                    val encoded = encodeTodoItems(updatedTasks)
                                    if (existingTodoNote != null) {
                                        viewModel.updateQuickNoteContent(existingTodoNote, encoded)
                                    } else {
                                        viewModel.addQuickNote(context, encoded, 0xFFEFF6FF, null)
                                    }
                                    newTaskText = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488))
                        ) { Text("+ مهمة") }
                    }

                    LazyColumn(
                        modifier = Modifier.height(250.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (todoTasks.isNotEmpty() && existingTodoNote != null) {
                            item(key = "todo_section") {
                                Surface(
                                    color = Color(0xFFEFF6FF),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(10.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "قائمة المهام (${todoTasks.count { it.done }}/${todoTasks.size})",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1E3A8A)
                                            )
                                            IconButton(
                                                onClick = { viewModel.deleteQuickNote(existingTodoNote) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف القائمة", tint = Color(0xFFDC2626), modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        todoTasks.forEachIndexed { idx, task ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        val toggled = todoTasks.mapIndexed { i, item ->
                                                            if (i == idx) item.copy(done = !item.done) else item
                                                        }
                                                        viewModel.updateQuickNoteContent(existingTodoNote, encodeTodoItems(toggled))
                                                    }
                                            ) {
                                                Checkbox(
                                                    checked = task.done,
                                                    onCheckedChange = { checked ->
                                                        val toggled = todoTasks.mapIndexed { i, item ->
                                                            if (i == idx) item.copy(done = checked) else item
                                                        }
                                                        viewModel.updateQuickNoteContent(existingTodoNote, encodeTodoItems(toggled))
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFF0D9488)),
                                                    modifier = Modifier.size(30.dp)
                                                )
                                                Text(
                                                    text = task.text,
                                                    fontSize = 13.sp,
                                                    color = if (task.done) Color(0xFF64748B) else Color(0xFF0F172A),
                                                    textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val remaining = todoTasks.filterIndexed { i, _ -> i != idx }
                                                        if (remaining.isEmpty()) {
                                                            viewModel.deleteQuickNote(existingTodoNote)
                                                        } else {
                                                            viewModel.updateQuickNoteContent(existingTodoNote, encodeTodoItems(remaining))
                                                        }
                                                    },
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "حذف مهمة", tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        items(regularNotes, key = { it.id }) { note ->
                            Surface(
                                color = Color(note.color),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = note.content,
                                        color = Color(0xFF0F172A),
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { viewModel.togglePinNote(note) }, modifier = Modifier.size(28.dp)) {
                                        Icon(
                                            Icons.Default.PushPin,
                                            contentDescription = "تثبيت",
                                            tint = if (note.isPinned) Color(0xFFD97706) else Color(0xFF64748B),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteQuickNote(note) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickNotesDialog = false }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun StudioLightTool(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) Color(0xFF1D4ED8) else Color.Transparent,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            color = if (selected) Color.White else Color(0xFF475569),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun StudioLightChip(
    label: String,
    selected: Boolean,
    activeBg: Color,
    activeFg: Color = Color.White,
    customBg: Color? = null,
    customFg: Color? = null,
    customBorder: Color? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    val bg = when {
        selected -> activeBg
        customBg != null -> customBg
        else -> Color.White
    }
    val fg = when {
        selected -> activeFg
        customFg != null -> customFg
        else -> Color(0xFF334155)
    }
    val borderColor = when {
        selected -> activeBg
        customBorder != null -> customBorder
        else -> Color(0xFFE2E8F0)
    }
    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, borderColor, RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                color = fg,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

private data class SavedPickedImage(
    val path: String,
    val widthDp: Float,
    val heightDp: Float
)

private fun savePickedImageToInternalStorage(context: Context, uri: Uri): SavedPickedImage? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxSide / sample > 1800) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null

        val dir = File(context.filesDir, "page_images").apply { mkdirs() }
        val usePng = decoded.hasAlpha()
        val ext = if (usePng) "png" else "jpg"
        val outFile = File(dir, "img_${UUID.randomUUID()}.$ext")
        FileOutputStream(outFile).use { fos ->
            decoded.compress(
                if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                92,
                fos
            )
        }
        val w = decoded.width.coerceAtLeast(1)
        val h = decoded.height.coerceAtLeast(1)
        decoded.recycle()

        val displayW = 260f
        val displayH = (displayW * h / w.toFloat()).coerceIn(80f, 460f)
        SavedPickedImage(outFile.absolutePath, displayW, displayH)
    }.getOrNull()
}

private const val TODO_NOTE_PREFIX = "[TODO_LIST]\n"

private data class TodoTaskItem(
    val text: String,
    val done: Boolean
)

private fun isTodoNoteContent(content: String): Boolean = content.startsWith(TODO_NOTE_PREFIX)

private fun decodeTodoItems(content: String): List<TodoTaskItem> {
    if (!isTodoNoteContent(content)) return emptyList()
    return content.removePrefix(TODO_NOTE_PREFIX)
        .lines()
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
            when {
                line.startsWith("1|") -> TodoTaskItem(line.drop(2), done = true)
                line.startsWith("0|") -> TodoTaskItem(line.drop(2), done = false)
                else -> TodoTaskItem(line, done = false)
            }
        }
}

private fun encodeTodoItems(items: List<TodoTaskItem>): String {
    return TODO_NOTE_PREFIX + items.joinToString("\n") { "${if (it.done) "1" else "0"}|${it.text}" }
}
