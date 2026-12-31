package com.example.ui

import android.opengl.GLSurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.GameEngine
import com.example.game.WorldMapData
import com.example.ui.gl.City3DRenderer
import kotlin.math.sin

/**
 * Full-screen hardware-accelerated OpenGL ES 2.0 3D Third-Person Open-World viewport
 * with sunset sky dome, skyscrapers, ocean, cars, characters & cinematic HUD overlays.
 */
@Composable
fun WorldCanvas(
    engine: GameEngine,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    val isPreview = LocalInspectionMode.current

    Box(modifier = modifier.fillMaxSize()) {
        if (isPreview) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1A2444), Color(0xFFD9723C), Color(0xFF1C2028))
                        )
                    )
            )
        } else {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val glView = remember(engine) {
                GLSurfaceView(context).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(City3DRenderer(engine))
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            }

            DisposableEffect(lifecycleOwner, glView) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> glView.onResume()
                        Lifecycle.Event.ON_PAUSE -> glView.onPause()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    glView.onPause()
                }
            }

            AndroidView(
                factory = { glView },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle cinematic screen-space FX overlay synced to simulation tick
        Canvas(modifier = Modifier.fillMaxSize()) {
            val _tick = frameTick

            // Special Ability cinematic vignette tint
            if (engine.specialActive) {
                val accent = WorldMapData.characters[engine.activeCharacter]?.accent ?: Color(0xFFF5B72F)
                drawRect(color = accent.copy(alpha = 0.14f))
            }

            // Police siren red/blue screen edge flash when wanted
            if (engine.wantedStars > 0) {
                val flash = sin(engine.worldTime * 10f)
                val edgeColor = if (flash > 0f) Color(0x28FF3B47) else Color(0x282A7FFF)
                drawRect(color = edgeColor, style = Stroke(width = 24f))
            }

            // Character Switch sky-zoom white flash transition
            if (engine.switchFlashAlpha > 0.01f) {
                drawRect(color = Color.White.copy(alpha = engine.switchFlashAlpha * 0.8f))
            }
        }
    }
}
