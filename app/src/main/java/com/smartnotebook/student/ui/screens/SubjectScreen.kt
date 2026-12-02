package com.smartnotebook.student.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.smartnotebook.student.ui.canvas.InkStroke
import com.smartnotebook.student.ui.canvas.PageTemplate
import com.smartnotebook.student.ui.canvas.PenTool
import com.smartnotebook.student.ui.canvas.StylusDrawingCanvas
import com.smartnotebook.student.ui.canvas.TextAnnotation
import com.smartnotebook.student.ui.viewmodel.SubjectViewModel
import java.util.UUID
import kotlin.math.roundToInt

// مساحة الدراسة بالدفتر الكامل + نوافذ الفيديو و PDF العائمة المنبثقة القابلة للتحريك وتغيير الحجم والتثبيت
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
    val pdfs by viewModel.pdfs.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()

    var isPageLocked by remember { mutableStateOf(false) }
    var isTextLayerActive by remember { mutableStateOf(false) }
    var pagePanOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    // حالة نافذة الفيديو العائمة بدون إطار سميك
    var showFloatingVideo by remember { mutableStateOf(false) }
    var isVideoLocked by remember { mutableStateOf(false) }
    var videoX by remember { mutableFloatStateOf(24f) }
    var videoY by remember { mutableFloatStateOf(24f) }
    var videoW by remember { mutableFloatStateOf(360f) }
    var videoH by remember { mutableFloatStateOf(210f) }

    // حالة نافذة PDF العائمة
    var showFloatingPdf by remember { mutableStateOf(false) }
    var isPdfLocked by remember { mutableStateOf(false) }
    var pdfX by remember { mutableFloatStateOf(24f) }
    var pdfY by remember { mutableFloatStateOf(250f) }
    var pdfW by remember { mutableFloatStateOf(390f) }
    var pdfH by remember { mutableFloatStateOf(320f) }

    var quickStrokes by remember { mutableStateOf<List<InkStroke>>(emptyList()) }
    var quickTexts by remember { mutableStateOf<List<TextAnnotation>>(emptyList()) }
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
                title = { Text(subject?.name ?: "دفتر المادة", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    // زر مربع النص + زر الفيديو + زر PDF + زر تثبيت الصفحة بجانب بعضهم
                    FilterChip(
                        selected = isTextLayerActive,
                        onClick = {
                            isTextLayerActive = !isTextLayerActive
                            if (isTextLayerActive && quickTexts.isEmpty()) {
                                quickTexts = listOf(
                                    TextAnnotation(UUID.randomUUID().toString(), "اكتب نصك هنا...", 120f, 120f)
                                )
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.TextFields, contentDescription = null) },
                        label = { Text("مربع نص") }
                    )
                    Spacer(Modifier.width(6.dp))
                    FilterChip(
                        selected = showFloatingVideo,
                        onClick = { showFloatingVideo = !showFloatingVideo },
                        leadingIcon = { Icon(Icons.Default.PlayCircle, contentDescription = null) },
                        label = { Text("فيديو") }
                    )
                    Spacer(Modifier.width(6.dp))
                    FilterChip(
                        selected = showFloatingPdf,
                        onClick = { showFloatingPdf = !showFloatingPdf },
                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                        label = { Text("PDF") }
                    )
                    Spacer(Modifier.width(6.dp))
                    FilterChip(
                        selected = isPageLocked,
                        onClick = { isPageLocked = !isPageLocked },
                        leadingIcon = {
                            Icon(if (isPageLocked) Icons.Default.Lock else Icons.Default.LockOpen, contentDescription = null)
                        },
                        label = { Text(if (isPageLocked) "الصفحة مثبتة" else "تثبيت الصفحة") }
                    )
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // الدفتر يأخذ الشاشة كاملة
            StylusDrawingCanvas(
                strokes = quickStrokes,
                textAnnotations = quickTexts,
                template = PageTemplate.RULED_MARGIN,
                backgroundColor = 0xFFFFFFFF,
                activeTool = PenTool.PEN,
                activeColor = 0xFF1E3A8A,
                strokeWidth = 3.5f,
                palmRejectionEnabled = true,
                pressureSensitivityEnabled = true,
                stylusButtonEraserEnabled = true,
                isTextLayerActive = isTextLayerActive,
                isPageLocked = isPageLocked,
                onStrokesChanged = { quickStrokes = it },
                onTextAnnotationsChanged = { quickTexts = it },
                onViewportTransformChanged = { _, pan -> pagePanOffset = pan }
            )

            // نافذة الفيديو العائمة: عند القفل تُربط بإحداثيات الورقة نفسها فتتحرك معها ولا تتبع الشاشة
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
                                .background(Color(0xBB0F172A))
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
                                        onDispose {
                                            exo.release()
                                        }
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
                                    Text("+ أضف فيديو", color = Color.White)
                                }
                            }
                        }
                    }

                    // مقبض تغيير حجم الفيديو
                    if (!isVideoLocked) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .background(Color(0x990F172A), RoundedCornerShape(topStart = 8.dp))
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        videoW = (videoW + drag.x / 2f).coerceIn(220f, 800f)
                                        videoH = (videoH + drag.y / 2f).coerceIn(140f, 520f)
                                    }
                                }
                        )
                    }
                }
            }

            // نافذة الـ PDF العائمة: تُثبّت على الورقة نفسها وتعرض صفحات PDF مباشرة داخل النافذة عبر PdfRenderer
            if (showFloatingPdf) {
                val displayPdfX = if (isPdfLocked) pdfX + pagePanOffset.x else pdfX
                val displayPdfY = if (isPdfLocked) pdfY + pagePanOffset.y else pdfY
                Surface(
                    tonalElevation = 4.dp,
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
                                Text(activePdf?.name ?: "PDF", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                Row {
                                    TextButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                                        Text("+PDF", color = Color.White)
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
                                modifier = Modifier.weight(1f).fillMaxWidth().padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (activePdf != null) {
                                    TextButton(onClick = { onOpenPdf(activePdf.id) }) {
                                        Text("عرض ${activePdf.name} · صفحة ${activePdf.lastPage + 1}")
                                    }
                                } else {
                                    TextButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                                        Text("+ استيراد ملف PDF")
                                    }
                                }
                            }
                        }

                        if (!isPdfLocked) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .background(Color(0x990F172A), RoundedCornerShape(topStart = 8.dp))
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            pdfW = (pdfW + drag.x / 2f).coerceIn(240f, 840f)
                                            pdfH = (pdfH + drag.y / 2f).coerceIn(180f, 600f)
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
}
