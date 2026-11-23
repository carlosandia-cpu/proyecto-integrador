package pe.tecsup.smartia.ui.compose

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import pe.tecsup.smartia.R
import pe.tecsup.smartia.ui.navigation.StudentTab
import java.util.UUID

private fun JSONObject.s(k: String) = if (isNull(k)) "" else optString(k)
private fun Any.rows(): List<JSONObject> = (this as JSONArray).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
private val levels = listOf("BASICO" to "Básico", "INTERMEDIO" to "Intermedio", "AVANZADO" to "Avanzado")
private fun levelName(key: String) = levels.firstOrNull { it.first == key }?.second ?: key
private data class Review(val question: JSONObject, val chosen: Int, val result: JSONObject) {
    val correct get() = jsonCorrect(result)
    val answer get() = question.getJSONArray("opciones").getString(chosen)
}
private data class Photo(val encoded: String, val preview: android.graphics.Bitmap)

@Composable
private fun KPanel(tinted: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    SmartPanel(tinted, content)
}

@Composable
internal fun KairosScreen(name: String, studentId: Long, request: (String, String, JSONObject?) -> Any,
                          navigate: (StudentTab) -> Unit, home: () -> Unit,
                          startPractice: Boolean = false, initialTopicId: Long? = null) {
    // Toda consulta usa el cliente autenticado capturado por MainActivity. No se envían IDs de otros usuarios.
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var page by remember { mutableStateOf("list") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var conversations by remember { mutableStateOf(emptyList<JSONObject>()) }
    var messages by remember { mutableStateOf(emptyList<JSONObject>()) }
    val sentPreviews = remember { mutableStateMapOf<Pair<Long, Long>, android.graphics.Bitmap>() }
    var chatId by remember { mutableStateOf(0L) }
    var draft by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Photo?>(null) }
    var consent by remember { mutableStateOf(false) }
    var requestId by remember { mutableStateOf<String?>(null) }
    var deleteId by remember { mutableStateOf<Long?>(null) }
    var fromPractice by remember { mutableStateOf(false) }
    var topics by remember { mutableStateOf(emptyList<JSONObject>()) }
    var history by remember { mutableStateOf(emptyList<JSONObject>()) }
    var diagnosis by remember { mutableStateOf(emptyList<JSONObject>()) }
    var area by remember { mutableStateOf("MAT") }
    var topic by remember { mutableStateOf<Long?>(null) }
    var level by remember { mutableStateOf("INTERMEDIO") }
    var count by remember { mutableIntStateOf(5) }
    var expanded by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<JSONObject?>(null) }
    var question by remember { mutableStateOf<JSONObject?>(null) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var review by remember { mutableStateOf<Review?>(null) }
    var reviews by remember { mutableStateOf(emptyList<Review>()) }
    var finishDialog by remember { mutableStateOf(false) }
    suspend fun api(path: String, method: String = "GET", data: JSONObject? = null): Any =
        withContext(Dispatchers.IO) { request(path, method, data) }
    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true; error = ""
        scope.launch {
            try { block() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.localizedMessage ?: "No se pudo completar la solicitud." }
            finally { busy = false }
        }
    }
    fun refreshChats() = run { conversations = api("/api/kairos/conversaciones").rows() }
    suspend fun loadSetup() {
        topics = api("/api/kairos-ia/temas").rows()
        history = api("/api/kairos-ia/historial").rows()
        try {
            if (studentId > 0) diagnosis = ((api("/api/estudiantes/$studentId/diagnostico") as JSONObject).optJSONArray("temas") ?: JSONArray()).rows()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { diagnosis = emptyList() }
    }
    fun setup() {
        page = "setup"; error = ""
        run { loadSetup() }
    }
    fun newChat(prompt: String = "", practice: Boolean = false) {
        chatId = 0; messages = emptyList(); draft = prompt.take(2000); photo = null; consent = false; requestId = null
        fromPractice = practice; error = ""; page = "chat"
    }
    fun back() {
        if (busy) return
        error = ""
        when (page) {
            "chat" -> {
                photo = null; consent = false; draft = ""; requestId = null
                if (fromPractice) { fromPractice = false; page = "question" } else { page = "list"; refreshChats() }
            }
            "question" -> finishDialog = true
            "finish" -> setup()
            "setup" -> { page = "list"; refreshChats() }
            else -> home()
        }
    }
    BackHandler { back() }
    LaunchedEffect(Unit) {
        if (startPractice) {
            page = "setup"
            run {
                loadSetup()
                topics.firstOrNull { initialTopicId != null && it.optLong("idTema") == initialTopicId }?.let { initial ->
                    area = initial.s("area"); topic = initial.optLong("idTema"); level = "BASICO"
                }
            }
        } else refreshChats()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && page == "chat") run {
            photo = withContext(Dispatchers.IO) {
                val resolver = context.contentResolver
                require(resolver.getType(uri) in listOf("image/png", "image/jpeg")) { "Selecciona una imagen PNG o JPEG." }
                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val out = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192)
                    while (true) { val n = input.read(buffer); if (n < 0) break; require(out.size() + n <= 2_000_000) { "Máximo 2 MB por imagen." }; out.write(buffer, 0, n) }
                    out.toByteArray()
                } ?: kotlin.error("No se pudo leer la imagen.")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Imagen inválida." }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 640) sample *= 2
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: kotlin.error("Imagen inválida.")
                Photo(Base64.encodeToString(bytes, Base64.NO_WRAP), bitmap)
            }
            consent = false; requestId = null
        }
    }
    fun send() {
        if (busy || (draft.isBlank() && photo == null) || (photo != null && !consent)) return
        val prompt = draft.trim().ifBlank { "Revisa mi procedimiento" }
        val id = requestId ?: UUID.randomUUID().toString().also { requestId = it }
        val attachment = photo
        run {
            if (chatId == 0L) chatId = (api("/api/kairos/conversaciones", "POST") as JSONObject).getLong("idConversacion")
            val payload = JSONObject().put("pregunta", prompt).put("solicitudId", id)
            if (attachment != null) payload.put("imagen", attachment.encoded).put("autorizoImagen", true)
            api("/api/kairos/conversaciones/$chatId/preguntar", "POST", payload)
            // Mantiene el identificador de reintento si falla el envío o la lectura del historial.
            val refreshed = api("/api/kairos/conversaciones/$chatId/mensajes").rows()
            if (attachment != null) {
                // El servidor guarda texto, no imágenes. La miniatura permanece en memoria de esta pantalla.
                val sent = refreshed.lastOrNull { it.s("rol") == "usuario" && it.s("texto") == prompt }
                sent?.optLong("idMensaje")?.takeIf { it > 0 }?.let { messageId ->
                    if (sentPreviews.size >= 12) sentPreviews.keys.firstOrNull()?.let { sentPreviews.remove(it) }
                    sentPreviews[chatId to messageId] = attachment.preview
                }
            }
            messages = refreshed
            draft = ""; photo = null; consent = false; requestId = null
        }
    }
    fun finishPractice() { finishDialog = false; page = "finish"; error = "" }
    val total = session?.optInt("total") ?: 0
    val hits = reviews.count { it.correct }
    val listState = rememberLazyListState()
    LaunchedEffect(page, messages.size) { if (page == "chat" && messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex) }
    Scaffold(contentWindowInsets = WindowInsets(0,0,0,0), bottomBar = {
        if (page == "list" || page == "setup") StudentBar(StudentTab.KAIROS) { tab -> if (!busy && tab != StudentTab.KAIROS) navigate(tab) }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SmartBack(if (page == "list") "‹ Inicio" else if (fromPractice && page == "chat") "‹ Práctica" else "‹ Volver", ::back, !busy)
                Text(if (page == "chat") "Tutor KAIROS" else "KAIROS IA", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (page == "list") TextButton(onClick = ::refreshChats, enabled = !busy) { Text("Actualizar") }
            }
            if (busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(if (page == "setup") "Consultando o generando ejercicios…" else if (page == "chat") "KAIROS está trabajando…" else "Cargando…", style = MaterialTheme.typography.bodySmall) }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 6.dp))
            when (page) {
                "list" -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                    item { KPanel(true) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Image(painterResource(R.drawable.kairos_avatar), "KAIROS", Modifier.size(64.dp))
                            Column { Text("Hola, $name", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text("¿Qué aprendemos hoy?") }
                        }
                        Text("Tutoría y refuerzo personalizados. Conversaciones privadas.")
                        Button(onClick = { newChat() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("+ Nueva conversación") }
                        OutlinedButton(onClick = ::setup, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Práctica interactiva") }
                    } }
                    item { Text("Mis conversaciones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    if (conversations.isEmpty() && !busy) item { Text("Todavía no hay conversaciones guardadas.") }
                    items(conversations) { c -> KPanel {
                        Text(c.s("titulo").ifBlank { "Conversación" }, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(enabled = !busy, onClick = { run { val id = c.getLong("idConversacion"); val rows = api("/api/kairos/conversaciones/$id/mensajes").rows(); newChat(); chatId = id; messages = rows } }) { Text("Abrir") }
                            TextButton(enabled = !busy, onClick = { deleteId = c.getLong("idConversacion") }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                        }
                    } }
                }
                "chat" -> {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                        if (messages.isEmpty()) item { KPanel { Text("¿Con qué tema empezamos?", fontWeight = FontWeight.Bold); Text("Pregunta por un ejercicio o por tus resultados de SmartIA.")
                            listOf("¿Qué tema debería reforzar?", "Resume mis cuatro historiales académicos.").forEach { example -> TextButton(enabled = !busy, onClick = { draft = example; requestId = null }) { Text(example) } }
                        } }
                        items(messages) { msg ->
                            val user = msg.s("rol") == "usuario"
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (user) Alignment.End else Alignment.Start) {
                                Surface(shape = RoundedCornerShape(14.dp), color = if (user) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth(if (user) .84f else .98f)) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { if (!user) ModuleIcon("KAIROS", Modifier.size(18.dp)); Text(if (user) "Tú" else "KAIROS", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                                        if (user) {
                                            sentPreviews[chatId to msg.optLong("idMensaje")]?.let { picture -> SmartSupportImage(picture, "Imagen enviada a KAIROS") }
                                            Text(msg.s("texto"))
                                        } else Text(academicText(msg.s("texto")), style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                    photo?.let { p ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Image(p.preview.asImageBitmap(), "Imagen adjunta", Modifier.size(64.dp), contentScale = ContentScale.Fit)
                            TextButton(enabled = !busy, onClick = { photo = null; consent = false; requestId = null }) { Text("Quitar imagen") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = consent, onCheckedChange = { consent = it }, enabled = !busy); Text("Autorizo enviar esta imagen a Gemini.", style = MaterialTheme.typography.bodySmall) }
                    }
                    OutlinedTextField(draft, { draft = it.take(2000); requestId = null }, enabled = !busy, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Escribe tu pregunta…") }, shape = MaterialTheme.shapes.medium, minLines = 1, maxLines = 4)
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = !busy, onClick = { picker.launch(arrayOf("image/png", "image/jpeg")) }) { Text("Adjuntar imagen") }
                        Button(onClick = ::send, enabled = !busy && (draft.isNotBlank() || photo != null) && (photo == null || consent)) { Text(if (requestId != null) "Reintentar" else "Enviar") }
                    }
                }
                "setup" -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                    item { KPanel(true) { Text("Práctica con KAIROS", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text("Ejercicios nuevos generados por Gemini. No afectan notas ni ranking.") } }
                    item { KPanel {
                        val weak = diagnosis.filter { d -> d.optInt("totalPreguntas") > 0 && topics.any { t -> t.optLong("idTema") == d.optLong("idTema") } }.minByOrNull { it.optDouble("porcentajeAciertos", 100.0) }
                        val suggestion = topics.firstOrNull { it.optLong("idTema") == weak?.optLong("idTema") }
                        if (suggestion != null) {
                            Text("Sugerido según tu diagnóstico", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(suggestion.s("tema"))
                            TextButton(enabled = !busy, onClick = { area = suggestion.s("area"); topic = suggestion.optLong("idTema"); level = "BASICO" }) { Text("Practicar este tema") }
                            HorizontalDivider()
                        }
                        Text("1. Materia", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("MAT" to "Matemáticas", "LECT" to "Lectura").forEach { (key, label) -> FilterChip(selected = area == key, onClick = { area = key; topic = null; expanded = false }, enabled = !busy, label = { Text(label) }, modifier = Modifier.weight(1f)) }
                        }
                        Text("2. Tema", fontWeight = FontWeight.Bold)
                        val choices = topics.filter { it.s("area") == area }
                        Box {
                            OutlinedButton(onClick = { expanded = true }, enabled = !busy && choices.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text(choices.firstOrNull { it.optLong("idTema") == topic }?.s("tema") ?: "Selecciona tema ▾") }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                choices.forEach { t -> DropdownMenuItem(text = { Text(t.s("tema")) }, onClick = { topic = t.getLong("idTema"); expanded = false }) }
                            }
                        }
                        Text("3. Dificultad", fontWeight = FontWeight.Bold)
                        levels.forEach { (key, label) -> FilterChip(selected = level == key, onClick = { level = key }, enabled = !busy, label = { Text(label) }, modifier = Modifier.fillMaxWidth()) }
                        Text("4. Cantidad de preguntas", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(3,5,10).forEach { n -> FilterChip(selected = count == n, onClick = { count = n }, enabled = !busy, label = { Text("$n") }, modifier = Modifier.weight(1f)) } }
                        Button(onClick = { val id = topic ?: return@Button; run {
                            val result = api("/api/kairos-ia/generar", "POST", JSONObject().put("idTema", id).put("dificultad", level).put("cantidad", count)) as JSONObject
                            session = result; question = result.getJSONObject("pregunta"); reviews = emptyList(); selected = null; review = null; page = "question"
                        } }, enabled = !busy && topic != null, modifier = Modifier.fillMaxWidth()) { Text("Generar práctica con IA") }
                    } }
                    item { KPanel {
                        TextButton(onClick = { showHistory = !showHistory }) { Text("${if (showHistory) "▾" else "▸"} Historial de prácticas IA (${history.size})") }
                        TextButton(onClick = { run { loadSetup() } }, enabled = !busy) { Text("Actualizar historial") }
                        if (showHistory) {
                            if (history.isEmpty()) Text("Aún no hay respuestas confirmadas.")
                            history.forEach { h -> HorizontalDivider(); Text(h.s("tema"), fontWeight = FontWeight.Bold); Text("${levelName(h.s("dificultad"))} · ${h.s("fecha").take(10)}"); Text("${h.optInt("aciertos")}/${h.optInt("respondidas")} aciertos · ${h.optInt("respondidas")}/${h.optInt("total")} respondidas") }
                        }
                    } }
                    item { Text("Los ejercicios de IA pueden contener errores. No son evaluaciones oficiales.", style = MaterialTheme.typography.bodySmall) }
                }
                "question" -> question?.let { q ->
                    val r = review
                    val index = if (r == null) reviews.size + 1 else reviews.size
                    val options = q.getJSONArray("opciones")
                    key(index) { LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                        item { KPanel { Text("${session?.s("tema")} · ${levelName(level)}"); Text("Pregunta $index de $total", fontWeight = FontWeight.Bold); SmartProgress(reviews.size.toFloat() / total.coerceAtLeast(1)) } }
                        if (q.s("lectura").isNotBlank()) item { KPanel(true) { Text("Texto de lectura", fontWeight = FontWeight.Bold); Text(q.s("lectura")) } }
                        item { KPanel { Text(academicText(q.s("enunciado")), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) } }
                        items(options.length()) { i ->
                            val right = r?.result?.optInt("indiceCorrecto", -1) == i
                            val wrong = r != null && r.chosen == i && !right
                            val dark = MaterialTheme.colorScheme.surface.luminance() < .3f
                            val color = when { right -> if (dark) Color(0xFF204A37) else Color(0xFFDBF0E3); wrong -> MaterialTheme.colorScheme.errorContainer; selected == i -> MaterialTheme.colorScheme.primaryContainer; else -> MaterialTheme.colorScheme.surface }
                            val content = when { right -> if (dark) Color(0xFFD0F4DD) else Color(0xFF17482E); wrong -> MaterialTheme.colorScheme.onErrorContainer; else -> MaterialTheme.colorScheme.onSurface }
                            Surface(color = color, contentColor = content, shape = RoundedCornerShape(12.dp)) {
                                Row(Modifier.fillMaxWidth().selectable(selected == i, enabled = !busy && r == null, role = Role.RadioButton, onClick = { selected = i }).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = selected == i, onClick = null); Column(Modifier.weight(1f).padding(start = 8.dp)) { Text(readableMath("${'A'+i}. ${options.getString(i)}")); if (right || wrong) Text(if (right) "Correcta" else "Tu respuesta", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        if (r != null) item { KPanel(true) {
                            Text(if (r.correct) "¡Bien hecho!" else "Revisemos juntos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(readableMath("Respuesta correcta: ${r.result.s("solucion")}"), fontWeight = FontWeight.Bold); Text(academicText(r.result.s("explicacion")))
                            OutlinedButton(onClick = { newChat("Explícame paso a paso: ${q.s("enunciado")}\n${q.s("lectura")}\nMi respuesta: ${r.answer}. Respuesta sugerida: ${r.result.s("solucion")}", true) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Consultar al tutor") }
                        } }
                        item {
                            if (r == null) Button(onClick = { val choice = selected ?: return@Button; val sessionId = session?.s("id") ?: return@Button; run {
                                val result = api("/api/kairos-ia/responder", "POST", JSONObject().put("id", sessionId).put("indice", reviews.size).put("opcion", choice)) as JSONObject
                                val answered = Review(q, choice, result); review = answered; reviews = reviews + answered
                            } }, enabled = !busy && selected != null, modifier = Modifier.fillMaxWidth()) { Text("Confirmar respuesta") }
                            else Button(onClick = { val next = r.result.optJSONObject("siguiente"); if (next == null) finishPractice() else { question = next; review = null; selected = null } }, modifier = Modifier.fillMaxWidth()) { Text(if (r.result.optJSONObject("siguiente") == null) "Ver resultados" else "Siguiente pregunta") }
                            OutlinedButton(onClick = { finishDialog = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Terminar práctica") }
                        }
                    } }
                }
                "finish" -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                    item { KPanel { Text("Práctica finalizada", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SmartMetric("Aciertos", "$hits / ${reviews.size}", Modifier.weight(1f)); SmartMetric("Respondidas", "${reviews.size} / $total", Modifier.weight(1f)) }; SmartMetric("Precisión", "${if (reviews.isEmpty()) 0 else kotlin.math.floor(100.0 * hits / reviews.size + 0.5).toInt()}%"); Text("Solo se conservan respuestas confirmadas. No afecta notas ni concursos.") } }
                    items(reviews) { r -> var open by remember { mutableStateOf(false) }; KPanel { TextButton(onClick = { open = !open }) { Text("${if (r.correct) "Correcta" else "Por reforzar"} · ${r.question.s("enunciado")}") }; if (open) { if (r.question.s("lectura").isNotBlank()) Text(r.question.s("lectura")); Text(readableMath("Tu respuesta: ${r.answer}")); Text(readableMath("Correcta: ${r.result.s("solucion")}")); Text(academicText(r.result.s("explicacion"))) } } }
                    item { Button(onClick = ::setup, modifier = Modifier.fillMaxWidth()) { Text("Generar otra práctica") }; OutlinedButton(onClick = { page = "list"; refreshChats() }, modifier = Modifier.fillMaxWidth()) { Text("Volver al tutor") } }
                }
            }
        }
    }
    if (finishDialog) AlertDialog(onDismissRequest = { finishDialog = false }, title = { Text("¿Terminar práctica?") }, text = { Text("Las respuestas confirmadas se conservarán en tu historial privado.") }, confirmButton = { TextButton(onClick = ::finishPractice) { Text("Terminar") } }, dismissButton = { TextButton(onClick = { finishDialog = false }) { Text("Continuar") } })
    deleteId?.let { id -> AlertDialog(onDismissRequest = { deleteId = null }, title = { Text("¿Eliminar conversación?") }, text = { Text("Se eliminará del historial compartido con la web. Esta acción no se puede deshacer.") }, confirmButton = { TextButton(onClick = { deleteId = null; run { api("/api/kairos/conversaciones/$id", "DELETE"); conversations = conversations.filterNot { it.optLong("idConversacion") == id }; sentPreviews.keys.filter { it.first == id }.forEach { sentPreviews.remove(it) } } }) { Text("Eliminar") } }, dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Cancelar") } }) }
}

