package com.smartnotebook.student.ui.video

import android.app.Activity
import android.app.PictureInPictureParams
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import com.smartnotebook.student.data.local.entity.VideoType
import com.smartnotebook.student.data.repository.NotebookRepository
import com.smartnotebook.student.ui.canvas.InkStroke
import com.smartnotebook.student.ui.canvas.PageTemplate
import com.smartnotebook.student.ui.canvas.PenTool
import com.smartnotebook.student.ui.canvas.StylusDrawingCanvas
import com.smartnotebook.student.ui.viewmodel.VideoPlayerViewModel

// مشغل الفيديو المدمج: يوتيوب (PierfrancescoSoffritti) + محلي (Media3/ExoPlayer) + PiP + شريط رسم جانبي
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    onBack: () -> Unit,
    viewModel: VideoPlayerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val video by viewModel.video.collectAsStateWithLifecycle()

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showNoteDrawer by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var drawerStrokes by remember { mutableStateOf<List<InkStroke>>(emptyList()) }

    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    Scaffold(
        topBar = {
            if (!isFullscreen) {
                TopAppBar(
                    title = { Text(video?.title ?: "مشغل الفيديو") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                        }
                    },
                    actions = {
                        Box {
                            IconButton(onClick = { showSpeedMenu = true }) {
                                Icon(Icons.Default.Speed, contentDescription = "سرعة التشغيل")
                            }
                            DropdownMenu(
                                expanded = showSpeedMenu,
                                onDismissRequest = { showSpeedMenu = false }
                            ) {
                                speeds.forEach { spd ->
                                    DropdownMenuItem(
                                        text = { Text("${spd}x") },
                                        onClick = {
                                            playbackSpeed = spd
                                            showSpeedMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        // تفعيل نافذة Picture-in-Picture للكتابة أثناء المشاهدة
                        IconButton(onClick = {
                            val activity = context as? Activity
                            if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val params = PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .build()
                                activity.enterPictureInPictureMode(params)
                            }
                        }) {
                            Icon(Icons.Default.PictureInPictureAlt, contentDescription = "نافذة عائمة")
                        }

                        IconButton(onClick = { showNoteDrawer = !showNoteDrawer }) {
                            Icon(Icons.Default.Draw, contentDescription = "شريط الملاحظات")
                        }

                        IconButton(onClick = { isFullscreen = !isFullscreen }) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "ملء الشاشة")
                        }
                    }
                )
            }
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val item = video
                if (item != null) {
                    if (item.type == VideoType.YOUTUBE) {
                        val ytId = NotebookRepository.extractYouTubeId(item.url)
                        var ytPlayerRef by remember { mutableStateOf<YouTubePlayer?>(null) }

                        ytPlayerRef?.setPlaybackRate(
                            when (playbackSpeed) {
                                0.5f -> PlayerConstants.PlaybackRate.RATE_0_5
                                1.5f -> PlayerConstants.PlaybackRate.RATE_1_5
                                2.0f -> PlayerConstants.PlaybackRate.RATE_2
                                else -> PlayerConstants.PlaybackRate.RATE_1
                            }
                        )

                        AndroidView(
                            factory = { ctx ->
                                YouTubePlayerView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    lifecycleOwner.lifecycle.addObserver(this)
                                    addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
                                        override fun onReady(youTubePlayer: YouTubePlayer) {
                                            ytPlayerRef = youTubePlayer
                                            youTubePlayer.loadVideo(ytId, item.lastPosition / 1000f)
                                        }

                                        override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                                            viewModel.savePosition((second * 1000).toLong())
                                        }
                                    })
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // مشغل ExoPlayer / Media3 للفيديوهات المحلية
                        val exoPlayer = remember(item.uri) {
                            ExoPlayer.Builder(context).build().apply {
                                setMediaItem(MediaItem.fromUri(Uri.parse(item.uri)))
                                prepare()
                                seekTo(item.lastPosition)
                                playWhenReady = true
                            }
                        }

                        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)

                        DisposableEffect(exoPlayer) {
                            onDispose {
                                viewModel.savePosition(exoPlayer.currentPosition)
                                exoPlayer.release()
                            }
                        }

                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = true
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // شريط جانبي للكتابة بالقلم أثناء مشاهدة الفيديو (خاصة في وضع التابلت الأفقي)
            AnimatedVisibility(visible = showNoteDrawer) {
                Column(
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ملاحظات المحاضرة بالقلم", style = MaterialTheme.typography.titleSmall)
                        if (isFullscreen) {
                            IconButton(onClick = { isFullscreen = false }) {
                                Icon(Icons.Default.Fullscreen, contentDescription = "إنهاء ملء الشاشة")
                            }
                        }
                    }
                    StylusDrawingCanvas(
                        strokes = drawerStrokes,
                        textAnnotations = emptyList(),
                        template = PageTemplate.RULED,
                        backgroundColor = 0xFFFFFFFF,
                        activeTool = PenTool.PEN,
                        activeColor = 0xFF0F172A,
                        strokeWidth = 3.5f,
                        palmRejectionEnabled = true,
                        pressureSensitivityEnabled = true,
                        stylusButtonEraserEnabled = true,
                        isTextLayerActive = false,
                        onStrokesChanged = { drawerStrokes = it },
                        onTextAnnotationsChanged = {}
                    )
                }
            }
        }
    }
}
