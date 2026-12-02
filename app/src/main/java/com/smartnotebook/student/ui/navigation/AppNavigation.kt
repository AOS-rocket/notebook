package com.smartnotebook.student.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartnotebook.student.ui.pdf.PdfViewerScreen
import com.smartnotebook.student.ui.screens.HomeScreen
import com.smartnotebook.student.ui.screens.NotebookEditorScreen
import com.smartnotebook.student.ui.screens.SettingsScreen
import com.smartnotebook.student.ui.screens.SubjectScreen
import com.smartnotebook.student.ui.video.VideoPlayerScreen

// مسارات التنقل بين شاشات التطبيق عبر Navigation Compose
sealed class Routes(val route: String) {
    data object Home : Routes("home")
    data object Settings : Routes("settings")
    data object Subject : Routes("subject/{subjectId}") {
        fun create(subjectId: Long) = "subject/$subjectId"
    }
    data object PdfViewer : Routes("pdf/{pdfId}") {
        fun create(pdfId: Long) = "pdf/$pdfId"
    }
    data object VideoPlayer : Routes("video/{videoId}") {
        fun create(videoId: Long) = "video/$videoId"
    }
    data object NotebookEditor : Routes("notebook/{notebookId}") {
        fun create(notebookId: Long) = "notebook/$notebookId"
    }
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.Home.route
    ) {
        composable(Routes.Home.route) {
            HomeScreen(
                onOpenSubject = { subjectId ->
                    navController.navigate(Routes.Subject.create(subjectId))
                },
                onOpenSettings = {
                    navController.navigate(Routes.Settings.route)
                }
            )
        }

        composable(Routes.Settings.route) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Routes.Subject.route,
            arguments = listOf(navArgument("subjectId") { type = NavType.LongType })
        ) {
            SubjectScreen(
                onBack = { navController.popBackStack() },
                onOpenPdf = { pdfId -> navController.navigate(Routes.PdfViewer.create(pdfId)) },
                onOpenVideo = { videoId -> navController.navigate(Routes.VideoPlayer.create(videoId)) },
                onOpenNotebook = { notebookId -> navController.navigate(Routes.NotebookEditor.create(notebookId)) }
            )
        }

        composable(
            route = Routes.PdfViewer.route,
            arguments = listOf(navArgument("pdfId") { type = NavType.LongType })
        ) {
            PdfViewerScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Routes.VideoPlayer.route,
            arguments = listOf(navArgument("videoId") { type = NavType.LongType })
        ) {
            VideoPlayerScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Routes.NotebookEditor.route,
            arguments = listOf(navArgument("notebookId") { type = NavType.LongType })
        ) {
            NotebookEditorScreen(onBack = { navController.popBackStack() })
        }
    }
}
