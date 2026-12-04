# 💞 Lazos — historias interactivas con personajes IA (Android)

App Android **100 % gratuita** (sin gemas, monedas, suscripciones ni anuncios) para vivir historias
con personajes IA: chat, niveles de afinidad ("niveles de amor"), voz, videollamadas con avatar
animado y creador de personajes.

## Funciones

| Función | Cómo funciona | Coste |
|---|---|---|
| **Personajes IA** | 4 personajes originales (Aitana, Leo, Nora e Izan) + los que tú crees | Gratis |
| **Niveles de afinidad** | 7 niveles: Desconocidos → Conocidos → Amigos → Confidentes → Flechazo → Enamorados → Almas gemelas. La IA puntúa cada mensaje (−10 a +8) y el personaje recuerda datos importantes sobre ti | Gratis |
| **Voz IA** | Motor de texto a voz del propio móvil; cada personaje tiene su tono, velocidad y voz | Gratis, sin internet |
| **Dictado por voz** | Reconocimiento de voz de Android (botón 🎤 en el chat) | Gratis |
| **Videollamada IA** | Avatar animado a pantalla completa que parpadea, cambia de expresión y mueve la boca al hablar; te escucha y contesta en bucle. Se desbloquea en el nivel «Conocidos» | Gratis |
| **Creador de personajes** | Apariencia (piel, pelo, peinado, ojos, ropa, fondo, accesorio), personalidad, historia, escenario, primer mensaje, gustos, voz y botón 🎲 aleatorio | Gratis |

## Motores de IA (se eligen en Ajustes)

1. **IA gratis sin clave** (por defecto): conversaciones de verdad nada más instalar, sin registrarse, con el servicio
   comunitario gratuito Pollinations (aprox. 1 mensaje cada 30 s; la app espera sola). No analiza fotos.
2. **Sin conexión**: respuestas básicas por reglas, sin internet.
3. **IA gratuita con clave** (más rápida y con fotos), usando un plan gratuito con tu propia clave gratuita:
   - **Google Gemini**: clave gratis en aistudio.google.com («Get API key»). Modelo por defecto `gemini-2.5-flash` (editable).
   - **Groq**: clave gratis en console.groq.com. Modelo `llama-3.3-70b-versatile`.
   - **Ollama** en tu ordenador: totalmente gratis y privado (`ollama pull llama3.2`, y pon la IP de tu PC).
4. **Claude** (opcional, de pago por uso con tu clave de Anthropic): la mejor calidad. Usa el SDK oficial
   `anthropic-java` con salida estructurada y el modelo `claude-opus-5-5` (editable).

Los planes gratuitos tienen límites de uso diarios del proveedor; la app no cobra nada.

## Seguridad y edad

- Al empezar se pide nombre y año de nacimiento. Menores de 13 no pueden usar la app.
- **Romance solo para mayores de 18**: si eres menor, todos los personajes son solo amigos (la afinidad se
  queda en «Confidentes» como máximo y el prompt prohíbe el romance).
- Todos los personajes deben tener 18 años o más; el creador bloquea descripciones no permitidas.
- El contenido es siempre apto: romance tierno, sin contenido sexual explícito. Si se mencionan crisis o
  autolesiones, el personaje sale del juego y recomienda ayuda (112).
- Todo se guarda solo en el móvil (archivos privados de la app). No hay cuentas ni servidores propios.

## Estructura

```
core/   Lógica en Kotlin puro (probada con pruebas unitarias): modelos, afinidad, seguridad,
        prompts y motores de IA (sin conexión, compatibles con OpenAI, Claude)
app/    App Android con Jetpack Compose: pantallas, avatar animado, voz y videollamada
```

## Cómo compilar

**Opción A — Android Studio:** abre la carpeta `Lazos`, espera a que sincronice Gradle y pulsa ▶ con el móvil
conectado (o un emulador). Requiere Android 8.0 o superior.

**Opción B — GitHub (sin instalar nada):** sube el proyecto a un repositorio de GitHub; el flujo
`.github/workflows/apk.yml` compila el APK automáticamente. Descárgalo en la pestaña *Actions* → última
ejecución → *Artifacts* → `Lazos-apk`, cópialo al móvil e instálalo (permite «orígenes desconocidos»).

Pruebas de la lógica: `./gradlew :core:test`.

## Ideas siguientes

- Voces neuronales gratuitas en el dispositivo (p. ej. Piper/Sherpa-ONNX) para voces más naturales.
- Modelo de IA dentro del propio móvil (sin internet) con MediaPipe LLM / Gemma.
- Imágenes de escenas e historias con capítulos y decisiones.
