package com.lazos.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lazos.app.AppViewModel
import com.lazos.app.UiState
import com.lazos.core.Character
import com.lazos.core.ConversationMode
import com.lazos.core.Role
import kotlinx.coroutines.delay

/**
 * Videollamada con IA: avatar animado a pantalla completa que escucha (reconocimiento de voz),
 * piensa (IA) y contesta hablando (texto a voz) con la boca sincronizada. Todo gratis y en el móvil.
 */
@Composable
fun CallScreen(vm: AppViewModel, state: UiState, c: Character) {
    val context = LocalContext.current
    val speaking by vm.voice.speaking.collectAsState()
    val mouth by vm.voice.mouth.collectAsState()
    val listening by vm.voice.listening.collectAsState()
    val partial by vm.voice.partial.collectAsState()
    var muted by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var active by remember { mutableStateOf(true) }
    var hasMic by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }

    // Bucle de conversación: escuchar → enviar → hablar → volver a escuchar.
    lateinit var listenLoop: () -> Unit
    listenLoop = {
        if (active && !muted && hasMic) {
            vm.voice.listen { text ->
                if (!active) return@listen
                if (text.isBlank()) {
                    listenLoop()
                } else {
                    vm.send(c.id, text, ConversationMode.LLAMADA) { if (active) listenLoop() }
                }
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        hasMic = ok
        if (ok) listenLoop()
    }

    LaunchedEffect(Unit) {
        delay(800) // "sonando…"
        val hello = listOf("¡Hola! Qué ilusión que me llames.", "¡Hey! Justo pensaba en ti.", "¡Hola! ¿Me oyes bien?").random()
        vm.voice.speak(hello, vm.voiceFor(c)) {
            if (hasMic) listenLoop() else permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    LaunchedEffect(Unit) {
        while (true) { delay(1000); seconds++ }
    }
    DisposableEffect(Unit) {
        onDispose {
            active = false
            vm.voice.stopListening()
            vm.voice.stopSpeaking()
        }
    }

    val lastLine = state.chat.lastOrNull { it.role == Role.PERSONAJE }?.text.orEmpty()
    val status = when {
        speaking -> "${c.name} está hablando…"
        state.thinking -> "${c.name} está pensando…"
        muted -> "Micrófono silenciado"
        listening -> if (partial.isNotBlank()) "«$partial»" else "Te escucho…"
        !hasMic -> "Activa el micrófono para hablar"
        else -> " "
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        CharacterPortrait(
            c, state.currentEmotion,
            Modifier.fillMaxSize(),
            mouthOpen = if (speaking) mouth else 0f,
            speaking = speaking,
        )
        val rel = state.relationships[c.id]
        if (rel != null && rel.level.ordinal >= com.lazos.core.AffinityLevel.CONFIDENTES.ordinal) {
            FloatingHearts(Modifier.fillMaxSize())
        }
        // Cabecera con nombre y duración.
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(c.name, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("%02d:%02d".format(seconds / 60, seconds % 60), color = Color.White.copy(alpha = 0.85f))
            }
        }
        // Subtítulos, estado y botones.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (lastLine.isNotBlank() && (speaking || state.thinking || listening)) {
                Text(
                    lastLine, color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(10.dp),
                )
                Spacer(Modifier.height(8.dp))
            }
            Text(
                status, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
            state.error?.let { Text(it, color = Color(0xFFFFCDD2)) }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                FilledIconButton(
                    onClick = {
                        muted = !muted
                        if (muted) vm.voice.stopListening() else if (!speaking && !state.thinking) listenLoop()
                    },
                    modifier = Modifier.size(64.dp), shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White.copy(alpha = 0.85f)),
                ) { Icon(if (muted) Icons.Filled.MicOff else Icons.Filled.Mic, "Micrófono", tint = Color.Black) }
                FilledIconButton(
                    onClick = { active = false; vm.finishCall(c.id) },
                    modifier = Modifier.size(64.dp), shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFE53935)),
                ) { Icon(Icons.Filled.CallEnd, "Colgar", tint = Color.White) }
            }
        }
    }
}

/** Recompensa de nivel «Confidentes»: corazones que suben por la pantalla durante la llamada. */
@Composable
private fun FloatingHearts(modifier: Modifier) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "corazones")
    val progress by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(6000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "p",
    )
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val w = maxWidth
        val h = maxHeight
        for (i in 0 until 7) {
            val phase = (progress + i / 7f) % 1f
            val x = w * ((i * 0.37f + 0.08f) % 0.9f)
            val y = h * (1f - phase)
            Text(
                if (i % 2 == 0) "💗" else "💕",
                modifier = Modifier.offset(x = x, y = y).graphicsLayer { alpha = (1f - phase) * 0.8f },
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }
}
