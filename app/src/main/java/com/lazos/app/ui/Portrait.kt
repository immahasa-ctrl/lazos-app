package com.lazos.app.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.lazos.core.Character
import com.lazos.core.Emotion
import java.io.File

/**
 * Imagen del personaje: su foto si la tiene, o el avatar dibujado si no.
 * En la videollamada, la foto "respira" y brilla mientras el personaje habla.
 */
@Composable
fun CharacterPortrait(
    c: Character,
    emotion: Emotion,
    modifier: Modifier = Modifier,
    mouthOpen: Float = 0f,
    animated: Boolean = true,
    speaking: Boolean = false,
) {
    val bitmap = remember(c.photoPath) {
        c.photoPath?.let { path ->
            runCatching {
                if (File(path).exists()) BitmapFactory.decodeFile(path)?.asImageBitmap() else null
            }.getOrNull()
        }
    }
    if (bitmap == null) {
        Avatar(c.appearance, emotion, modifier, mouthOpen = mouthOpen, animated = animated)
        return
    }
    val t = rememberInfiniteTransition(label = "foto")
    val breath by t.animateFloat(
        1f, if (animated) 1.04f else 1f,
        infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Reverse), label = "zoom",
    )
    val glow by t.animateFloat(
        0.3f, 1f, infiniteRepeatable(tween(350), RepeatMode.Reverse), label = "glow",
    )
    Box(
        modifier.then(
            if (speaking) Modifier.border(6.dp, Color(0xFFFF8FB8).copy(alpha = glow)) else Modifier
        )
    ) {
        Image(
            bitmap, contentDescription = c.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().graphicsLayer {
                val extra = if (speaking) mouthOpen * 0.01f else 0f
                scaleX = breath + extra; scaleY = breath + extra
            },
        )
    }
}
