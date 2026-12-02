package com.smartnotebook.student.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartnotebook.student.data.local.dao.SubjectWithCount
import com.smartnotebook.student.ui.theme.SmartNotebookTheme
import com.smartnotebook.student.ui.viewmodel.HomeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// شاشة البداية الرئيسية: شبكة متجاوبة للمواد الدراسية (4-5 أعمدة أفقياً، 2-3 عمودياً)
@Composable
fun HomeScreen(
    onOpenSubject: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val totalPages by viewModel.totalPages.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    HomeScreenContent(
        subjects = subjects,
        totalPages = totalPages,
        studyMinutes = settings.totalStudyMinutes,
        searchQuery = searchQuery,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onOpenSubject = onOpenSubject,
        onOpenSettings = onOpenSettings,
        onAddSubject = viewModel::addSubject
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenContent(
    subjects: List<SubjectWithCount>,
    totalPages: Int,
    studyMinutes: Long,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenSubject: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onAddSubject: (String, Long, String) -> Unit
) {
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val gridColumns = if (isLandscape) 4 else 2

    var showSearch by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (showSearch) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("ابحث في المواد، الملفات، الملاحظات...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "دفتر الطالب الذكي",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(Icons.Default.Search, contentDescription = "بحث")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "الإعدادات")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة مادة")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            // شريط إحصائيات الدراسة البسيط
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StatSummaryCard(label = "المواد", value = "${subjects.size}", modifier = Modifier.weight(1f))
                StatSummaryCard(label = "الصفحات المكتوبة", value = "$totalPages", modifier = Modifier.weight(1f))
                StatSummaryCard(label = "ساعات الدراسة", value = String.format(Locale.US, "%.1f س", studyMinutes / 60f), modifier = Modifier.weight(1f))
            }

            val visibleSubjects = remember(subjects, searchQuery) {
                if (searchQuery.isBlank()) subjects
                else subjects.filter { it.name.contains(searchQuery, ignoreCase = true) }
            }

            if (visibleSubjects.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "اضغط على زر (+) لإضافة أول مادة دراسية",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(visibleSubjects, key = { it.id }) { subject ->
                        SubjectCard(subject = subject, onClick = { onOpenSubject(subject.id) })
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddSubjectDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, color, icon ->
                onAddSubject(name, color, icon)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun StatSummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(text = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SubjectCard(subject: SubjectWithCount, onClick: () -> Unit) {
    val accent = Color(subject.color)
    val dateFormat = remember { SimpleDateFormat("dd MMM", Locale("ar")) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = resolveSubjectIcon(subject.icon),
                    contentDescription = subject.name,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = subject.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${subject.notebookCount} دفاتر · آخر تعديل ${dateFormat.format(Date(subject.lastModified))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddSubjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Long, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(0xFF1D4ED8) }
    var selectedIcon by remember { mutableStateOf("book") }
    val colors = listOf(0xFF1D4ED8, 0xFF0F766E, 0xFFB45309, 0xFFBE185D, 0xFF4F46E5, 0xFF059669)
    val icons = listOf("book", "math", "science", "code")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مادة دراسية") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المادة (مثل: الفيزياء)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .clickable { selectedColor = c }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    icons.forEach { ic ->
                        IconButton(onClick = { selectedIcon = ic }) {
                            Icon(
                                resolveSubjectIcon(ic),
                                contentDescription = ic,
                                tint = if (selectedIcon == ic) Color(selectedColor) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, selectedColor, selectedIcon) }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

fun resolveSubjectIcon(icon: String): ImageVector = when (icon) {
    "math" -> Icons.Default.Calculate
    "science" -> Icons.Default.Science
    "code" -> Icons.Default.Code
    else -> Icons.Default.Book
}

@Preview(showBackground = true, widthDp = 1280, heightDp = 800)
@Composable
fun HomeScreenTabletPreview() {
    SmartNotebookTheme {
        HomeScreenContent(
            subjects = listOf(
                SubjectWithCount(1, "التحليل الرياضي", 0xFF1D4ED8, "math", 0L, System.currentTimeMillis(), 3),
                SubjectWithCount(2, "الفيزياء الحديثة", 0xFF0F766E, "science", 0L, System.currentTimeMillis(), 2),
                SubjectWithCount(3, "هندسة البرمجيات", 0xFF4F46E5, "code", 0L, System.currentTimeMillis(), 4),
                SubjectWithCount(4, "الأدب العربي", 0xFFB45309, "book", 0L, System.currentTimeMillis(), 1)
            ),
            totalPages = 42,
            studyMinutes = 185,
            searchQuery = "",
            onSearchQueryChange = {},
            onOpenSubject = {},
            onOpenSettings = {},
            onAddSubject = { _, _, _ -> }
        )
    }
}
