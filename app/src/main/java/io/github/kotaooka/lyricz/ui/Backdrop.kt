package io.github.kotaooka.lyricz.ui

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import io.github.kotaooka.lyricz.ui.theme.LocalGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Backdrop(artwork: Bitmap?, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    Box(modifier.fillMaxSize().background(glass.ground)) {
        Crossfade(targetState = artwork, animationSpec = tween(600), label = "backdrop") { art ->
            if (art != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = 1.3f, scaleY = 1.3f)
                            .blur(70.dp)
                            .alpha(glass.backdropAlpha),
                    )
                } else {
                    val tint = paletteColor(art)
                    Box(Modifier.fillMaxSize().background(tint.copy(alpha = glass.backdropAlpha * 0.6f)))
                }
            }
        }
        Box(Modifier.fillMaxSize().background(glass.veil))
    }
}

@Composable
private fun paletteColor(art: Bitmap): Color {
    val color = produceState(initialValue = Color.Transparent, art) {
        value = withContext(Dispatchers.Default) {
            val palette = Palette.from(art).maximumColorCount(8).generate()
            Color(palette.getDominantColor(0))
        }
    }
    return color.value
}
