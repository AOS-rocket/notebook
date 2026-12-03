package com.smartnotebook.student.ui.canvas

import kotlinx.serialization.Serializable

// أدوات الرسم المدعومة لقلم Xiaomi Smart Pen
enum class PenTool {
    PEN,          // قلم حبر سلس بحساسية الضغط
    PENCIL,       // قلم رصاص بملمس ناعم
    HIGHLIGHTER,  // قلم تحديد شفاف
    ERASER,       // ممحاة (أو زر القلم الجانبي)
    LINE,         // خط مستقيم
    CIRCLE,       // دائرة / شكل بيضاوي
    RECTANGLE,    // مستطيل
    ARROW,        // سهم هندسي
    SELECT        // تحديد وتحريك العناصر
}

// وضع الممحاة: مسح جزئي للجزء الملامس فقط أو مسح الخط بالكامل
enum class EraserMode {
    PARTIAL,
    WHOLE
}

// وضع أداة التحريك: تحديد بالحبل أو عنصر واحد
enum class SelectMode {
    LASSO,
    SINGLE
}

// أنماط الصفحات الـ 7 المطلوبة
enum class PageTemplate(val titleAr: String, val titleEn: String) {
    RULED("مسطر", "Ruled"),
    GRID("مربعات", "Grid"),
    DOTS("نقاط", "Dots"),
    BLANK("فارغ", "Blank"),
    RULED_MARGIN("مسطر مع هامش", "Cornell / Margin"),
    MUSIC_STAFF("مخطط موسيقي", "Music Staff"),
    GRAPH("ورق رسم بياني", "Graph Paper")
}

@Serializable
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f, // ضغط القلم من 0.0 إلى 1.0
    val tilt: Float = 0f
)

@Serializable
data class InkStroke(
    val id: String,
    val tool: PenTool,
    val color: Long,
    val baseWidth: Float,
    val points: List<StrokePoint>,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val cutStart: Boolean = false,
    val cutEnd: Boolean = false
)

@Serializable
data class TextAnnotation(
    val id: String,
    val text: String,
    val x: Float,
    val y: Float,
    val fontSize: Float = 18f,
    val boxWidth: Float = 240f,
    val color: Long = 0xFF0F172A,
    val isBold: Boolean = false,
    val isItalic: Boolean = false
)

@Serializable
data class ImageAnnotation(
    val id: String,
    val uri: String,
    val x: Float,
    val y: Float,
    val width: Float = 260f,
    val height: Float = 200f
)

// لوحة الألوان الـ 16 المنسقة للرسم والملاحظات
object NotebookPalette {
    val colors16: List<Long> = listOf(
        0xFF0F172A, // أسود حبري
        0xFF1E3A8A, // أزرق أكاديمي
        0xFF0284C7, // أزرق سماوي
        0xFF0D9488, // فيروزي
        0xFF059669, // زمردي
        0xFF65A30D, // زيتوني
        0xFFD97706, // كهرماني
        0xFFEA580C, // برتقالي
        0xFFDC2626, // قرمزي
        0xFFBE185D, // وردي داكن
        0xFF7C3AED, // بنفسجي
        0xFF4F46E5, // نيلي
        0xFF78350F, // بني
        0xFF475569, // رمادي داكن
        0xFF94A3B8, // رمادي فاتح
        0xFFFACC15  // أصفر تحديد
    )
}
