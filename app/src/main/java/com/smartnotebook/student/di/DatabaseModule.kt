package com.smartnotebook.student.di

import android.content.Context
import androidx.room.Room
import com.smartnotebook.student.data.local.SmartNotebookDatabase
import com.smartnotebook.student.data.local.dao.NotebookDao
import com.smartnotebook.student.data.local.dao.PageDao
import com.smartnotebook.student.data.local.dao.PdfFileDao
import com.smartnotebook.student.data.local.dao.QuickNoteDao
import com.smartnotebook.student.data.local.dao.SubjectDao
import com.smartnotebook.student.data.local.dao.VideoItemDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// وحدة حقن قاعدة البيانات والـ DAOs عبر Hilt
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SmartNotebookDatabase =
        Room.databaseBuilder(
            context,
            SmartNotebookDatabase::class.java,
            "smart_student_notebook.db"
        )
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideSubjectDao(db: SmartNotebookDatabase): SubjectDao = db.subjectDao()

    @Provides
    fun providePdfFileDao(db: SmartNotebookDatabase): PdfFileDao = db.pdfFileDao()

    @Provides
    fun provideVideoItemDao(db: SmartNotebookDatabase): VideoItemDao = db.videoItemDao()

    @Provides
    fun provideNotebookDao(db: SmartNotebookDatabase): NotebookDao = db.notebookDao()

    @Provides
    fun providePageDao(db: SmartNotebookDatabase): PageDao = db.pageDao()

    @Provides
    fun provideQuickNoteDao(db: SmartNotebookDatabase): QuickNoteDao = db.quickNoteDao()
}
