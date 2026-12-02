# دفتر الطالب الذكي (Smart Student Notebook)
تطبيق أندرويد متكامل ومُحسَّن لتابلت **Xiaomi Pad 6** (شاشة 11 إنش بدقة 2880×1800 ومعدل 120Hz وقلم Xiaomi Smart Pen الجيلي).

## هيكل المشروع
- `com.smartnotebook.student.data.local` — جداول Room (Subjects, PdfFiles, VideoItems, Notebooks, Pages, QuickNotes) + DAOs + DataStore
- `com.smartnotebook.student.data.repository` — طبقة المستودع وإدارة البيانات
- `com.smartnotebook.student.di` — حقن الاعتماديات عبر Hilt
- `com.smartnotebook.student.ui.canvas` — محرك الرسم بالقلم (`MotionEvent` + حساسية الضغط + زر القلم كممحاة + Palm Rejection + 7 قوالب صفحات)
- `com.smartnotebook.student.ui.pdf` — عارض PDF عبر `PdfRenderer` مع طبقة الحبر والإشارات المرجعية والوضع الليلي
- `com.smartnotebook.student.ui.video` — مشغل YouTube المدمج + Media3/ExoPlayer + PiP + شريط الملاحظات الجانبي
- `com.smartnotebook.student.ui.screens` — واجهات Jetpack Compose (Material 3 Expressive) متجاوبة للوضع الأفقي والعمودي
- `com.smartnotebook.student.widget` — ويدجت الشاشة الرئيسية عبر Jetpack Glance

## خطوات التشغيل في Android Studio
1. افتح Android Studio (إصدار Ladybug 2024.2 أو أحدث).
2. اختر **File → Open** وحدد مجلد المشروع `android_app`.
3. تأكد من توفر **JDK 17** في `Settings → Build, Execution, Deployment → Build Tools → Gradle`.
4. انتظر حتى ينتهي Gradle Sync من تحميل المكتبات (Compose BOM, Room, Hilt, Media3, YouTube Player, Glance).
5. لتفعيل الخطوط العربية (Cairo / Tajawal)، ضع ملفات `cairo_regular.ttf`, `cairo_bold.ttf`, `tajawal_regular.ttf` داخل `app/src/main/res/font/` أو استخدم الخطوط المدمجة تلقائياً.
6. صل جهاز **Xiaomi Pad 6** عبر USB Debugging أو اختر محاكي Tablet (11 inch, 2880×1800) واضغط **Run ▶**.
