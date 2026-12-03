package com.smartnotebook.student.data.repository

import com.smartnotebook.student.data.local.dao.NotebookDao
import com.smartnotebook.student.data.local.dao.PageDao
import com.smartnotebook.student.data.local.dao.PdfFileDao
import com.smartnotebook.student.data.local.dao.QuickNoteDao
import com.smartnotebook.student.data.local.dao.SubjectDao
import com.smartnotebook.student.data.local.dao.SubjectWithCount
import com.smartnotebook.student.data.local.dao.VideoItemDao
import com.smartnotebook.student.data.local.entity.NotebookEntity
import com.smartnotebook.student.data.local.entity.PageEntity
import com.smartnotebook.student.data.local.entity.PdfFileEntity
import com.smartnotebook.student.data.local.entity.QuickNoteEntity
import com.smartnotebook.student.data.local.entity.SubjectEntity
import com.smartnotebook.student.data.local.entity.VideoItemEntity
import com.smartnotebook.student.data.local.entity.VideoType
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

data class GlobalSearchResults(
    val subjects: List<SubjectEntity> = emptyList(),
    val pdfs: List<PdfFileEntity> = emptyList(),
    val videos: List<VideoItemEntity> = emptyList(),
    val notebooks: List<NotebookEntity> = emptyList(),
    val pages: List<PageEntity> = emptyList(),
    val quickNotes: List<QuickNoteEntity> = emptyList()
)

@Serializable
data class NotebookBackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val subjects: List<SubjectEntity>,
    val pdfs: List<PdfFileEntity>,
    val videos: List<VideoItemEntity>,
    val notebooks: List<NotebookEntity>,
    val pages: List<PageEntity>,
    val quickNotes: List<QuickNoteEntity>
)

// طبقة المستودع المركزية لإدارة جميع عمليات البيانات والبحث والنسخ الاحتياطي
@Singleton
class NotebookRepository @Inject constructor(
    private val subjectDao: SubjectDao,
    private val pdfFileDao: PdfFileDao,
    private val videoItemDao: VideoItemDao,
    private val notebookDao: NotebookDao,
    private val pageDao: PageDao,
    private val quickNoteDao: QuickNoteDao
) {
    fun observeSubjectsWithCount(): Flow<List<SubjectWithCount>> =
        subjectDao.observeSubjectsWithCount()

    fun observeSubject(id: Long): Flow<SubjectEntity?> =
        subjectDao.observeSubjectById(id)

    fun observeTotalPageCount(): Flow<Int> = pageDao.observeTotalPageCount()

    fun observeLatestQuickNote(): Flow<QuickNoteEntity?> = quickNoteDao.observeLatestNote()

    suspend fun createSubject(name: String, color: Long, icon: String): Long =
        subjectDao.insert(SubjectEntity(name = name, color = color, icon = icon))

    suspend fun deleteSubject(subject: SubjectEntity) = subjectDao.delete(subject)

    // --- ملفات PDF ---
    fun observePdfs(subjectId: Long): Flow<List<PdfFileEntity>> =
        pdfFileDao.observePdfsForSubject(subjectId)

    fun observePdf(pdfId: Long): Flow<PdfFileEntity?> =
        pdfFileDao.observePdfById(pdfId)

    suspend fun addPdf(subjectId: Long, name: String, uri: String): Long {
        subjectDao.touchSubject(subjectId)
        return pdfFileDao.insert(PdfFileEntity(subjectId = subjectId, name = name, uri = uri))
    }

    suspend fun savePdfLastPage(pdfId: Long, page: Int) =
        pdfFileDao.updateLastPage(pdfId, page)

    suspend fun savePdfAnnotations(pdfId: Long, annotationsJson: String) =
        pdfFileDao.updateAnnotations(pdfId, annotationsJson)

    suspend fun savePdfBookmarks(pdfId: Long, bookmarksJson: String) =
        pdfFileDao.updateBookmarks(pdfId, bookmarksJson)

    suspend fun deletePdf(pdf: PdfFileEntity) = pdfFileDao.delete(pdf)

    // --- الفيديوهات ---
    fun observeVideos(subjectId: Long): Flow<List<VideoItemEntity>> =
        videoItemDao.observeVideosForSubject(subjectId)

    fun observeVideo(videoId: Long): Flow<VideoItemEntity?> =
        videoItemDao.observeVideoById(videoId)

    suspend fun addYouTubeVideo(
        subjectId: Long,
        rawUrl: String,
        title: String,
        playlistName: String = "الافتراضية"
    ): Long {
        val videoId = extractYouTubeId(rawUrl)
        val thumbUrl = if (videoId.isNotEmpty()) {
            "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
        } else ""
        subjectDao.touchSubject(subjectId)
        return videoItemDao.insert(
            VideoItemEntity(
                subjectId = subjectId,
                type = VideoType.YOUTUBE,
                url = rawUrl,
                title = title.ifBlank { "فيديو يوتيوب ($videoId)" },
                thumbnail = thumbUrl,
                playlistName = playlistName
            )
        )
    }

    suspend fun addLocalVideo(
        subjectId: Long,
        uri: String,
        title: String,
        playlistName: String = "الافتراضية"
    ): Long {
        subjectDao.touchSubject(subjectId)
        return videoItemDao.insert(
            VideoItemEntity(
                subjectId = subjectId,
                type = VideoType.LOCAL,
                uri = uri,
                title = title,
                playlistName = playlistName
            )
        )
    }

    suspend fun saveVideoPosition(videoId: Long, positionMs: Long) =
        videoItemDao.updateLastPosition(videoId, positionMs)

    suspend fun deleteVideo(video: VideoItemEntity) = videoItemDao.delete(video)

    // --- الدفاتر والصفحات ---
    fun observeNotebooks(subjectId: Long): Flow<List<NotebookEntity>> =
        notebookDao.observeNotebooksForSubject(subjectId)

    fun observeNotebook(notebookId: Long): Flow<NotebookEntity?> =
        notebookDao.observeNotebookById(notebookId)

    fun observePages(notebookId: Long): Flow<List<PageEntity>> =
        pageDao.observePagesForNotebook(notebookId)

    suspend fun createNotebook(
        subjectId: Long,
        name: String,
        coverColor: Long,
        initialTemplate: String = "RULED"
    ): Long {
        val notebookId = notebookDao.insert(
            NotebookEntity(subjectId = subjectId, name = name, coverColor = coverColor)
        )
        pageDao.insert(
            PageEntity(
                notebookId = notebookId,
                pageNumber = 1,
                templateType = initialTemplate
            )
        )
        subjectDao.touchSubject(subjectId)
        return notebookId
    }

    suspend fun addPage(notebookId: Long, templateType: String = "RULED"): Long {
        val existing = pageDao.getPagesOnce(notebookId)
        val nextNum = (existing.maxOfOrNull { it.pageNumber } ?: 0) + 1
        notebookDao.touchNotebook(notebookId)
        return pageDao.insert(
            PageEntity(
                notebookId = notebookId,
                pageNumber = nextNum,
                templateType = templateType
            )
        )
    }

    suspend fun updatePage(page: PageEntity) {
        pageDao.update(page)
        notebookDao.touchNotebook(page.notebookId)
    }

    suspend fun deletePage(page: PageEntity) {
        pageDao.delete(page)
        val remaining = pageDao.getPagesOnce(page.notebookId)
        if (remaining.isEmpty()) {
            pageDao.insert(
                PageEntity(
                    notebookId = page.notebookId,
                    pageNumber = 1,
                    templateType = page.templateType,
                    backgroundColor = page.backgroundColor
                )
            )
        } else {
            pageDao.reorderPages(remaining)
        }
        notebookDao.touchNotebook(page.notebookId)
    }

    suspend fun reorderPages(pages: List<PageEntity>) = pageDao.reorderPages(pages)

    suspend fun deleteNotebook(notebook: NotebookEntity) {
        notebookDao.delete(notebook)
        subjectDao.touchSubject(notebook.subjectId)
    }

    // --- الملاحظات السريعة ---
    fun observeQuickNotes(subjectId: Long): Flow<List<QuickNoteEntity>> =
        quickNoteDao.observeNotesForSubject(subjectId)

    suspend fun addQuickNote(
        subjectId: Long,
        content: String,
        color: Long,
        isPinned: Boolean = false,
        reminderTime: Long? = null
    ): Long {
        subjectDao.touchSubject(subjectId)
        return quickNoteDao.insert(
            QuickNoteEntity(
                subjectId = subjectId,
                content = content,
                color = color,
                isPinned = isPinned,
                reminderTime = reminderTime
            )
        )
    }

    suspend fun updateQuickNote(note: QuickNoteEntity) = quickNoteDao.update(note)

    suspend fun deleteQuickNote(note: QuickNoteEntity) = quickNoteDao.delete(note)

    // --- البحث الشامل ---
    suspend fun searchAll(query: String): GlobalSearchResults {
        if (query.isBlank()) return GlobalSearchResults()
        return GlobalSearchResults(
            subjects = subjectDao.searchSubjects(query),
            pdfs = pdfFileDao.searchPdfs(query),
            videos = videoItemDao.searchVideos(query),
            notebooks = notebookDao.searchNotebooks(query),
            pages = pageDao.searchPages(query),
            quickNotes = quickNoteDao.searchNotes(query)
        )
    }

    // --- النسخ الاحتياطي والاستعادة ---
    suspend fun exportBackupPayload(): NotebookBackupPayload = NotebookBackupPayload(
        subjects = subjectDao.getAllOnce(),
        pdfs = pdfFileDao.getAllOnce(),
        videos = videoItemDao.getAllOnce(),
        notebooks = notebookDao.getAllOnce(),
        pages = pageDao.getAllOnce(),
        quickNotes = quickNoteDao.getAllOnce()
    )

    suspend fun restoreBackupPayload(payload: NotebookBackupPayload) {
        payload.subjects.forEach { subjectDao.insert(it) }
        payload.pdfs.forEach { pdfFileDao.insert(it) }
        payload.videos.forEach { videoItemDao.insert(it) }
        payload.notebooks.forEach { notebookDao.insert(it) }
        payload.pages.forEach { pageDao.insert(it) }
        payload.quickNotes.forEach { quickNoteDao.insert(it) }
    }

    companion object {
        // استخراج معرّف فيديو يوتيوب من مختلف صيغ الروابط
        fun extractYouTubeId(url: String): String {
            val patterns = listOf(
                Regex("(?:youtube\\.com/watch\\?v=|youtu\\.be/|youtube\\.com/embed/|youtube\\.com/shorts/)([a-zA-Z0-9_-]{11})"),
                Regex("^[a-zA-Z0-9_-]{11}$")
            )
            for (pattern in patterns) {
                val match = pattern.find(url.trim())
                if (match != null) {
                    return match.groupValues.last()
                }
            }
            return ""
        }
    }
}
