package com.smartnotebook.student.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.room.Room
import com.smartnotebook.student.MainActivity
import com.smartnotebook.student.data.local.SmartNotebookDatabase
import kotlinx.coroutines.flow.firstOrNull

// ويدجت الشاشة الرئيسية لتابلت Xiaomi Pad 6 لعرض آخر مادة وآخر ملاحظة
class LastNotebookWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = Room.databaseBuilder(
            context,
            SmartNotebookDatabase::class.java,
            "smart_student_notebook.db"
        ).build()

        val lastSubject = runCatching { db.subjectDao().getAllOnce().firstOrNull() }.getOrNull()
        val lastNote = runCatching { db.quickNoteDao().observeLatestNote().firstOrNull() }.getOrNull()
        db.close()

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.surface)
                        .clickable(actionStartActivity<MainActivity>())
                        .padding(16.dp)
                ) {
                    Text(
                        text = "دفتر الطالب الذكي",
                        style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.primary)
                    )
                    Spacer(GlanceModifier.height(6.dp))
                    Text(
                        text = lastSubject?.name ?: "ابدأ بإضافة مادة جديدة",
                        style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        text = lastNote?.content ?: "اضغط للفتح والكتابة بالقلم الذكي",
                        maxLines = 2,
                        style = TextStyle(fontSize = 13.sp)
                    )
                }
            }
        }
    }
}

class LastNotebookWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LastNotebookWidget()
}
