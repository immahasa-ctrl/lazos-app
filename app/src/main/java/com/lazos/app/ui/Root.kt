@file:OptIn(ExperimentalMaterial3Api::class)

package com.lazos.app.ui

import androidx.activity.compose.BackHandler
import android.text.format.DateUtils
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.ui.graphics.Brush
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

val Rosa = Color(0xFFE85D8E)
val Lila = Color(0xFF8E6CEF)

@Composable
fun LazosTheme(content: @Composable () -> Unit) {
    // Tema oscuro elegante (morado muy oscuro, rosa y detalles dorados).
    val colors = darkColorScheme(
        primary = Color(0xFFFF6FA3), onPrimary = Color.White,
        secondary = Color(0xFFE8C77A), onSecondary = Color(0xFF1A1208),
        secondaryContainer = Color(0xFF3A2A3F), onSecondaryContainer = Color(0xFFF5E9F2),
        background = Color(0xFF130F18), onBackground = Color(0xFFF3ECF4),
        surface = Color(0xFF1C1622), onSurface = Color(0xFFF3ECF4),
        surfaceVariant = Color(0xFF2A2230), onSurfaceVariant = Color(0xFFCFC2D4),
        outline = Color(0xFF6E6075),
    )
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
        Screen.Chats -> ChatsScreen(vm, state.characters, state.relationships)
        is Screen.Perfil -> vm.character(s.characterId)?.let { ProfileScreen(vm, state, it) }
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
fun LazosBottomBar(vm: AppViewModel, current: Screen) {
    NavigationBar {
        NavigationBarItem(current == Screen.Inicio, { vm.navigate(Screen.Inicio) }, { Icon(Icons.Filled.Explore, null) }, label = { Text("Descubrir") })
        NavigationBarItem(current == Screen.Chats, { vm.navigate(Screen.Chats) }, { Icon(Icons.Filled.ChatBubble, null) }, label = { Text("Chats") })
        NavigationBarItem(false, { vm.navigate(Screen.Creador()) }, { Icon(Icons.Filled.AddCircle, null) }, label = { Text("Crear") })
        NavigationBarItem(current == Screen.Ajustes, { vm.navigate(Screen.Ajustes) }, { Icon(Icons.Filled.Person, null) }, label = { Text("Perfil") })
    }
}

@Composable
private fun HomeScreen(vm: AppViewModel, characters: List<Character>, rels: Map<String, Relationship>) {
    var filter by remember { mutableStateOf("Todos") }
    val categories = remember(characters) {
        listOf("Todos", "Mis personajes") + characters.flatMap { it.tags }.distinct().sorted()
    }
    val shown = when (filter) {
        "Todos" -> characters
        "Mis personajes" -> characters.filter { !it.isPreset }
        else -> characters.filter { filter in it.tags }
    }
    Scaffold(
        topBar = {
            TopAppBar(title = {
                Text(
                    "💞 Lazos", fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.headlineSmall.copy(brush = Brush.horizontalGradient(listOf(Rosa, Lila))),
                )
            })
        },
        bottomBar = { LazosBottomBar(vm, Screen.Inicio) },
    ) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding() + 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text("¿Con quién vivirás tu próxima historia?", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { cat -> FilterChip(filter == cat, { filter = cat }, { Text(cat) }) }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                CreateBanner { vm.navigate(Screen.Creador()) }
            }
            if (shown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Aún no hay personajes aquí. ¡Crea el tuyo, también desde una foto!")
                }
            }
            gridItems(shown, key = { it.id }) { c ->
                CharacterCard(c, rels[c.id] ?: Relationship(c.id)) { vm.navigate(Screen.Perfil(c.id)) }
            }
        }
    }
}

@Composable
private fun CreateBanner(onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(Rosa, Lila))).clickable(onClick = onClick).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Crea tu propio personaje", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Desde cero o a partir de una foto 📷", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Filled.AddCircle, null, tint = Color.White, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun CharacterCard(c: Character, rel: Relationship, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
    ) {
        CharacterPortrait(c, Emotion.ALEGRE, Modifier.fillMaxSize(), animated = false)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))
            )
        )
        Text(
            "${rel.level.emoji} ${rel.level.title}",
            color = Color.White, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.4f)).padding(horizontal = 8.dp, vertical = 3.dp),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text("${c.name}, ${c.age}", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(c.tagline, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 2)
            if (c.tags.isNotEmpty()) {
                Text(c.tags.take(2).joinToString(" · "), color = Color(0xFFFFB3CF), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

// ---------------- Chats ----------------

@Composable
private fun ChatsScreen(vm: AppViewModel, characters: List<Character>, rels: Map<String, Relationship>) {
    val active = characters.filter { (rels[it.id]?.messagesExchanged ?: 0) > 0 }
        .sortedByDescending { rels[it.id]?.lastInteraction ?: 0L }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Chats", fontWeight = FontWeight.Bold) }) },
        bottomBar = { LazosBottomBar(vm, Screen.Chats) },
    ) { pad ->
        LazyColumn(contentPadding = pad) {
            if (active.isEmpty()) {
                item { Text("Todavía no has hablado con nadie. ¡Ve a Descubrir y empieza una historia!", Modifier.padding(16.dp)) }
            }
            items(active, key = { it.id }) { c ->
                val rel = rels[c.id] ?: Relationship(c.id)
                val last = remember(rel.lastInteraction) { vm.lastMessage(c.id) }
                Row(
                    Modifier.fillMaxWidth().clickable { vm.navigate(Screen.Chat(c.id)) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CharacterPortrait(c, last?.emotion ?: Emotion.NEUTRAL, Modifier.size(56.dp).clip(CircleShape), animated = false)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(
                                DateUtils.getRelativeTimeSpanString(rel.lastInteraction).toString(),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(last?.text.orEmpty(), maxLines = 1, style = MaterialTheme.typography.bodySmall)
                        Text("${rel.level.emoji} ${rel.level.title}", style = MaterialTheme.typography.labelSmall, color = Rosa)
                    }
                }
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
    val ui by vm.state.collectAsState()
    val keyTesting = ui.keyTesting
    val keyResult = ui.keyResult
    var confirmReset by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Perfil y ajustes", fontWeight = FontWeight.Bold) })
        },
        bottomBar = { LazosBottomBar(vm, Screen.Ajustes) },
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
            Text("Claude da la mejor calidad (de pago por uso con tu clave). Las otras opciones son gratis.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(s.engine == EngineType.CLAUDE, { vm.updateSettings { it.copy(engine = EngineType.CLAUDE) } }, { Text("⭐ Claude") })
                FilterChip(s.engine == EngineType.GRATUITA, { vm.updateSettings { it.copy(engine = EngineType.GRATUITA) } }, { Text("IA gratuita") })
                FilterChip(s.engine == EngineType.SIN_CONEXION, { vm.updateSettings { it.copy(engine = EngineType.SIN_CONEXION) } }, { Text("Sin conexión") })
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
                        "La IA de más calidad para personajes e historias. Se paga por uso con tu propia clave; la app no cobra nada.\n" +
                            "Cómo conseguir la clave:\n" +
                            "1. Entra en platform.claude.com y crea una cuenta.\n" +
                            "2. En «Billing» (Facturación) añade saldo, por ejemplo 5 $.\n" +
                            "3. En «API Keys» pulsa «Create Key» y copia la clave (empieza por «sk-ant-…»).\n" +
                            "4. Pégala aquí abajo y pulsa «Probar clave».",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        s.claudeApiKey, { v -> vm.updateSettings { it.copy(claudeApiKey = v.trim()) } },
                        label = { Text("Clave de API de Claude") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { vm.testClaudeKey() }, enabled = s.claudeApiKey.isNotBlank() && !keyTesting) {
                            Text(if (keyTesting) "Probando…" else "Probar clave")
                        }
                        keyResult?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Modelo (coste aproximado por mensaje)", style = MaterialTheme.typography.labelLarge)
                    listOf(
                        Triple("claude-opus-5-5", "Opus 5.5 · la mejor calidad", "≈ 2 céntimos"),
                        Triple("claude-sonnet-5-5", "Sonnet 5.5 · muy buena y más barata", "≈ 1 céntimo"),
                        Triple("claude-haiku-5-5", "Haiku 5.5 · rápida y baratísima", "< 0,1 céntimos"),
                    ).forEach { (id, title, cost) ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { vm.updateSettings { it.copy(claudeModel = id) } }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.RadioButton(s.claudeModel == id, { vm.updateSettings { it.copy(claudeModel = id) } })
                            Column(Modifier.weight(1f)) {
                                Text(title)
                                Text(cost, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                    Text(
                        "Con 5 $ de saldo tienes unos 250 mensajes con Opus, 500 con Sonnet o miles con Haiku. Las fotos cuestan algo más.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Leer las respuestas en voz alta", Modifier.weight(1f))
                Switch(s.autoSpeak, { v -> vm.updateSettings { it.copy(autoSpeak = v) } })
            }
            Spacer(Modifier.height(12.dp))
            Text("Voz de los personajes", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(s.voiceEngine == com.lazos.app.data.VoiceEngine.MOVIL, { vm.updateSettings { it.copy(voiceEngine = com.lazos.app.data.VoiceEngine.MOVIL) } }, { Text("Voz del móvil (gratis)") })
                FilterChip(s.voiceEngine == com.lazos.app.data.VoiceEngine.ELEVENLABS, { vm.updateSettings { it.copy(voiceEngine = com.lazos.app.data.VoiceEngine.ELEVENLABS) } }, { Text("⭐ Voces IA") })
            }
            Spacer(Modifier.height(6.dp))
            if (s.voiceEngine == com.lazos.app.data.VoiceEngine.MOVIL) {
                Text("La voz usa el motor de voz gratuito de tu móvil. Puedes instalar más voces en Ajustes de Android › Texto a voz.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(
                    "Voces de IA muy realistas de ElevenLabs. Se paga por uso con tu propia clave; la app no cobra nada.\n" +
                        "Cómo conseguir la clave:\n" +
                        "1. Entra en elevenlabs.io y crea una cuenta.\n" +
                        "2. Pulsa en tu perfil › «API Keys» › «Create API Key».\n" +
                        "3. Copia la clave (empieza por «sk_…»), pégala aquí y pulsa «Probar clave».\n" +
                        "Si algo falla, la app usa la voz del móvil automáticamente.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    s.elevenKey, { v -> vm.updateSettings { it.copy(elevenKey = v.trim()) } },
                    label = { Text("Clave de ElevenLabs") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { vm.testElevenKey() }, enabled = s.elevenKey.isNotBlank() && !keyTesting) {
                        Text(if (keyTesting) "Probando…" else "Probar clave")
                    }
                    ui.voiceKeyResult?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                if (s.elevenVoices.isEmpty()) {
                    Text("Pulsa «Probar clave» para cargar tus voces.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                } else {
                    Text("${s.elevenVoices.size} voces listas. Cada personaje recibe una voz automáticamente; puedes cambiarla en el creador.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                }
                Spacer(Modifier.height(6.dp))
                Text("Calidad (coste aproximado)", style = MaterialTheme.typography.labelLarge)
                listOf(
                    Triple("eleven_flash_v2_5", "Rápida · ideal para videollamadas", "≈ 0,5 céntimos por respuesta"),
                    Triple("eleven_multilingual_v2", "La más natural", "≈ 1 céntimo por respuesta"),
                ).forEach { (id, title, cost) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { vm.updateSettings { it.copy(elevenModel = id) } }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(s.elevenModel == id, { vm.updateSettings { it.copy(elevenModel = id) } })
                        Column(Modifier.weight(1f)) {
                            Text(title)
                            Text(cost, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
                val cloudError by vm.voice.cloudError.collectAsState()
                cloudError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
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
