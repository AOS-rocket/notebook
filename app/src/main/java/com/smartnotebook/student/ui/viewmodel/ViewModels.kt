package com.smartnotebook.student.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartnotebook.student.data.datastore.AppLanguage
import com.smartnotebook.student.data.datastore.SettingsDataStore
import com.smartnotebook.student.data.datastore.ThemeMode
import com.smartnotebook.student.data.datastore.UserSettings
import com.smartnotebook.student.data.local.dao.SubjectWithCount
import com.smartnotebook.student.data.local.entity.NotebookEntity
import com.smartnotebook.student.data.local.entity.PageEntity
import com.smartnotebook.student.data.local.entity.PdfFileEntity
import com.smartnotebook.student.data.local.entity.QuickNoteEntity
import com.smartnotebook.student.data.local.entity.SubjectEntity
import com.smartnotebook.student.data.local.entity.VideoItemEntity
import com.smartnotebook.student.data.repository.GlobalSearchResults
import com.smartnotebook.student.data.repository.NotebookRepository
import com.smartnotebook.student.ui.canvas.ImageAnnotation
import com.smartnotebook.student.ui.canvas.InkStroke
import com.smartnotebook.student.ui.canvas.PageTemplate
import com.smartnotebook.student.ui.canvas.TextAnnotation
import com.smartnotebook.student.util.NoteReminderWorker
import com.smartnotebook.student.util.PdfAndBackupExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: NotebookRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    val subjects: StateFlow<List<SubjectWithCount>> =
        repository.observeSubjectsWithCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalPages: StateFlow<Int> =
        repository.observeTotalPageCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val settings: StateFlow<UserSettings> =
        settingsDataStore.settingsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow(GlobalSearchResults())
    val searchResults = _searchResults.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        viewModelScope.launch {
            _searchResults.value = repository.searchAll(query)
        }
    }

    fun addSubject(name: String, color: Long, icon: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createSubject(name.trim(), color, icon)
        }
    }

    fun deleteSubject(subjectId: Long, name: String, color: Long, icon: String, createdAt: Long) {
        viewModelScope.launch {
            repository.deleteSubject(
                SubjectEntity(id = subjectId, name = name, color = color, icon = icon, createdAt = createdAt)
            )
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SubjectViewModel @Inject constructor(
    private val repository: NotebookRepository,
    private val settingsDataStore: SettingsDataStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    val subjectId: Long = savedStateHandle.get<Long>("subjectId") ?: 1L

    val subject: StateFlow<SubjectEntity?> =
        repository.observeSubject(subjectId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<UserSettings> =
        settingsDataStore.settingsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val pdfs: StateFlow<List<PdfFileEntity>> =
        repository.observePdfs(subjectId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<VideoItemEntity>> =
        repository.observeVideos(subjectId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notebooks: StateFlow<List<NotebookEntity>> =
        repository.observeNotebooks(subjectId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedNotebookId = MutableStateFlow<Long?>(null)

    val activeNotebook: StateFlow<NotebookEntity?> =
        combine(notebooks, _selectedNotebookId) { list, selectedId ->
            list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val pages: StateFlow<List<PageEntity>> =
        activeNotebook
            .flatMapLatest { nb ->
                if (nb == null) flowOf(emptyList()) else repository.observePages(nb.id)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quickNotes: StateFlow<List<QuickNoteEntity>> =
        repository.observeQuickNotes(subjectId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private data class PageSnapshot(
        val canvasData: String,
        val textData: String,
        val imageData: String
    )

    private val undoStack = mutableMapOf<Long, ArrayDeque<PageSnapshot>>()
    private val redoStack = mutableMapOf<Long, ArrayDeque<PageSnapshot>>()
    private val _historyTick = MutableStateFlow(0)
    val historyTick: StateFlow<Int> = _historyTick.asStateFlow()

    init {
        viewModelScope.launch {
            val firstList = repository.observeNotebooks(subjectId).first()
            if (firstList.isEmpty()) {
                val createdId = repository.createNotebook(
                    subjectId = subjectId,
                    name = "الدفتر الرئيسي",
                    coverColor = 0xFF1D4ED8,
                    initialTemplate = PageTemplate.RULED_MARGIN.name
                )
                _selectedNotebookId.value = createdId
            } else {
                _selectedNotebookId.value = firstList.first().id
            }
        }
    }

    fun selectNotebook(notebookId: Long) {
        _selectedNotebookId.value = notebookId
    }

    fun decodeStrokes(page: PageEntity): List<InkStroke> =
        runCatching { json.decodeFromString<List<InkStroke>>(page.canvasData) }.getOrDefault(emptyList())

    fun decodeTexts(page: PageEntity): List<TextAnnotation> =
        runCatching { json.decodeFromString<List<TextAnnotation>>(page.textData) }.getOrDefault(emptyList())

    fun decodeImages(page: PageEntity): List<ImageAnnotation> =
        runCatching { json.decodeFromString<List<ImageAnnotation>>(page.imageData) }.getOrDefault(emptyList())

    fun canUndo(pageId: Long): Boolean = undoStack[pageId]?.isNotEmpty() == true
    fun canRedo(pageId: Long): Boolean = redoStack[pageId]?.isNotEmpty() == true

    private fun pushSnapshot(latest: PageEntity) {
        val stack = undoStack.getOrPut(latest.id) { ArrayDeque() }
        if (stack.size >= 40) stack.removeFirst()
        stack.addLast(PageSnapshot(latest.canvasData, latest.textData, latest.imageData))
        redoStack[latest.id]?.clear()
        _historyTick.value++
    }

    fun updatePageStrokes(page: PageEntity, newStrokes: List<InkStroke>) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val encoded = json.encodeToString(newStrokes)
        if (encoded == latest.canvasData) return
        pushSnapshot(latest)
        viewModelScope.launch {
            repository.updatePage(latest.copy(canvasData = encoded))
        }
    }

    fun updatePageTexts(page: PageEntity, texts: List<TextAnnotation>) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val encoded = json.encodeToString(texts)
        if (encoded == latest.textData) return
        pushSnapshot(latest)
        viewModelScope.launch {
            repository.updatePage(latest.copy(textData = encoded))
        }
    }

    fun updatePageImages(page: PageEntity, images: List<ImageAnnotation>) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val encoded = json.encodeToString(images)
        if (encoded == latest.imageData) return
        pushSnapshot(latest)
        viewModelScope.launch {
            repository.updatePage(latest.copy(imageData = encoded))
        }
    }

    fun undo(page: PageEntity) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val stack = undoStack[latest.id] ?: return
        if (stack.isEmpty()) return
        val prev = stack.removeLast()
        redoStack.getOrPut(latest.id) { ArrayDeque() }
            .addLast(PageSnapshot(latest.canvasData, latest.textData, latest.imageData))
        _historyTick.value++
        viewModelScope.launch {
            repository.updatePage(
                latest.copy(
                    canvasData = prev.canvasData,
                    textData = prev.textData,
                    imageData = prev.imageData
                )
            )
        }
    }

    fun redo(page: PageEntity) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val stack = redoStack[latest.id] ?: return
        if (stack.isEmpty()) return
        val next = stack.removeLast()
        undoStack.getOrPut(latest.id) { ArrayDeque() }
            .addLast(PageSnapshot(latest.canvasData, latest.textData, latest.imageData))
        _historyTick.value++
        viewModelScope.launch {
            repository.updatePage(
                latest.copy(
                    canvasData = next.canvasData,
                    textData = next.textData,
                    imageData = next.imageData
                )
            )
        }
    }

    fun changePageTemplate(page: PageEntity, template: PageTemplate) {
        viewModelScope.launch {
            repository.updatePage(page.copy(templateType = template.name))
        }
    }

    fun addNewPage(template: PageTemplate = PageTemplate.RULED_MARGIN) {
        val nbId = activeNotebook.value?.id ?: return
        viewModelScope.launch { repository.addPage(nbId, template.name) }
    }

    fun deletePage(page: PageEntity) {
        viewModelScope.launch {
            undoStack.remove(page.id)
            redoStack.remove(page.id)
            _historyTick.value++
            repository.deletePage(page)
        }
    }

    fun importPdf(name: String, uri: String) {
        viewModelScope.launch { repository.addPdf(subjectId, name, uri) }
    }

    fun updatePdfLastPage(pdf: PdfFileEntity, pageIndex: Int) {
        val clamped = pageIndex.coerceAtLeast(0)
        if (pdf.lastPage == clamped) return
        viewModelScope.launch { repository.savePdfLastPage(pdf.id, clamped) }
    }

    fun deletePdf(pdf: PdfFileEntity) {
        viewModelScope.launch { repository.deletePdf(pdf) }
    }

    fun addYouTubeVideo(url: String, title: String, playlist: String) {
        viewModelScope.launch { repository.addYouTubeVideo(subjectId, url, title, playlist) }
    }

    fun addLocalVideo(uri: String, title: String, playlist: String) {
        viewModelScope.launch { repository.addLocalVideo(subjectId, uri, title, playlist) }
    }

    fun updateVideoPosition(video: VideoItemEntity, positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        viewModelScope.launch { repository.saveVideoPosition(video.id, clamped) }
    }

    fun deleteVideo(video: VideoItemEntity) {
        viewModelScope.launch { repository.deleteVideo(video) }
    }

    fun createNotebook(name: String, coverColor: Long, template: PageTemplate) {
        viewModelScope.launch {
            val id = repository.createNotebook(subjectId, name.ifBlank { "دفتر جديد" }, coverColor, template.name)
            _selectedNotebookId.value = id
        }
    }

    fun deleteNotebook(notebook: NotebookEntity) {
        viewModelScope.launch {
            repository.deleteNotebook(notebook)
            val remaining = repository.observeNotebooks(subjectId).first()
            if (_selectedNotebookId.value == notebook.id) {
                _selectedNotebookId.value = remaining.firstOrNull()?.id
            }
        }
    }

    fun addQuickNote(context: Context, content: String, color: Long, reminderDelayMinutes: Long?) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val reminderAt = reminderDelayMinutes?.let { System.currentTimeMillis() + it * 60_000L }
            repository.addQuickNote(subjectId, content, color, isPinned = false, reminderTime = reminderAt)
            if (reminderDelayMinutes != null && reminderDelayMinutes > 0) {
                NoteReminderWorker.schedule(context, "تذكير: دفتر الطالب الذكي", content.take(80), reminderDelayMinutes)
            }
        }
    }

    fun togglePinNote(note: QuickNoteEntity) {
        viewModelScope.launch { repository.updateQuickNote(note.copy(isPinned = !note.isPinned)) }
    }

    fun updateQuickNoteContent(note: QuickNoteEntity, newContent: String) {
        viewModelScope.launch { repository.updateQuickNote(note.copy(content = newContent)) }
    }

    fun deleteQuickNote(note: QuickNoteEntity) {
        viewModelScope.launch { repository.deleteQuickNote(note) }
    }
}

@HiltViewModel
class NotebookEditorViewModel @Inject constructor(
    private val repository: NotebookRepository,
    private val settingsDataStore: SettingsDataStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    val notebookId: Long = savedStateHandle.get<Long>("notebookId") ?: 1L

    val notebook: StateFlow<NotebookEntity?> =
        repository.observeNotebook(notebookId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val pages: StateFlow<List<PageEntity>> =
        repository.observePages(notebookId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> =
        settingsDataStore.settingsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private data class PageSnapshot(
        val canvasData: String,
        val textData: String,
        val imageData: String
    )

    private val undoStack = mutableMapOf<Long, ArrayDeque<PageSnapshot>>()
    private val redoStack = mutableMapOf<Long, ArrayDeque<PageSnapshot>>()
    private val _historyTick = MutableStateFlow(0)
    val historyTick: StateFlow<Int> = _historyTick.asStateFlow()

    fun decodeStrokes(page: PageEntity): List<InkStroke> =
        runCatching { json.decodeFromString<List<InkStroke>>(page.canvasData) }.getOrDefault(emptyList())

    fun decodeTexts(page: PageEntity): List<TextAnnotation> =
        runCatching { json.decodeFromString<List<TextAnnotation>>(page.textData) }.getOrDefault(emptyList())

    fun decodeImages(page: PageEntity): List<ImageAnnotation> =
        runCatching { json.decodeFromString<List<ImageAnnotation>>(page.imageData) }.getOrDefault(emptyList())

    fun canUndo(pageId: Long): Boolean = undoStack[pageId]?.isNotEmpty() == true
    fun canRedo(pageId: Long): Boolean = redoStack[pageId]?.isNotEmpty() == true

    private fun pushSnapshot(latest: PageEntity) {
        val stack = undoStack.getOrPut(latest.id) { ArrayDeque() }
        if (stack.size >= 40) stack.removeFirst()
        stack.addLast(PageSnapshot(latest.canvasData, latest.textData, latest.imageData))
        redoStack[latest.id]?.clear()
        _historyTick.value++
    }

    fun updatePageStrokes(page: PageEntity, newStrokes: List<InkStroke>) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val encoded = json.encodeToString(newStrokes)
        if (encoded == latest.canvasData) return
        pushSnapshot(latest)
        viewModelScope.launch {
            repository.updatePage(latest.copy(canvasData = encoded))
        }
    }

    fun updatePageTexts(page: PageEntity, texts: List<TextAnnotation>) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val encoded = json.encodeToString(texts)
        if (encoded == latest.textData) return
        pushSnapshot(latest)
        viewModelScope.launch {
            repository.updatePage(latest.copy(textData = encoded))
        }
    }

    fun updatePageImages(page: PageEntity, images: List<ImageAnnotation>) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val encoded = json.encodeToString(images)
        if (encoded == latest.imageData) return
        pushSnapshot(latest)
        viewModelScope.launch {
            repository.updatePage(latest.copy(imageData = encoded))
        }
    }

    fun undo(page: PageEntity) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val stack = undoStack[latest.id] ?: return
        if (stack.isEmpty()) return
        val prev = stack.removeLast()
        redoStack.getOrPut(latest.id) { ArrayDeque() }
            .addLast(PageSnapshot(latest.canvasData, latest.textData, latest.imageData))
        _historyTick.value++
        viewModelScope.launch {
            repository.updatePage(
                latest.copy(
                    canvasData = prev.canvasData,
                    textData = prev.textData,
                    imageData = prev.imageData
                )
            )
        }
    }

    fun redo(page: PageEntity) {
        val latest = pages.value.firstOrNull { it.id == page.id } ?: page
        val stack = redoStack[latest.id] ?: return
        if (stack.isEmpty()) return
        val next = stack.removeLast()
        undoStack.getOrPut(latest.id) { ArrayDeque() }
            .addLast(PageSnapshot(latest.canvasData, latest.textData, latest.imageData))
        _historyTick.value++
        viewModelScope.launch {
            repository.updatePage(
                latest.copy(
                    canvasData = next.canvasData,
                    textData = next.textData,
                    imageData = next.imageData
                )
            )
        }
    }

    fun changePageTemplate(page: PageEntity, template: PageTemplate) {
        viewModelScope.launch {
            repository.updatePage(page.copy(templateType = template.name))
        }
    }

    fun addNewPage(template: PageTemplate = PageTemplate.RULED) {
        viewModelScope.launch { repository.addPage(notebookId, template.name) }
    }

    fun deletePage(page: PageEntity) {
        viewModelScope.launch { repository.deletePage(page) }
    }

    fun reorderPages(reordered: List<PageEntity>) {
        viewModelScope.launch { repository.reorderPages(reordered) }
    }
}

@HiltViewModel
class PdfViewerViewModel @Inject constructor(
    private val repository: NotebookRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val pdfId: Long = savedStateHandle.get<Long>("pdfId") ?: 1L

    val pdfFile: StateFlow<PdfFileEntity?> =
        repository.observePdf(pdfId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun saveLastPage(page: Int) {
        viewModelScope.launch { repository.savePdfLastPage(pdfId, page) }
    }

    fun saveBookmarks(bookmarksJson: String) {
        viewModelScope.launch { repository.savePdfBookmarks(pdfId, bookmarksJson) }
    }

    fun saveAnnotations(annotationsJson: String) {
        viewModelScope.launch { repository.savePdfAnnotations(pdfId, annotationsJson) }
    }
}

@HiltViewModel
class VideoPlayerViewModel @Inject constructor(
    private val repository: NotebookRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val videoId: Long = savedStateHandle.get<Long>("videoId") ?: 1L

    val video: StateFlow<VideoItemEntity?> =
        repository.observeVideo(videoId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun savePosition(positionMs: Long) {
        viewModelScope.launch { repository.saveVideoPosition(videoId, positionMs) }
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val repository: NotebookRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> =
        settingsDataStore.settingsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val totalPages: StateFlow<Int> =
        repository.observeTotalPageCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setDynamicColor(enabled) }
    fun setLanguage(language: AppLanguage) = viewModelScope.launch { settingsDataStore.setLanguage(language) }
    fun setPalmRejection(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setPalmRejection(enabled) }
    fun setPressureSensitivity(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setPressureSensitivity(enabled) }
    fun setStylusButtonEraser(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setStylusButtonEraser(enabled) }
    fun setAppLock(enabled: Boolean, pin: String = "") = viewModelScope.launch { settingsDataStore.setAppLock(enabled, pin) }

    fun exportBackupZip(context: Context, uri: Uri, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching {
                val payload = repository.exportBackupPayload()
                PdfAndBackupExporter.writeBackupZip(context, payload, uri)
            }.isSuccess
            onComplete(ok)
        }
    }

    fun restoreBackupZip(context: Context, uri: Uri, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching {
                val payload = PdfAndBackupExporter.readBackupZip(context, uri)
                if (payload != null) repository.restoreBackupPayload(payload)
            }.isSuccess
            onComplete(ok)
        }
    }
}
