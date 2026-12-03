package com.smartnotebook.student.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

// جدول المواد الدراسية
@Serializable
@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long, // اللون بصيغة ARGB Hex مثل 0xFF1D4ED8
    val icon: String, // اسم الأيقونة المختارة للمادة
    val createdAt: Long = System.currentTimeMillis(),
    val lastModified: Long = System.currentTimeMillis()
)

// جدول ملفات الـ PDF المرتبطة بكل مادة
@Serializable
@Entity(
    tableName = "pdf_files",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId")]
)
data class PdfFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val name: String,
    val uri: String,
    val lastPage: Int = 0,
    val bookmarks: String = "[]", // قائمة أرقام الصفحات المرجعية بصيغة JSON
    val annotations: String = "{}", // رسومات القلم فوق كل صفحة بصيغة JSON
    val addedAt: Long = System.currentTimeMillis()
)

enum class VideoType {
    YOUTUBE,
    LOCAL
}

// جدول الفيديوهات (يوتيوب + محلي) مع دعم قوائم التشغيل
@Serializable
@Entity(
    tableName = "video_items",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId")]
)
data class VideoItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val type: VideoType,
    val url: String = "",
    val uri: String = "",
    val title: String,
    val thumbnail: String = "",
    val duration: Long = 0L,
    val lastPosition: Long = 0L,
    val playlistName: String = "الافتراضية",
    val addedAt: Long = System.currentTimeMillis()
)

// جدول الدفاتر
@Serializable
@Entity(
    tableName = "notebooks",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId")]
)
data class NotebookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val name: String,
    val coverColor: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val lastModified: Long = System.currentTimeMillis()
)

// جدول صفحات الدفتر (لا نهائية الصفحات)
@Serializable
@Entity(
    tableName = "pages",
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("notebookId")]
)
data class PageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notebookId: Long,
    val pageNumber: Int,
    val templateType: String = "RULED", // RULED, GRID, DOTS, BLANK, RULED_MARGIN, MUSIC_STAFF, GRAPH
    val backgroundColor: Long = 0xFFFFFFFF,
    val canvasData: String = "[]", // بيانات الرسم بالقلم بصيغة JSON Paths
    val textData: String = "[]", // طبقة النصوص المنسقة بصيغة JSON
    val imageData: String = "[]", // الصور المضافة على الورقة بدون حواف بصيغة JSON
    val recognizedText: String = "", // ناتج التعرف الضوئي على خط اليد للبحث السريع
    val createdAt: Long = System.currentTimeMillis()
)

// جدول الملاحظات السريعة (Sticky Notes)
@Serializable
@Entity(
    tableName = "quick_notes",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId")]
)
data class QuickNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val content: String,
    val color: Long = 0xFFFEF3C7,
    val isPinned: Boolean = false,
    val reminderTime: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
