package com.lazos.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.StrokeCap
import com.lazos.core.Accessory
import com.lazos.core.Appearance
import com.lazos.core.Emotion
import com.lazos.core.HairStyle
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Avatar animado dibujado con código (sin imágenes ni servicios externos):
 * parpadea, respira, mueve la boca al hablar y cambia de expresión según la emoción.
 */
@Composable
fun Avatar(
    appearance: Appearance,
    emotion: Emotion,
    modifier: Modifier = Modifier,
    mouthOpen: Float = 0f,
    animated: Boolean = true,
) {
    var blink by remember { mutableFloatStateOf(1f) }
    if (animated) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(2200L + Random.nextLong(2500L))
                blink = 0.1f
                delay(120)
                blink = 1f
            }
        }
    }
    val transition = rememberInfiniteTransition(label = "respirar")
    val breath by transition.animateFloat(
        initialValue = 0f, targetValue = if (animated) 1f else 0f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val mouth by animateFloatAsState(mouthOpen, tween(90), label = "mouth")

    Canvas(modifier) {
        drawAvatar(appearance, emotion, blink, mouth, breath)
    }
}

private fun DrawScope.drawAvatar(a: Appearance, emotion: Emotion, blink: Float, mouth: Float, breath: Float) {
    val w = size.width
    val h = size.height
    val s = minOf(w, h)
    val cx = w / 2
    val skin = Color(a.skinColor)
    val hair = Color(a.hairColor)
    val outfit = Color(a.outfitColor)

    drawRect(Color(a.backgroundColor))

    val bob = breath * s * 0.008f
    translate(top = bob) {
        val faceCy = h * 0.42f
        val faceW = s * 0.36f
        val faceH = s * 0.44f

        // Pelo de atrás (melena larga / rizos).
        when (a.hairStyle) {
            HairStyle.LARGO -> drawRoundRect(
                hair, Offset(cx - faceW * 0.62f, faceCy - faceH * 0.5f), Size(faceW * 1.24f, faceH * 1.25f),
                CornerRadius(faceW * 0.5f),
            )
            HairStyle.RIZADO -> for (i in 0 until 9) {
                val angle = Math.toRadians(180.0 + i * 22.5)
                drawCircle(
                    hair, faceW * 0.2f,
                    Offset(cx + (faceW * 0.55f * Math.cos(angle)).toFloat(), faceCy - faceH * 0.05f + (faceH * 0.55f * Math.sin(angle)).toFloat()),
                )
            }
            HairStyle.COLETA -> drawCircle(hair, faceW * 0.22f, Offset(cx + faceW * 0.55f, faceCy - faceH * 0.35f))
            else -> Unit
        }

        // Cuerpo y cuello.
        drawRoundRect(
            outfit, Offset(cx - s * 0.33f, h * 0.74f), Size(s * 0.66f, h * 0.4f), CornerRadius(s * 0.18f),
        )
        drawRect(skin, Offset(cx - faceW * 0.16f, faceCy + faceH * 0.38f), Size(faceW * 0.32f, faceH * 0.3f))

        // Orejas y cara.
        drawOval(skin, Offset(cx - faceW * 0.58f, faceCy - faceH * 0.08f), Size(faceW * 0.2f, faceH * 0.2f))
        drawOval(skin, Offset(cx + faceW * 0.38f, faceCy - faceH * 0.08f), Size(faceW * 0.2f, faceH * 0.2f))
        drawOval(skin, Offset(cx - faceW / 2, faceCy - faceH / 2), Size(faceW, faceH))

        if (a.accessory == Accessory.PENDIENTES) {
            drawCircle(Color(0xFFFFD54F), s * 0.012f, Offset(cx - faceW * 0.48f, faceCy + faceH * 0.12f))
            drawCircle(Color(0xFFFFD54F), s * 0.012f, Offset(cx + faceW * 0.48f, faceCy + faceH * 0.12f))
        }

        // Rubor.
        val blushAlpha = when (emotion) {
            Emotion.ENAMORADA -> 0.55f
            Emotion.TIMIDA -> 0.45f
            Emotion.ALEGRE -> 0.2f
            else -> 0.08f
        }
        val blush = Color(0xFFFF6F91).copy(alpha = blushAlpha)
        drawOval(blush, Offset(cx - faceW * 0.38f, faceCy + faceH * 0.08f), Size(faceW * 0.2f, faceH * 0.08f))
        drawOval(blush, Offset(cx + faceW * 0.18f, faceCy + faceH * 0.08f), Size(faceW * 0.2f, faceH * 0.08f))

        // Ojos.
        val eyeY = faceCy - faceH * 0.02f
        val eyeDx = faceW * 0.2f
        val eyeR = faceW * 0.085f
        val eyeOpen = blink * when (emotion) {
            Emotion.SORPRENDIDA -> 1.25f
            Emotion.ALEGRE, Emotion.ENAMORADA -> 0.8f
            Emotion.TIMIDA -> 0.7f
            else -> 1f
        }
        for (dir in listOf(-1f, 1f)) {
            val ex = cx + dir * eyeDx
            if (emotion == Emotion.ENAMORADA && blink > 0.5f) {
                drawHeart(Offset(ex, eyeY), eyeR * 1.1f, Color(0xFFE91E63))
            } else {
                drawOval(Color.White, Offset(ex - eyeR, eyeY - eyeR * eyeOpen), Size(eyeR * 2, eyeR * 2 * eyeOpen))
                if (eyeOpen > 0.3f) {
                    drawCircle(Color(a.eyeColor), eyeR * 0.62f, Offset(ex, eyeY))
                    drawCircle(Color.Black, eyeR * 0.3f, Offset(ex, eyeY))
                    drawCircle(Color.White, eyeR * 0.14f, Offset(ex + eyeR * 0.2f, eyeY - eyeR * 0.22f))
                }
            }
            // Cejas según emoción.
            val tilt = when (emotion) {
                Emotion.ENFADADA -> 0.35f
                Emotion.TRISTE -> -0.35f
                Emotion.SORPRENDIDA -> 0f
                Emotion.PENSATIVA -> if (dir < 0) 0.2f else -0.1f
                else -> -0.08f
            }
            val browY = eyeY - eyeR * (if (emotion == Emotion.SORPRENDIDA) 2.3f else 1.8f)
            drawLine(
                hair,
                Offset(ex - eyeR * 1.1f, browY - dir * tilt * eyeR * -1f),
                Offset(ex + eyeR * 1.1f, browY + dir * tilt * eyeR * -1f),
                strokeWidth = s * 0.014f, cap = StrokeCap.Round,
            )
        }

        if (a.accessory == Accessory.GAFAS) {
            val stroke = Stroke(width = s * 0.01f)
            drawCircle(Color(0xFF333333), eyeR * 1.6f, Offset(cx - eyeDx, eyeY), style = stroke)
            drawCircle(Color(0xFF333333), eyeR * 1.6f, Offset(cx + eyeDx, eyeY), style = stroke)
            drawLine(Color(0xFF333333), Offset(cx - eyeDx + eyeR * 1.6f, eyeY), Offset(cx + eyeDx - eyeR * 1.6f, eyeY), s * 0.01f)
        }

        // Nariz.
        drawLine(
            skin.copy(red = skin.red * 0.85f, green = skin.green * 0.8f, blue = skin.blue * 0.8f),
            Offset(cx, faceCy + faceH * 0.05f), Offset(cx - faceW * 0.03f, faceCy + faceH * 0.13f),
            strokeWidth = s * 0.01f, cap = StrokeCap.Round,
        )

        // Boca: abierta al hablar, sonrisa o tristeza según la emoción.
        val mouthY = faceCy + faceH * 0.25f
        val mouthW = faceW * 0.24f
        val lip = Color(0xFFB23A48)
        if (mouth > 0.05f) {
            val mh = faceH * 0.03f + faceH * 0.1f * mouth
            drawOval(lip, Offset(cx - mouthW / 2, mouthY - mh / 2), Size(mouthW, mh))
            drawOval(Color(0xFFFF8A80), Offset(cx - mouthW * 0.25f, mouthY), Size(mouthW * 0.5f, mh * 0.4f))
        } else {
            val curve = when (emotion) {
                Emotion.ALEGRE, Emotion.ENAMORADA -> 0.6f
                Emotion.TIMIDA, Emotion.NEUTRAL -> 0.25f
                Emotion.TRISTE -> -0.4f
                Emotion.ENFADADA -> -0.2f
                Emotion.SORPRENDIDA -> 0f
                Emotion.PENSATIVA -> 0.05f
            }
            if (emotion == Emotion.SORPRENDIDA) {
                drawOval(lip, Offset(cx - mouthW * 0.18f, mouthY - faceH * 0.03f), Size(mouthW * 0.36f, faceH * 0.07f))
            } else {
                val path = Path().apply {
                    moveTo(cx - mouthW / 2, mouthY)
                    quadraticTo(cx, mouthY + faceH * 0.12f * curve, cx + mouthW / 2, mouthY)
                }
                drawPath(path, lip, style = Stroke(width = s * 0.014f, cap = StrokeCap.Round))
            }
        }

        // Pelo de delante (flequillo / peinado).
        val fringe = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(cx - faceW / 2, faceCy - faceH / 2, cx + faceW / 2, faceCy + faceH / 2))
        }
        clipPath(fringe) {
            when (a.hairStyle) {
                HairStyle.RAPADO -> drawRect(hair.copy(alpha = 0.55f), Offset(cx - faceW, faceCy - faceH), Size(faceW * 2, faceH * 0.58f))
                else -> {
                    drawRect(hair, Offset(cx - faceW, faceCy - faceH), Size(faceW * 2, faceH * 0.62f))
                    drawOval(skin, Offset(cx - faceW * 0.32f, faceCy - faceH * 0.3f), Size(faceW * 0.9f, faceH * 0.4f))
                }
            }
        }
        if (a.hairStyle != HairStyle.RAPADO) {
            drawArc(
                hair, 180f, 180f, true,
                Offset(cx - faceW * 0.54f, faceCy - faceH * 0.58f), Size(faceW * 1.08f, faceH * 0.5f),
            )
        }

        when (a.accessory) {
            Accessory.FLOR -> {
                val c = Offset(cx + faceW * 0.38f, faceCy - faceH * 0.36f)
                for (i in 0 until 5) {
                    val ang = Math.toRadians(i * 72.0)
                    drawCircle(Color(0xFFFF80AB), s * 0.025f, Offset(c.x + (s * 0.025f * Math.cos(ang)).toFloat(), c.y + (s * 0.025f * Math.sin(ang)).toFloat()))
                }
                drawCircle(Color(0xFFFFEB3B), s * 0.016f, c)
            }
            Accessory.GORRO -> {
                drawArc(outfit.copy(alpha = 0.9f), 180f, 180f, true, Offset(cx - faceW * 0.58f, faceCy - faceH * 0.72f), Size(faceW * 1.16f, faceH * 0.6f))
                drawRoundRect(outfit, Offset(cx - faceW * 0.6f, faceCy - faceH * 0.46f), Size(faceW * 1.2f, faceH * 0.09f), CornerRadius(s * 0.02f))
            }
            else -> Unit
        }
    }
}

private fun DrawScope.drawHeart(center: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y + r * 0.9f)
        cubicTo(center.x - r * 1.6f, center.y - r * 0.2f, center.x - r * 0.6f, center.y - r * 1.3f, center.x, center.y - r * 0.4f)
        cubicTo(center.x + r * 0.6f, center.y - r * 1.3f, center.x + r * 1.6f, center.y - r * 0.2f, center.x, center.y + r * 0.9f)
        close()
    }
    drawPath(path, color)
}
