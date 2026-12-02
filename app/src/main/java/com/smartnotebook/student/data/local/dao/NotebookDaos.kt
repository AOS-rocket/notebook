package com.smartnotebook.student.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.smartnotebook.student.data.local.entity.NotebookEntity
import com.smartnotebook.student.data.local.entity.PageEntity
import com.smartnotebook.student.data.local.entity.PdfFileEntity
import com.smartnotebook.student.data.local.entity.QuickNoteEntity
import com.smartnotebook.student.data.local.entity.SubjectEntity
import com.smartnotebook.student.data.local.entity.VideoItemEntity
import kotlinx.coroutines.flow.Flow

// نموذج لعرض المادة مع عدد الدفاتر في شاشة البداية
data class SubjectWithCount(
    val id: Long,
    val name: String,
    val color: Long,
    val icon: String,
    val createdAt: Long,
    val lastModified: Long,
    val notebookCount: Int
)

@Dao
interface SubjectDao {
    @Query(
        """
        SELECT s.*, COUNT(n.id) AS notebookCount
        FROM subjects s
        LEFT JOIN notebooks n ON s.id = n.subjectId
        GROUP BY s.id
        ORDER BY s.lastModified DESC
        """
    )
    fun observeSubjectsWithCount(): Flow<List<SubjectWithCount>>

    @Query("SELECT * FROM subjects ORDER BY lastModified DESC")
    suspend fun getAllOnce(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE id = :id")
    fun observeSubjectById(id: Long): Flow<SubjectEntity?>

    @Query("SELECT * FROM subjects WHERE name LIKE '%' || :query || '%'")
    suspend fun searchSubjects(query: String): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subject: SubjectEntity): Long

    @Update
    suspend fun update(subject: SubjectEntity)

    @Delete
    suspend fun delete(subject: SubjectEntity)

    @Query("UPDATE subjects SET lastModified = :timestamp WHERE id = :subjectId")
    suspend fun touchSubject(subjectId: Long, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface PdfFileDao {
    @Query("SELECT * FROM pdf_files WHERE subjectId = :subjectId ORDER BY addedAt DESC")
    fun observePdfsForSubject(subjectId: Long): Flow<List<PdfFileEntity>>

    @Query("SELECT * FROM pdf_files WHERE id = :pdfId")
    fun observePdfById(pdfId: Long): Flow<PdfFileEntity?>

    @Query("SELECT * FROM pdf_files")
    suspend fun getAllOnce(): List<PdfFileEntity>

    @Query("SELECT * FROM pdf_files WHERE name LIKE '%' || :query || '%'")
    suspend fun searchPdfs(query: String): List<PdfFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(pdf: PdfFileEntity): Long

    @Update
    suspend fun update(pdf: PdfFileEntity)

    @Delete
    suspend fun delete(pdf: PdfFileEntity)

    @Query("UPDATE pdf_files SET lastPage = :lastPage WHERE id = :pdfId")
    suspend fun updateLastPage(pdfId: Long, lastPage: Int)

    @Query("UPDATE pdf_files SET annotations = :annotationsJson WHERE id = :pdfId")
    suspend fun updateAnnotations(pdfId: Long, annotationsJson: String)

    @Query("UPDATE pdf_files SET bookmarks = :bookmarksJson WHERE id = :pdfId")
    suspend fun updateBookmarks(pdfId: Long, bookmarksJson: String)
}

@Dao
interface VideoItemDao {
    @Query("SELECT * FROM video_items WHERE subjectId = :subjectId ORDER BY addedAt DESC")
    fun observeVideosForSubject(subjectId: Long): Flow<List<VideoItemEntity>>

    @Query("SELECT * FROM video_items WHERE id = :videoId")
    fun observeVideoById(videoId: Long): Flow<VideoItemEntity?>

    @Query("SELECT * FROM video_items")
    suspend fun getAllOnce(): List<VideoItemEntity>

    @Query("SELECT * FROM video_items WHERE title LIKE '%' || :query || '%'")
    suspend fun searchVideos(query: String): List<VideoItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(video: VideoItemEntity): Long

    @Update
    suspend fun update(video: VideoItemEntity)

    @Delete
    suspend fun delete(video: VideoItemEntity)

    @Query("UPDATE video_items SET lastPosition = :position WHERE id = :videoId")
    suspend fun updateLastPosition(videoId: Long, position: Long)
}

@Dao
interface NotebookDao {
    @Query("SELECT * FROM notebooks WHERE subjectId = :subjectId ORDER BY lastModified DESC")
    fun observeNotebooksForSubject(subjectId: Long): Flow<List<NotebookEntity>>

    @Query("SELECT * FROM notebooks WHERE id = :notebookId")
    fun observeNotebookById(notebookId: Long): Flow<NotebookEntity?>

    @Query("SELECT * FROM notebooks")
    suspend fun getAllOnce(): List<NotebookEntity>

    @Query("SELECT * FROM notebooks WHERE name LIKE '%' || :query || '%'")
    suspend fun searchNotebooks(query: String): List<NotebookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notebook: NotebookEntity): Long

    @Update
    suspend fun update(notebook: NotebookEntity)

    @Delete
    suspend fun delete(notebook: NotebookEntity)

    @Query("UPDATE notebooks SET lastModified = :timestamp WHERE id = :notebookId")
    suspend fun touchNotebook(notebookId: Long, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface PageDao {
    @Query("SELECT * FROM pages WHERE notebookId = :notebookId ORDER BY pageNumber ASC")
    fun observePagesForNotebook(notebookId: Long): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages WHERE notebookId = :notebookId ORDER BY pageNumber ASC")
    suspend fun getPagesOnce(notebookId: Long): List<PageEntity>

    @Query("SELECT * FROM pages")
    suspend fun getAllOnce(): List<PageEntity>

    @Query("SELECT COUNT(*) FROM pages")
    fun observeTotalPageCount(): Flow<Int>

    @Query(
        """
        SELECT * FROM pages
        WHERE textData LIKE '%' || :query || '%'
           OR recognizedText LIKE '%' || :query || '%'
        """
    )
    suspend fun searchPages(query: String): List<PageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: PageEntity): Long

    @Update
    suspend fun update(page: PageEntity)

    @Delete
    suspend fun delete(page: PageEntity)

    @Transaction
    suspend fun reorderPages(pages: List<PageEntity>) {
        pages.forEachIndexed { index, page ->
            update(page.copy(pageNumber = index + 1))
        }
    }
}

@Dao
interface QuickNoteDao {
    @Query(
        """
        SELECT * FROM quick_notes
        WHERE subjectId = :subjectId
        ORDER BY isPinned DESC, createdAt DESC
        """
    )
    fun observeNotesForSubject(subjectId: Long): Flow<List<QuickNoteEntity>>

    @Query("SELECT * FROM quick_notes ORDER BY isPinned DESC, createdAt DESC LIMIT 1")
    fun observeLatestNote(): Flow<QuickNoteEntity?>

    @Query("SELECT * FROM quick_notes")
    suspend fun getAllOnce(): List<QuickNoteEntity>

    @Query("SELECT * FROM quick_notes WHERE content LIKE '%' || :query || '%'")
    suspend fun searchNotes(query: String): List<QuickNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: QuickNoteEntity): Long

    @Update
    suspend fun update(note: QuickNoteEntity)

    @Delete
    suspend fun delete(note: QuickNoteEntity)
}
