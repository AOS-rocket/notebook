package com.smartnotebook.student

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

// نقطة الدخول الرئيسية لتطبيق Hilt Dependency Injection
@HiltAndroidApp
class SmartNotebookApp : Application()
