package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R

/**
 * Fullscreen dark-themed video intro splash screen using TextureView + MediaPlayer
 * with center-crop scaling (no black bars, no stretching, no white flash) and clean
 * resource disposal upon completion.
 */
@Composable
fun IntroVideoSplashScreen(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    var hasCompleted by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!hasCompleted) {
            hasCompleted = true
            onFinished()
        }
    }

    // Block back button during the intro splash
    BackHandler(enabled = true) { }

    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaPlayerRef?.setOnCompletionListener(null)
                mediaPlayerRef?.setOnPreparedListener(null)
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
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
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
                                            val scaleX = viewWidth / vw
                                            val scaleY = viewHeight / vh
                                            val maxScale = maxOf(scaleX, scaleY)
                                            val scaledW = vw * maxScale
                                            val scaledH = vh * maxScale
                                            val matrix = Matrix().apply {
                                                setScale(scaledW / viewWidth, scaledH / viewHeight, viewWidth / 2f, viewHeight / 2f)
                                            }
                                            setTransform(matrix)
                                        }
                                        player.start()
                                    }
                                    setOnCompletionListener {
                                        finishOnce()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        finishOnce()
                                        true
                                    }
                                    prepareAsync()
                                }
                                mediaPlayerRef = mp
                            } catch (_: Exception) {
                                finishOnce()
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
                                        setScale((vw * maxScale) / viewWidth, (vh * maxScale) / viewHeight, viewWidth / 2f, viewHeight / 2f)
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
