package com.smartnotebook.student.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.smartnotebook.student.data.local.dao.NotebookDao
import com.smartnotebook.student.data.local.dao.PageDao
import com.smartnotebook.student.data.local.dao.PdfFileDao
import com.smartnotebook.student.data.local.dao.QuickNoteDao
import com.smartnotebook.student.data.local.dao.SubjectDao
import com.smartnotebook.student.data.local.dao.VideoItemDao
import com.smartnotebook.student.data.local.entity.NotebookEntity
import com.smartnotebook.student.data.local.entity.PageEntity
import com.smartnotebook.student.data.local.entity.PdfFileEntity
import com.smartnotebook.student.data.local.entity.QuickNoteEntity
import com.smartnotebook.student.data.local.entity.SubjectEntity
import com.smartnotebook.student.data.local.entity.VideoItemEntity
import com.smartnotebook.student.data.local.entity.VideoType

class Converters {
    @TypeConverter
    fun fromVideoType(value: VideoType): String = value.name

    @TypeConverter
    fun toVideoType(value: String): VideoType =
        runCatching { VideoType.valueOf(value) }.getOrDefault(VideoType.YOUTUBE)
}

@Database(
    entities = [
        SubjectEntity::class,
        PdfFileEntity::class,
        VideoItemEntity::class,
        NotebookEntity::class,
        PageEntity::class,
        QuickNoteEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class SmartNotebookDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun pdfFileDao(): PdfFileDao
    abstract fun videoItemDao(): VideoItemDao
    abstract fun notebookDao(): NotebookDao
    abstract fun pageDao(): PageDao
    abstract fun quickNoteDao(): QuickNoteDao
}
