@file:OptIn(ExperimentalLayoutApi::class)

package com.lazos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lazos.app.AppViewModel
import com.lazos.app.Screen
import com.lazos.app.UiState
import com.lazos.core.AffinityEngine
import com.lazos.core.AffinityLevel
import com.lazos.core.Achievements
import com.lazos.core.Character
import com.lazos.core.Emotion
import com.lazos.core.Relationship
import com.lazos.core.Rewards

/** Ficha del personaje: imagen grande, biografía, nivel, recuerdos, logros y recompensas. */
@Composable
fun ProfileScreen(vm: AppViewModel, state: UiState, c: Character) {
    val rel = state.relationships[c.id] ?: Relationship(c.id)
    val callUnlocked = rel.level.ordinal >= AffinityEngine.CALL_UNLOCK_LEVEL.ordinal

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // Cabecera con imagen.
            Box(Modifier.fillMaxWidth().height(420.dp)) {
                CharacterPortrait(c, Emotion.ALEGRE, Modifier.fillMaxSize())
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0.5f to Color.Transparent, 1f to MaterialTheme.colorScheme.background)
                    )
                )
                Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Text("${c.name}, ${c.age}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text(c.tagline, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Column(Modifier.padding(horizontal = 16.dp)) {
                if (c.tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { c.tags.forEach { Tag(it) } }
                    Spacer(Modifier.height(12.dp))
                }

                // Acciones.
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { vm.navigate(Screen.Chat(c.id)) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Rosa),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, null); Spacer(Modifier.width(6.dp))
                        Text(if (rel.messagesExchanged == 0) "Empezar historia" else "Continuar")
                    }
                    OutlinedButton(onClick = { vm.navigate(Screen.Llamada(c.id)) }, enabled = callUnlocked, modifier = Modifier.weight(1f)) {
                        Icon(if (callUnlocked) Icons.Filled.Videocam else Icons.Filled.Lock, null); Spacer(Modifier.width(6.dp))
                        Text("Videollamada")
                    }
                }
                Spacer(Modifier.height(16.dp))

                // Relación.
                SectionCard("Vuestra relación") {
                    AffinityBar(rel)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        Stat("💬", rel.messagesExchanged, "mensajes")
                        Stat("📹", rel.callsMade, "llamadas")
                        Stat("🎁", rel.giftsGiven, "regalos")
                        Stat("💗", rel.points, "puntos")
                    }
                }

                SectionCard("Sobre ${c.name}") {
                    Text(c.personality, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(c.backstory, style = MaterialTheme.typography.bodySmall)
                    if (c.likes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Le encanta", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { c.likes.forEach { Tag("❤️ $it") } }
                    }
                    if (c.dislikes.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("No soporta", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { c.dislikes.forEach { Tag("✖ $it") } }
                    }
                }

                SectionCard("Lo que recuerda de ti 🧠") {
                    if (rel.memories.isEmpty()) {
                        Text("Aún no sabe mucho de ti. ¡Cuéntale cosas!", style = MaterialTheme.typography.bodySmall)
                    } else {
                        rel.memories.reversed().forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    }
                }

                SectionCard("Recompensas por nivel") {
                    AffinityLevel.entries.forEach { lvl ->
                        val unlocked = rel.level.ordinal >= lvl.ordinal
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                            Text(if (unlocked) lvl.emoji else "🔒", modifier = Modifier.width(28.dp))
                            Column {
                                Text(
                                    "${lvl.title} · ${lvl.minPoints} pts", fontWeight = FontWeight.SemiBold,
                                    color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                )
                                Text(
                                    Rewards.forLevel(lvl).joinToString("  ·  "), style = MaterialTheme.typography.bodySmall,
                                    color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }

                SectionCard("Logros") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Achievements.of(rel).forEach { a ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (a.unlocked) Rosa.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    "${if (a.unlocked) a.emoji else "🔒"} ${a.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    color = if (a.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(24.dp))
            }
        }
        FilledIconButton(
            onClick = { vm.back() },
            modifier = Modifier.statusBarsPadding().padding(12.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Black.copy(alpha = 0.35f)),
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás", tint = Color.White) }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun Stat(emoji: String, value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji)
        Text(value.toString(), fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun Tag(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.clip(CircleShape).background(Lila.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
