package com.smartnotebook.student.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartnotebook.student.ui.canvas.EraserMode
import com.smartnotebook.student.ui.canvas.ImageAnnotation
import com.smartnotebook.student.ui.canvas.NotebookPalette
import com.smartnotebook.student.ui.canvas.PageTemplate
import com.smartnotebook.student.ui.canvas.PenTool
import com.smartnotebook.student.ui.canvas.SelectMode
import com.smartnotebook.student.ui.canvas.StylusDrawingCanvas
import com.smartnotebook.student.ui.canvas.TextAnnotation
import com.smartnotebook.student.ui.theme.SmartNotebookTheme
import com.smartnotebook.student.ui.viewmodel.NotebookEditorViewModel
import com.smartnotebook.student.util.PdfAndBackupExporter
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

// محرر الدفتر اللانهائي المتكامل لقلم Xiaomi Smart Pen: طبقة نص + طبقة رسم + 7 قوالب + تصدير PDF/PNG
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookEditorScreen(
    onBack: () -> Unit,
    viewModel: NotebookEditorViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val notebook by viewModel.notebook.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var currentPageIdx by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(PenTool.PEN) }
    var activeColor by remember { mutableLongStateOf(settings.defaultPenColor) }
    var strokeWidth by remember { mutableFloatStateOf(settings.defaultPenSize) }
    var eraserMode by remember { mutableStateOf(EraserMode.PARTIAL) }
    var selectMode by remember { mutableStateOf(SelectMode.LASSO) }
    var stabilizerLevel by remember { mutableIntStateOf(0) }
    var colorSelectTick by remember { mutableIntStateOf(0) }
    var isTextLayerActive by remember { mutableStateOf(false) }
    var isPageLocked by remember { mutableStateOf(false) }
    var showTemplateMenu by remember { mutableStateOf(false) }
    var showDeletePageConfirm by remember { mutableStateOf(false) }

    val safeIndex = currentPageIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val currentPage = pages.getOrNull(safeIndex)
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val page = currentPage ?: return@rememberLauncherForActivityResult
        uri?.let { picked ->
            saveEditorPickedImage(context, picked)?.let { (path, wDp, hDp) ->
                val imgs = viewModel.decodeImages(page)
                isTextLayerActive = false
                activeTool = PenTool.SELECT
                viewModel.updatePageImages(
                    page,
                    imgs + ImageAnnotation(
                        id = UUID.randomUUID().toString(),
                        uri = path,
                        x = 90f + (imgs.size % 5) * 24f,
                        y = 90f + (imgs.size % 5) * 28f,
                        width = wDp,
                        height = hDp
                    )
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("${notebook?.name ?: "الدفتر"} · صفحة ${safeIndex + 1}/${pages.size.coerceAtLeast(1)}")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    currentPage?.let { page ->
                        IconButton(onClick = { viewModel.undo(page) }) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "تراجع")
                        }
                        IconButton(onClick = { viewModel.redo(page) }) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "إعادة")
                        }
                        Box {
                            IconButton(onClick = { showTemplateMenu = true }) {
                                Icon(Icons.Default.GridOn, contentDescription = "قالب الصفحة")
                            }
                            DropdownMenu(
                                expanded = showTemplateMenu,
                                onDismissRequest = { showTemplateMenu = false }
                            ) {
                                PageTemplate.entries.forEach { tpl ->
                                    DropdownMenuItem(
                                        text = { Text(tpl.titleAr) },
                                        onClick = {
                                            viewModel.changePageTemplate(page, tpl)
                                            showTemplateMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = {
                            val pdfFile = PdfAndBackupExporter.exportNotebookToPdf(
                                context = context,
                                notebookName = notebook?.name ?: "Notebook",
                                pages = pages,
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
                        }) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "تصدير PDF")
                        }
                        IconButton(onClick = { showDeletePageConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف الصفحة", tint = Color(0xFFDC2626))
                        }
                    }
                    IconButton(onClick = {
                        viewModel.addNewPage(
                            currentPage?.let {
                                runCatching { PageTemplate.valueOf(it.templateType) }.getOrNull()
                            } ?: PageTemplate.RULED
                        )
                        currentPageIdx = pages.size
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "صفحة جديدة")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // أدوات الرسم والنص
                        ToolChip("قلم", activeTool == PenTool.PEN && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.PEN
                        }
                        ToolChip("رصاص", activeTool == PenTool.PENCIL && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.PENCIL
                        }
                        ToolChip("تحديد", activeTool == PenTool.HIGHLIGHTER && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.HIGHLIGHTER
                        }
                        ToolChip("ممحاة", activeTool == PenTool.ERASER && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.ERASER
                        }
                        ToolChip("خط/أشكال", activeTool == PenTool.ARROW && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.ARROW
                        }
                        ToolChip("تحريك", activeTool == PenTool.SELECT && !isTextLayerActive) {
                            isTextLayerActive = false; activeTool = PenTool.SELECT
                        }
                        ToolChip("طبقة نص", isTextLayerActive) {
                            isTextLayerActive = !isTextLayerActive
                        }
                        if (currentPage != null) {
                            ToolChip("+ مربع نص", false) {
                                isTextLayerActive = true
                                val texts = viewModel.decodeTexts(currentPage)
                                viewModel.updatePageTexts(
                                    currentPage,
                                    texts + TextAnnotation(
                                        UUID.randomUUID().toString(),
                                        "",
                                        100f + (texts.size % 6) * 28f,
                                        100f + (texts.size % 6) * 36f
                                    )
                                )
                            }
                            ToolChip("+ صورة", false) {
                                imagePicker.launch("image/*")
                            }
                        }

                        ToolChip(if (isPageLocked) "الصفحة مثبتة" else "تثبيت الصفحة", isPageLocked) {
                            isPageLocked = !isPageLocked
                        }

                        Spacer(Modifier.weight(1f))

                        IconButton(
                            onClick = { if (safeIndex > 0) currentPageIdx = safeIndex - 1 },
                            enabled = safeIndex > 0
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "الصفحة السابقة")
                        }
                        Text("${safeIndex + 1} / ${pages.size.coerceAtLeast(1)}")
                        IconButton(
                            onClick = { if (safeIndex < pages.lastIndex) currentPageIdx = safeIndex + 1 },
                            enabled = safeIndex < pages.lastIndex
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "الصفحة التالية")
                        }
                    }

                    // 16 لون + شريط سماكة الفرشاة
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NotebookPalette.colors16.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(if (activeColor == hex) 28.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .clickable {
                                        activeColor = hex
                                        colorSelectTick++
                                    }
                            )
                        }
                        if (activeTool == PenTool.ERASER && !isTextLayerActive) {
                            Spacer(Modifier.width(8.dp))
                            ToolChip("مسح جزئي", eraserMode == EraserMode.PARTIAL) {
                                eraserMode = EraserMode.PARTIAL
                            }
                            ToolChip("مسح كامل", eraserMode == EraserMode.WHOLE) {
                                eraserMode = EraserMode.WHOLE
                            }
                        }
                        if (activeTool == PenTool.SELECT && !isTextLayerActive) {
                            Spacer(Modifier.width(8.dp))
                            ToolChip("تحديد بالحبل", selectMode == SelectMode.LASSO) {
                                selectMode = SelectMode.LASSO
                            }
                            ToolChip("عنصر واحد", selectMode == SelectMode.SINGLE) {
                                selectMode = SelectMode.SINGLE
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Slider(
                            value = strokeWidth,
                            onValueChange = { strokeWidth = it },
                            valueRange = 2f..24f,
                            modifier = Modifier.width(140.dp)
                        )
                        if (!isTextLayerActive && (activeTool == PenTool.PEN || activeTool == PenTool.PENCIL || activeTool == PenTool.HIGHLIGHTER)) {
                            Spacer(Modifier.width(8.dp))
                            Text("ثبات الخط", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = stabilizerLevel.toFloat(),
                                onValueChange = { stabilizerLevel = it.toInt().coerceIn(0, 10) },
                                valueRange = 0f..10f,
                                steps = 9,
                                modifier = Modifier.width(100.dp)
                            )
                            Text("$stabilizerLevel", style = MaterialTheme.typography.labelMedium)
                        }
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
            currentPage?.let { page ->
                androidx.compose.runtime.key(page.id) {
                    val template = runCatching { PageTemplate.valueOf(page.templateType) }.getOrDefault(PageTemplate.RULED)
                    StylusDrawingCanvas(
                        strokes = viewModel.decodeStrokes(page),
                        textAnnotations = viewModel.decodeTexts(page),
                        imageAnnotations = viewModel.decodeImages(page),
                        template = template,
                        backgroundColor = page.backgroundColor,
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
                        onStrokesChanged = { viewModel.updatePageStrokes(page, it) },
                        onTextAnnotationsChanged = { viewModel.updatePageTexts(page, it) },
                        onImageAnnotationsChanged = { viewModel.updatePageImages(page, it) }
                    )
                }
            }
        }
    }

    if (showDeletePageConfirm && currentPage != null) {
        AlertDialog(
            onDismissRequest = { showDeletePageConfirm = false },
            title = { Text("حذف الصفحة") },
            text = {
                Text(
                    if (pages.size <= 1) {
                        "هذه هي الصفحة الوحيدة في الدفتر. عند حذفها سيتم بدء صفحة جديدة نظيفة، هل تريد المتابعة؟"
                    } else {
                        "هل أنت متأكد من حذف الصفحة رقم ${safeIndex + 1}؟"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePage(currentPage)
                    currentPageIdx = (safeIndex - 1).coerceAtLeast(0)
                    showDeletePageConfirm = false
                }) { Text("حذف", color = Color(0xFFDC2626)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePageConfirm = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ToolChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Preview(showBackground = true, widthDp = 1280, heightDp = 800)
@Composable
fun NotebookEditorPreview() {
    SmartNotebookTheme {
        StylusDrawingCanvas(
            strokes = emptyList(),
            textAnnotations = listOf(TextAnnotation("1", "ملخص محاضرة الرياضيات المتقدمة", 80f, 80f, isBold = true)),
            template = PageTemplate.RULED_MARGIN,
            backgroundColor = 0xFFFFFFFF,
            activeTool = PenTool.PEN,
            activeColor = 0xFF1E3A8A,
            strokeWidth = 4f,
            palmRejectionEnabled = true,
            pressureSensitivityEnabled = true,
            stylusButtonEraserEnabled = true,
            isTextLayerActive = false,
            onStrokesChanged = {},
            onTextAnnotationsChanged = {}
        )
    }
}

private fun saveEditorPickedImage(context: Context, uri: Uri): Triple<String, Float, Float>? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxSide / sample > 1800) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        val dir = File(context.filesDir, "page_images").apply { mkdirs() }
        val usePng = decoded.hasAlpha()
        val outFile = File(dir, "img_${UUID.randomUUID()}.${if (usePng) "png" else "jpg"}")
        FileOutputStream(outFile).use { fos ->
            decoded.compress(if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, fos)
        }
        val w = decoded.width.coerceAtLeast(1)
        val h = decoded.height.coerceAtLeast(1)
        decoded.recycle()
        Triple(outFile.absolutePath, 260f, (260f * h / w.toFloat()).coerceIn(80f, 460f))
    }.getOrNull()
}
