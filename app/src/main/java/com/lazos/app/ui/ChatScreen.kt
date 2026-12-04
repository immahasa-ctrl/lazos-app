@file:OptIn(ExperimentalMaterial3Api::class)

package com.lazos.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lazos.app.AppViewModel
import com.lazos.app.Screen
import com.lazos.app.UiState
import com.lazos.core.AffinityEngine
import com.lazos.core.Character
import com.lazos.core.ConversationMode
import com.lazos.core.Role

@Composable
fun ChatScreen(vm: AppViewModel, state: UiState, c: Character) {
    val rel = state.relationships[c.id] ?: com.lazos.core.Relationship(c.id)
    var input by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val listening by vm.voice.listening.collectAsState()
    val callUnlocked = rel.level.ordinal >= AffinityEngine.CALL_UNLOCK_LEVEL.ordinal

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.voice.listen { text -> if (text.isNotBlank()) input = text }
    }

    LaunchedEffect(state.chat.size, state.thinking) {
        if (state.chat.isNotEmpty()) listState.animateScrollToItem(state.chat.size - 1 + if (state.thinking) 1 else 0)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás") } },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CharacterPortrait(c, state.currentEmotion, Modifier.size(40.dp).clip(CircleShape), animated = false)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(c.name, fontWeight = FontWeight.Bold)
                            Text("${rel.level.emoji} ${rel.level.title} · ${rel.points} pts", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { vm.navigate(Screen.Llamada(c.id)) }, enabled = callUnlocked) {
                        Icon(Icons.Filled.Videocam, "Videollamada")
                    }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Más") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text("Reiniciar historia") }, { menu = false; confirmReset = true })
                        if (!c.isPreset) {
                            DropdownMenuItem({ Text("Editar personaje") }, { menu = false; vm.navigate(Screen.Creador(c.id)) }, leadingIcon = { Icon(Icons.Filled.Edit, null) })
                            DropdownMenuItem({ Text("Borrar personaje") }, { menu = false; confirmDelete = true })
                        }
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            AffinityBar(rel, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            if (!callUnlocked) {
                Text(
                    "📹 La videollamada se desbloquea al llegar a «${AffinityEngine.CALL_UNLOCK_LEVEL.title}».",
                    style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), state = listState,
                contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(state.chat) { _, m ->
                    val mine = m.role == Role.USUARIO
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.widthIn(max = 300.dp),
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(m.text, color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer)
                                if (!mine) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (m.affinityDelta != 0) {
                                            Text(
                                                if (m.affinityDelta > 0) "💗 +${m.affinityDelta}" else "💔 ${m.affinityDelta}",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        IconButton(onClick = { vm.speakMessage(c.id, m) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, "Escuchar", Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (state.thinking) {
                    item { Text("${c.name} está escribiendo…", fontStyle = FontStyle.Italic, style = MaterialTheme.typography.bodySmall) }
                }
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
            }
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(8.dp).navigationBarsPadding(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        vm.voice.listen { text -> if (text.isNotBlank()) input = text }
                    } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }) { Icon(Icons.Filled.Mic, "Dictar", tint = if (listening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                OutlinedTextField(
                    input, { input = it.take(1000) }, Modifier.weight(1f),
                    placeholder = { Text(if (listening) "Te escucho…" else "Escribe a ${c.name}…") },
                    maxLines = 4, shape = RoundedCornerShape(24.dp),
                )
                IconButton(onClick = {
                    vm.send(c.id, input, ConversationMode.CHAT)
                    input = ""
                }, enabled = input.isNotBlank() && !state.thinking) { Icon(Icons.AutoMirrored.Filled.Send, "Enviar") }
            }
        }
    }

    state.levelUp?.let { lvl ->
        AlertDialog(
            onDismissRequest = { vm.dismissLevelUp() },
            title = { Text("${lvl.emoji} ¡Nuevo nivel!") },
            text = {
                Column {
                    Text("Tu relación con ${c.name} ha subido a «${lvl.title}».")
                    if (lvl == AffinityEngine.CALL_UNLOCK_LEVEL) Text("📹 ¡Ya podéis hacer videollamadas!")
                }
            },
            confirmButton = { TextButton({ vm.dismissLevelUp() }) { Text("¡Genial!") } },
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("¿Reiniciar la historia?") },
            text = { Text("Se borrarán los mensajes y la afinidad con ${c.name}.") },
            confirmButton = { TextButton({ confirmReset = false; vm.resetStory(c.id) }) { Text("Reiniciar") } },
            dismissButton = { TextButton({ confirmReset = false }) { Text("Cancelar") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar a ${c.name}?") },
            text = { Text("Se borrará el personaje y toda su historia.") },
            confirmButton = { TextButton({ confirmDelete = false; vm.deleteCharacter(c.id) }) { Text("Borrar") } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}
