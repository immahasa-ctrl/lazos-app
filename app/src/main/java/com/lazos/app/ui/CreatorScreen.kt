@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.lazos.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.lazos.app.AppViewModel
import com.lazos.app.Screen
import com.lazos.core.Accessory
import com.lazos.core.Appearance
import com.lazos.core.Character
import com.lazos.core.Emotion
import com.lazos.core.HairStyle
import com.lazos.core.VoiceSettings

private val skinTones = listOf(0xFFFFE0C7, 0xFFF5D0B5, 0xFFE0AC8A, 0xFFC68E6A, 0xFF9C6644, 0xFF6B4226)
private val hairColors = listOf(0xFF111111, 0xFF3B2A20, 0xFF8B4A2B, 0xFFD9A441, 0xFFE8E0D0, 0xFFE85D8E, 0xFF5C6BC0, 0xFF26A69A)
private val eyeColors = listOf(0xFF3E2723, 0xFF5B3A29, 0xFF3E7D4F, 0xFF2F5D7C, 0xFF607D8B, 0xFF8E24AA)
private val outfitColors = listOf(0xFF7C4DFF, 0xFFFF8FAB, 0xFFE53935, 0xFF00897B, 0xFF283593, 0xFFFFB300, 0xFF212121, 0xFFFFFFFF)
private val backgrounds = listOf(0xFFFFE0EC, 0xFFFFE6D5, 0xFFDDE3FF, 0xFFFFF1C9, 0xFFDFF5E1, 0xFFEDE7F6)

private val personalityIdeas = listOf(
    "Dulce y tímido/a, pero muy divertido/a cuando coge confianza.",
    "Seguro/a de sí mismo/a, bromista y un poco presumido/a, con buen corazón.",
    "Misterioso/a y reservado/a; habla poco pero dice cosas profundas.",
    "Alegre, aventurero/a y espontáneo/a; siempre propone planes.",
    "Intelectual, irónico/a y protector/a con quien quiere.",
)

/** Creador de personajes personalizados: apariencia, personalidad, historia y voz. */
@Composable
fun CreatorScreen(vm: AppViewModel, editing: Character?) {
    var name by remember { mutableStateOf(editing?.name ?: "") }
    var age by remember { mutableStateOf(editing?.age?.toString() ?: "25") }
    var gender by remember { mutableStateOf(editing?.gender ?: "mujer") }
    var tagline by remember { mutableStateOf(editing?.tagline ?: "") }
    var personality by remember { mutableStateOf(editing?.personality ?: "") }
    var backstory by remember { mutableStateOf(editing?.backstory ?: "") }
    var scenario by remember { mutableStateOf(editing?.scenario ?: "") }
    var greeting by remember { mutableStateOf(editing?.greeting ?: "") }
    var style by remember { mutableStateOf(editing?.speakingStyle ?: "") }
    var likes by remember { mutableStateOf(editing?.likes?.joinToString(", ") ?: "") }
    var dislikes by remember { mutableStateOf(editing?.dislikes?.joinToString(", ") ?: "") }
    var look by remember { mutableStateOf(editing?.appearance ?: Appearance()) }
    var voice by remember { mutableStateOf(editing?.voice ?: VoiceSettings()) }
    var romance by remember { mutableStateOf(editing?.romanceEnabled ?: true) }
    var preview by remember { mutableStateOf(Emotion.ALEGRE) }
    var errors by remember { mutableStateOf(emptyList<String>()) }
    var photoPath by remember { mutableStateOf(editing?.photoPath) }
    var askConsent by remember { mutableStateOf(false) }
    var consent by remember { mutableStateOf(false) }
    val ui by vm.state.collectAsState()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.createFromPhoto(uri)
    }

    // Cuando la IA termina de analizar la foto, rellena la ficha.
    LaunchedEffect(ui.photoDraft) {
        val d = ui.photoDraft ?: return@LaunchedEffect
        if (d.name.isNotBlank()) name = d.name
        age = d.age.toString()
        if (d.gender.isNotBlank()) gender = d.gender
        if (d.tagline.isNotBlank()) tagline = d.tagline
        if (d.personality.isNotBlank()) personality = d.personality
        if (d.backstory.isNotBlank()) backstory = d.backstory
        if (d.scenario.isNotBlank()) scenario = d.scenario
        if (d.greeting.isNotBlank()) greeting = d.greeting
        if (d.speakingStyle.isNotBlank()) style = d.speakingStyle
        if (d.likes.isNotEmpty()) likes = d.likes.joinToString(", ")
        if (d.dislikes.isNotEmpty()) dislikes = d.dislikes.joinToString(", ")
        look = d.appearance
        voice = voice.copy(pitch = d.voice.pitch)
        photoPath = d.photoPath
        vm.consumePhotoDraft()
    }

    fun build() = Character(
        id = editing?.id ?: java.util.UUID.randomUUID().toString(),
        name = name.trim(),
        age = age.toIntOrNull() ?: 0,
        gender = gender.trim(),
        tagline = tagline.trim(),
        personality = personality.trim(),
        backstory = backstory.trim().ifBlank { "Prefiere que lo/la vayas descubriendo poco a poco." },
        scenario = scenario.trim().ifBlank { "Os conocéis por casualidad en una cafetería del centro." },
        greeting = greeting.trim().ifBlank { "¡Hola! Me llamo ${name.trim()}. ¿Y tú?" },
        speakingStyle = style.trim(),
        likes = likes.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        dislikes = dislikes.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        appearance = look,
        voice = voice,
        romanceEnabled = romance,
        photoPath = photoPath,
        tags = editing?.tags ?: emptyList(),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editing == null) "Crear personaje" else "Editar personaje") },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás") } },
                actions = {
                    IconButton(onClick = {
                        look = Appearance(
                            skinColor = skinTones.random(), hairColor = hairColors.random(), eyeColor = eyeColors.random(),
                            outfitColor = outfitColors.random(), backgroundColor = backgrounds.random(),
                            hairStyle = HairStyle.entries.random(), accessory = Accessory.entries.random(),
                        )
                        if (personality.isBlank()) personality = personalityIdeas.random()
                    }) { Icon(Icons.Filled.Casino, "Aleatorio") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            // Tarjeta grande de imagen: toca para añadir una foto (la IA crea el personaje a partir de ella).
            val openPicker: () -> Unit = { if (consent) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else askConsent = true }
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.width(220.dp).aspectRatio(0.72f).clip(RoundedCornerShape(26.dp))
                        .border(1.5.dp, Brush.verticalGradient(listOf(Color(0xFFE8C77A), Rosa)), RoundedCornerShape(26.dp))
                        .clickable(enabled = !ui.photoBusy) { openPicker() },
                    contentAlignment = Alignment.Center,
                ) {
                    CharacterPortrait(build().copy(name = name.ifBlank { "?" }), preview, Modifier.fillMaxSize())
                    if (photoPath == null || ui.photoBusy) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (ui.photoBusy) {
                                CircularProgressIndicator(color = Color.White)
                                Spacer(Modifier.height(10.dp))
                                Text("Creando personaje…", color = Color.White)
                            } else {
                                Icon(Icons.Filled.AddPhotoAlternate, null, tint = Color.White, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("Añadir foto", color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text("La IA creará el personaje", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            ui.photoError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (photoPath != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Se usará la foto como imagen del personaje.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { photoPath = null }) { Text("Usar avatar dibujado") }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Emotion.entries.forEach { e ->
                    FilterChip(preview == e, { preview = e }, { Text(e.name.lowercase().replaceFirstChar { it.uppercase() }) })
                }
            }

            Section("Apariencia")
            Label("Piel"); ColorRow(skinTones, look.skinColor) { look = look.copy(skinColor = it) }
            Label("Pelo"); ColorRow(hairColors, look.hairColor) { look = look.copy(hairColor = it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HairStyle.entries.forEach { h -> FilterChip(look.hairStyle == h, { look = look.copy(hairStyle = h) }, { Text(h.name.lowercase()) }) }
            }
            Label("Ojos"); ColorRow(eyeColors, look.eyeColor) { look = look.copy(eyeColor = it) }
            Label("Ropa"); ColorRow(outfitColors, look.outfitColor) { look = look.copy(outfitColor = it) }
            Label("Fondo"); ColorRow(backgrounds, look.backgroundColor) { look = look.copy(backgroundColor = it) }
            Label("Accesorio")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Accessory.entries.forEach { a -> FilterChip(look.accessory == a, { look = look.copy(accessory = a) }, { Text(a.name.lowercase()) }) }
            }

            Section("Identidad")
            OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nombre *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    age, { age = it.filter(Char::isDigit).take(3) }, label = { Text("Edad (18+) *") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                )
            }
            Label("Género")
            val genders = listOf("Sin especificar" to "", "♂ Masculino" to "hombre", "♀ Femenino" to "mujer", "⚧ No binario" to "no binario")
            var customGender by remember { mutableStateOf(gender.isNotBlank() && genders.none { it.second == gender }) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                genders.forEach { (label, value) ->
                    FilterChip(!customGender && gender == value, { customGender = false; gender = value }, { Text(label) })
                }
                FilterChip(customGender, { customGender = true }, { Text("Personalizado") })
            }
            if (customGender) {
                OutlinedTextField(gender, { gender = it.take(30) }, label = { Text("Escribe el género") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(tagline, { tagline = it.take(120) }, label = { Text("Descripción corta") }, modifier = Modifier.fillMaxWidth())

            Section("Personalidad e historia")
            OutlinedTextField(personality, { personality = it.take(600) }, label = { Text("Personalidad *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(backstory, { backstory = it.take(4000) }, label = { Text("Trasfondo (${backstory.length}/4000)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(scenario, { scenario = it.take(600) }, label = { Text("Cómo os conocéis (escenario)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(greeting, { greeting = it.take(400) }, label = { Text("Primer mensaje") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(style, { style = it.take(200) }, label = { Text("Forma de hablar") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(likes, { likes = it.take(300) }, label = { Text("Le gusta (separado por comas)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(dislikes, { dislikes = it.take(300) }, label = { Text("No le gusta (separado por comas)") }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text("Permitir romance (solo con perfil adulto)", Modifier.weight(1f))
                Switch(romance, { romance = it })
            }

            Section("Voz")
            Label("Tono: ${"%.2f".format(voice.pitch)}")
            Slider(voice.pitch, { voice = voice.copy(pitch = it) }, valueRange = 0.5f..1.8f)
            Label("Velocidad: ${"%.2f".format(voice.rate)}")
            Slider(voice.rate, { voice = voice.copy(rate = it) }, valueRange = 0.6f..1.6f)
            val voices = remember { vm.voice.spanishVoices() }
            if (voices.isNotEmpty()) {
                Label("Voz del móvil")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(voice.voiceName == null, { voice = voice.copy(voiceName = null) }, { Text("Por defecto") })
                    voices.take(12).forEachIndexed { i, v ->
                        FilterChip(voice.voiceName == v, { voice = voice.copy(voiceName = v) }, { Text("Voz ${i + 1}") })
                    }
                }
            }
            val aiVoices = ui.settings.elevenVoices
            val aiOn = ui.settings.voiceEngine == com.lazos.app.data.VoiceEngine.ELEVENLABS && aiVoices.isNotEmpty()
            if (aiOn) {
                Label("⭐ Voz de IA")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(voice.aiVoiceId == null, { voice = voice.copy(aiVoiceId = null) }, { Text("Automática") })
                    aiVoices.forEach { v ->
                        FilterChip(voice.aiVoiceId == v.id, { voice = voice.copy(aiVoiceId = v.id) }, { Text(v.name) })
                    }
                }
            }
            OutlinedButton(onClick = {
                val test = if (aiOn && voice.aiVoiceId == null) {
                    vm.voiceFor(Character(id = editing?.id ?: name, name = name.ifBlank { "x" }, age = 18, gender = gender, tagline = "", personality = "", backstory = "", scenario = "", greeting = "", voice = voice))
                } else voice
                vm.voice.speak(greeting.ifBlank { "Hola, así sonará mi voz." }, test)
            }) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Spacer(Modifier.size(6.dp)); Text("Probar voz")
            }

            if (askConsent) {
                AlertDialog(
                    onDismissRequest = { askConsent = false },
                    title = { Text("Antes de usar una foto") },
                    text = {
                        Column {
                            Text("La IA creará un personaje ficticio inspirado en la foto. Solo usa fotos tuyas, de alguien que te haya dado permiso, o imágenes creadas por ti o por IA.")
                            Spacer(Modifier.height(6.dp))
                            Text("No se permiten fotos de menores ni de personas famosas. La foto se guarda solo en tu móvil.", style = MaterialTheme.typography.bodySmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(consent, { consent = it })
                                Text("Confirmo que tengo permiso para usar la foto")
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(enabled = consent, onClick = {
                            askConsent = false
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text("Elegir foto") }
                    },
                    dismissButton = { TextButton({ askConsent = false }) { Text("Cancelar") } },
                )
            }

            errors.forEach { Text("• $it", color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    val c = build()
                    errors = vm.saveCharacter(c)
                    if (errors.isEmpty()) vm.navigate(Screen.Perfil(c.id))
                }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Guardar") }
                Button(
                    onClick = {
                        val c = build()
                        errors = vm.saveCharacter(c)
                        if (errors.isEmpty()) vm.navigate(Screen.Chat(c.id))
                    },
                    modifier = Modifier.weight(2f).height(52.dp),
                ) { Text("✦ CREAR ✦", fontWeight = FontWeight.Bold, letterSpacing = 3.sp) }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(20.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
private fun ColorRow(colors: List<Long>, selected: Long, onPick: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEach { c ->
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                    .border(if (c == selected) 3.dp else 1.dp, if (c == selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                    .clickable { onPick(c) },
            )
        }
    }
}
