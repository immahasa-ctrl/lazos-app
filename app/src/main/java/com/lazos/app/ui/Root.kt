@file:OptIn(ExperimentalMaterial3Api::class)

package com.lazos.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lazos.app.AppViewModel
import com.lazos.app.Screen
import com.lazos.app.data.EngineType
import com.lazos.app.data.Settings
import com.lazos.core.AffinityEngine
import com.lazos.core.Character
import com.lazos.core.Emotion
import com.lazos.core.FreeProvider
import com.lazos.core.Relationship
import com.lazos.core.Safety
import java.util.Calendar

private val Rosa = Color(0xFFE85D8E)
private val Lila = Color(0xFF8E6CEF)

@Composable
fun LazosTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFFFF8FB8), secondary = Color(0xFFB9A3FF))
    } else {
        lightColorScheme(primary = Rosa, secondary = Lila, background = Color(0xFFFFF7FA), surface = Color(0xFFFFF7FA))
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun LazosRoot(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsState()

    if (!state.settings.onboarded) {
        Onboarding(onDone = { name, year -> vm.updateSettings { it.copy(userName = name, birthYear = year) } })
        return
    }

    BackHandler(enabled = state.screen != Screen.Inicio) { vm.back() }

    when (val s = state.screen) {
        Screen.Inicio -> HomeScreen(vm, state.characters, state.relationships)
        Screen.Ajustes -> SettingsScreen(vm, state.settings)
        is Screen.Creador -> CreatorScreen(vm, s.editId?.let { vm.character(it) })
        is Screen.Chat -> vm.character(s.characterId)?.let { ChatScreen(vm, state, it) }
        is Screen.Llamada -> vm.character(s.characterId)?.let { CallScreen(vm, state, it) }
    }
}

// ---------------- Bienvenida y verificación de edad ----------------

@Composable
private fun Onboarding(onDone: (String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("💞 Lazos", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("Historias interactivas con personajes IA. Totalmente gratis: sin gemas, sin monedas y sin pagos.")
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(name, { name = it.take(30) }, label = { Text("¿Cómo te llamas?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            year, { year = it.filter(Char::isDigit).take(4) }, label = { Text("Año de nacimiento") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Lo pedimos para proteger a menores: el modo romántico solo está disponible para mayores de 18 años. " +
                "Tus datos se guardan solo en este móvil.",
            style = MaterialTheme.typography.bodySmall,
        )
        error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(20.dp))
        Button(onClick = {
            val y = year.toIntOrNull()
            val age = if (y == null) -1 else currentYear - y
            error = when {
                name.isBlank() -> "Escribe tu nombre."
                y == null || y < 1900 || y > currentYear -> "Año no válido."
                age < Safety.MIN_APP_AGE -> "Lazos es para mayores de ${Safety.MIN_APP_AGE} años."
                else -> null
            }
            if (error == null) onDone(name.trim(), y!!)
        }, modifier = Modifier.fillMaxWidth()) { Text("Empezar") }
    }
}

// ---------------- Inicio ----------------

@Composable
private fun HomeScreen(vm: AppViewModel, characters: List<Character>, rels: Map<String, Relationship>) {
    var filter by remember { mutableStateOf("Todos") }
    val categories = remember(characters) {
        listOf("Todos", "Mis personajes") + characters.flatMap { it.tags }.distinct().sorted()
    }
    val shown = when (filter) {
        "Todos" -> characters.sortedByDescending { rels[it.id]?.lastInteraction ?: 0L }
        "Mis personajes" -> characters.filter { !it.isPreset }
        else -> characters.filter { filter in it.tags }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("💞 Lazos", fontWeight = FontWeight.Bold) },
                actions = { IconButton(onClick = { vm.navigate(Screen.Ajustes) }) { Icon(Icons.Filled.Settings, "Ajustes") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { vm.navigate(Screen.Creador()) },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Crear personaje") },
            )
        },
    ) { pad ->
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 8.dp, bottom = 96.dp)) {
            item {
                Text("Elige con quién quieres vivir tu historia", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat -> FilterChip(filter == cat, { filter = cat }, { Text(cat) }) }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (shown.isEmpty()) {
                item { Text("Aún no hay personajes aquí. ¡Crea el tuyo con el botón de abajo, también desde una foto!") }
            }
            items(shown, key = { it.id }) { c ->
                CharacterCard(c, rels[c.id] ?: Relationship(c.id)) { vm.navigate(Screen.Chat(c.id)) }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun CharacterCard(c: Character, rel: Relationship, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CharacterPortrait(c, Emotion.ALEGRE, Modifier.size(84.dp).clip(CircleShape), animated = false)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${c.name}, ${c.age}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(c.tagline, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                Spacer(Modifier.height(6.dp))
                AffinityBar(rel)
            }
        }
    }
}

@Composable
fun AffinityBar(rel: Relationship, modifier: Modifier = Modifier) {
    val level = rel.level
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${level.emoji} ${level.title}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(level.next?.let { "→ ${it.title}" } ?: "Máximo", style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { AffinityEngine.progressInLevel(rel.points) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = Rosa,
            trackColor = Rosa.copy(alpha = 0.18f),
        )
    }
}

// ---------------- Ajustes ----------------

@Composable
private fun SettingsScreen(vm: AppViewModel, s: Settings) {
    var confirmReset by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState())) {
            OutlinedTextField(s.userName, { v -> vm.updateSettings { it.copy(userName = v.take(30)) } }, label = { Text("Tu nombre") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            Text(
                if (s.userAge >= Safety.ADULT_AGE) "Modo romántico: disponible (mayor de edad)."
                else "Modo romántico desactivado: los personajes serán solo amigos.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(20.dp))
            Text("Motor de IA", style = MaterialTheme.typography.titleMedium)
            Text("Todas las opciones gratuitas funcionan sin pagar nada.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(s.engine == EngineType.SIN_CONEXION, { vm.updateSettings { it.copy(engine = EngineType.SIN_CONEXION) } }, { Text("Sin conexión") })
                FilterChip(s.engine == EngineType.GRATUITA, { vm.updateSettings { it.copy(engine = EngineType.GRATUITA) } }, { Text("IA gratuita") })
                FilterChip(s.engine == EngineType.CLAUDE, { vm.updateSettings { it.copy(engine = EngineType.CLAUDE) } }, { Text("Claude") })
            }
            Spacer(Modifier.height(12.dp))
            when (s.engine) {
                EngineType.SIN_CONEXION -> Text(
                    "Respuestas básicas sin internet. Ideal para probar la app. Para conversaciones de verdad, elige «IA gratuita».",
                    style = MaterialTheme.typography.bodyMedium,
                )
                EngineType.GRATUITA -> {
                    FreeProvider.entries.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                s.freeProvider == p,
                                { vm.updateSettings { it.copy(freeProvider = p, freeBaseUrl = p.baseUrl, freeModel = p.defaultModel) } },
                                { Text(p.title) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(s.freeProvider.help, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    if (s.freeProvider.needsKey) {
                        OutlinedTextField(
                            s.freeApiKey, { v -> vm.updateSettings { it.copy(freeApiKey = v.trim()) } },
                            label = { Text("Clave gratuita") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(s.freeBaseUrl, { v -> vm.updateSettings { it.copy(freeBaseUrl = v.trim()) } }, label = { Text("Dirección del servidor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(s.freeModel, { v -> vm.updateSettings { it.copy(freeModel = v.trim()) } }, label = { Text("Modelo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                EngineType.CLAUDE -> {
                    Text(
                        "Opcional y de pago por uso: necesitas tu propia clave de la consola de Anthropic (platform.claude.com). " +
                            "Da las conversaciones de más calidad.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        s.claudeApiKey, { v -> vm.updateSettings { it.copy(claudeApiKey = v.trim()) } },
                        label = { Text("Clave de API de Claude") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(s.claudeModel, { v -> vm.updateSettings { it.copy(claudeModel = v.trim()) } }, label = { Text("Modelo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Leer las respuestas en voz alta", Modifier.weight(1f))
                Switch(s.autoSpeak, { v -> vm.updateSettings { it.copy(autoSpeak = v) } })
            }
            Text("La voz usa el motor de voz gratuito de tu móvil. Puedes instalar más voces en Ajustes de Android › Texto a voz.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = { confirmReset = true }) { Text("Cambiar perfil (nombre y edad)") }
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("¿Cambiar perfil?") },
            text = { Text("Volverás a la pantalla de bienvenida. Tus historias se conservan.") },
            confirmButton = { TextButton({ confirmReset = false; vm.updateSettings { it.copy(birthYear = 0) } }) { Text("Sí") } },
            dismissButton = { TextButton({ confirmReset = false }) { Text("No") } },
        )
    }
}

@Composable
fun BoxCenter(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier, contentAlignment = Alignment.Center) { content() }
}
