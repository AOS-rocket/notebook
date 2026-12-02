package com.smartnotebook.student.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartnotebook.student.data.datastore.AppLanguage
import com.smartnotebook.student.data.datastore.ThemeMode
import com.smartnotebook.student.ui.viewmodel.SettingsViewModel

// شاشة الإعدادات: المظهر، ألوان Material You، اللغة (RTL/LTR)، إعدادات قلم Xiaomi، القفل بالبصمة/PIN، النسخ الاحتياطي ZIP
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val totalPages by viewModel.totalPages.collectAsStateWithLifecycle()
    var pinInput by remember(settings.appPinCode) { mutableStateOf(settings.appPinCode) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let {
            viewModel.exportBackupZip(context, it) { ok ->
                Toast.makeText(
                    context,
                    if (ok) "تم تصدير النسخة الاحتياطية بنجاح" else "فشل التصدير",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.restoreBackupZip(context, it) { ok ->
                Toast.makeText(
                    context,
                    if (ok) "تمت استعادة البيانات بنجاح" else "ملف النسخة الاحتياطية غير صالح",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات والنسخ الاحتياطي") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("المظهر واللغة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemeMode.entries.forEach { mode ->
                    OutlinedButton(onClick = { viewModel.setThemeMode(mode) }) {
                        Text(
                            when (mode) {
                                ThemeMode.LIGHT -> "فاتح"
                                ThemeMode.DARK -> "ليلي"
                                ThemeMode.AUTO -> "تلقائي"
                            } + if (settings.themeMode == mode) " ✓" else ""
                        )
                    }
                }
            }
            SettingSwitchRow("ألوان Material You الديناميكية", settings.dynamicColor, viewModel::setDynamicColor)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = { viewModel.setLanguage(AppLanguage.ARABIC) }) {
                    Text("العربية (RTL)" + if (settings.language == AppLanguage.ARABIC) " ✓" else "")
                }
                TextButton(onClick = { viewModel.setLanguage(AppLanguage.ENGLISH) }) {
                    Text("English (LTR)" + if (settings.language == AppLanguage.ENGLISH) " ✓" else "")
                }
            }

            HorizontalDivider()
            Text("قلم Xiaomi Smart Pen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            SettingSwitchRow("تجاهل راحة اليد (Palm Rejection)", settings.palmRejectionEnabled, viewModel::setPalmRejection)
            SettingSwitchRow("حساسية ضغط القلم (Pressure)", settings.pressureSensitivityEnabled, viewModel::setPressureSensitivity)
            SettingSwitchRow("زر القلم الجانبي يعمل كممحاة", settings.stylusButtonEraserEnabled, viewModel::setStylusButtonEraser)

            HorizontalDivider()
            Text("الأمان وقفل التطبيق", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            SettingSwitchRow("تفعيل قفل التطبيق (PIN / البصمة)", settings.appLockEnabled) { enabled ->
                viewModel.setAppLock(enabled, pinInput)
            }
            OutlinedTextField(
                value = pinInput,
                onValueChange = { pinInput = it.take(6) },
                label = { Text("رمز PIN (4-6 أرقام)") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = { viewModel.setAppLock(true, pinInput) }) {
                Text("حفظ رمز PIN")
            }

            HorizontalDivider()
            Text("النسخ الاحتياطي والإحصائيات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("إجمالي الصفحات المكتوبة: $totalPages · ساعات الدراسة: ${settings.totalStudyMinutes / 60} ساعة")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { exportLauncher.launch("SmartStudentNotebook_Backup.zip") }) {
                    Text("تصدير نسخة ZIP")
                }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/zip")) }) {
                    Text("استعادة من ZIP")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
