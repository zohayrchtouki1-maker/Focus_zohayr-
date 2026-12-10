package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import kotlinx.coroutines.delay

/**
 * Lightweight, GPU-accelerated fullscreen dark-themed video intro splash screen.
 * - Strictly 1.2s-1.5s max duration with smooth opacity fade.
 * - Center-crop scaling via TextureView Matrix (zero black bars, zero stretching).
 * - Immediate MediaPlayer & Surface release on dispose.
 */
@Composable
fun IntroVideoSplashScreen(
    onFinished: () -> Unit
) {
    var hasCompleted by remember { mutableStateOf(false) }
    var isVideoReady by remember { mutableStateOf(false) }
    var isFadingOut by remember { mutableStateOf(false) }

    fun triggerFinish() {
        if (!hasCompleted) {
            hasCompleted = true
            isFadingOut = true
            onFinished()
        }
    }

    // Hard cap at 1.4s max (1200ms play + 200ms fade) so intro is always snappy
    LaunchedEffect(Unit) {
        delay(1250L)
        isFadingOut = true
        delay(200L)
        triggerFinish()
    }

    val containerAlpha by animateFloatAsState(
        targetValue = if (isFadingOut) 0f else 1f,
        animationSpec = tween(durationMillis = 200),
        label = "introContainerAlpha"
    )
    val videoAlpha by animateFloatAsState(
        targetValue = if (isVideoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "introVideoAlpha"
    )

    BackHandler(enabled = true) { }

    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaPlayerRef?.setOnCompletionListener(null)
                mediaPlayerRef?.setOnPreparedListener(null)
                mediaPlayerRef?.setOnInfoListener(null)
                mediaPlayerRef?.setOnErrorListener(null)
                if (mediaPlayerRef?.isPlaying == true) {
                    mediaPlayerRef?.stop()
                }
                mediaPlayerRef?.release()
            } catch (_: Exception) {
            }
            mediaPlayerRef = null
            try {
                surfaceRef?.release()
            } catch (_: Exception) {
            }
            surfaceRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .graphicsLayer { alpha = containerAlpha }
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = videoAlpha },
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            viewWidth: Int,
                            viewHeight: Int
                        ) {
                            val surface = Surface(surfaceTexture)
                            surfaceRef = surface
                            try {
                                val uri = Uri.parse("android.resource://${ctx.packageName}/${R.raw.intro_video}")
                                val mp = MediaPlayer().apply {
                                    setDataSource(ctx, uri)
                                    setSurface(surface)
                                    isLooping = false
                                    setOnPreparedListener { player ->
                                        val vw = player.videoWidth.toFloat()
                                        val vh = player.videoHeight.toFloat()
                                        if (vw > 0f && vh > 0f && viewWidth > 0 && viewHeight > 0) {
                                            val maxScale = maxOf(viewWidth / vw, viewHeight / vh)
                                            val matrix = Matrix().apply {
                                                setScale(
                                                    (vw * maxScale) / viewWidth,
                                                    (vh * maxScale) / viewHeight,
                                                    viewWidth / 2f,
                                                    viewHeight / 2f
                                                )
                                            }
                                            setTransform(matrix)
                                        }
                                        player.start()
                                        isVideoReady = true
                                    }
                                    setOnInfoListener { _, what, _ ->
                                        if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                            isVideoReady = true
                                        }
                                        false
                                    }
                                    setOnCompletionListener {
                                        triggerFinish()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        triggerFinish()
                                        true
                                    }
                                    prepareAsync()
                                }
                                mediaPlayerRef = mp
                            } catch (_: Exception) {
                                triggerFinish()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surfaceTexture: SurfaceTexture,
                            viewWidth: Int,
                            viewHeight: Int
                        ) {
                            val mp = mediaPlayerRef ?: return
                            try {
                                val vw = mp.videoWidth.toFloat()
                                val vh = mp.videoHeight.toFloat()
                                if (vw > 0f && vh > 0f && viewWidth > 0 && viewHeight > 0) {
                                    val maxScale = maxOf(viewWidth / vw, viewHeight / vh)
                                    val matrix = Matrix().apply {
                                        setScale(
                                            (vw * maxScale) / viewWidth,
                                            (vh * maxScale) / viewHeight,
                                            viewWidth / 2f,
                                            viewHeight / 2f
                                        )
                                    }
                                    setTransform(matrix)
                                }
                            } catch (_: Exception) {
                            }
                        }

                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                            try {
                                mediaPlayerRef?.release()
                            } catch (_: Exception) {
                            }
                            mediaPlayerRef = null
                            try {
                                surfaceRef?.release()
                            } catch (_: Exception) {
                            }
                            surfaceRef = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                    }
                }
            }
        )
    }
}
