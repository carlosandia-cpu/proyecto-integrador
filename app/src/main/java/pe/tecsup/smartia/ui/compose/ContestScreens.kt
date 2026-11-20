package pe.tecsup.smartia.ui.compose

import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.str(k: String) = if (isNull(k)) "" else optString(k)
private fun JSONArray.entriesJson() = (0 until length()).map { getJSONObject(it) }
private fun JSONObject.arr(k: String) = optJSONArray(k)?.entriesJson().orEmpty()
private fun clock(n: Int) = "%02d:%02d".format(n / 60, n % 60)
private val levels = listOf("Todas", "Básico", "Intermedio", "Avanzado")
private data class ContestEntry(val item: JSONObject, val state: JSONObject?, val error: String = "")

@Composable private fun ContestCard(content: @Composable ColumnScope.() -> Unit) {
    SmartPanel(content = content)
}

/** El catálogo guarda el contexto compartido en descripcion; las preguntas pueden traer su propio fragmento. */
@Composable private fun ContestReadingContext(contest: JSONObject?, enunciado: String = "") {
    val description = contest?.str("contenidoLectura")?.trim().orEmpty().ifBlank { contest?.str("descripcion")?.trim().orEmpty() }
    val area = contest?.str("area").orEmpty()
    val isReading = area.contains("lectura", ignoreCase = true) ||
        area.contains("lectora", ignoreCase = true)
    if (isReading && description.isNotBlank() && !enunciado.contains(description, ignoreCase = true)) {
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Contexto del concurso", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable private fun ContestPicture(id: Long, fetch: (String) -> ByteArray) {
    var picture by remember(id) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failure by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (id > 0) try {
            picture = withContext(Dispatchers.IO) {
                val bytes = fetch("/api/practicas-imagenes/concurso/$id")
                if (bytes.isEmpty()) null else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            failure = !e.message.orEmpty().contains("HTTP 404")
        }
    }
    picture?.let { SmartSupportImage(it, "Imagen de apoyo") }
    if (failure) Text("No se pudo cargar la imagen de apoyo.", color = MaterialTheme.colorScheme.error)
}

@Composable internal fun StudentContestFlow(studentId: Long, lifecycle: Lifecycle, api: (String, String, JSONObject?) -> Any, fetch: (String) -> ByteArray, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    val mutex = remember { Mutex() }
    var phase by remember { mutableStateOf("catalog") }
    var catalog by remember { mutableStateOf(emptyList<ContestEntry>()) }
    var filter by remember { mutableIntStateOf(0) }
    var contest by remember { mutableStateOf<JSONObject?>(null) }
    var pendingStart by remember { mutableStateOf<JSONObject?>(null) }
    var leaveDialog by remember { mutableStateOf(false) }
    var attempt by remember { mutableLongStateOf(0L) }
    var number by remember { mutableIntStateOf(0) }
    var questions by remember { mutableStateOf(emptyList<JSONObject>()) }
    var control by remember { mutableStateOf<JSONObject?>(null) }
    var result by remember { mutableStateOf<JSONObject?>(null) }
    var ranking by remember { mutableStateOf(emptyList<JSONObject>()) }
    var review by remember { mutableStateOf<List<JSONObject>?>(null) }
    var selected by remember { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var resumeVersion by remember { mutableIntStateOf(0) }
    var pausedQuestion by remember { mutableLongStateOf(0L) }
    var errorText by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var marked by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var now by remember { mutableLongStateOf(marked) }
    suspend fun req(path: String, method: String = "GET", data: JSONObject? = null): Any = withContext(Dispatchers.IO) { api(path, method, data) }
    fun action(block: suspend () -> Unit) {
        if (busy) return
        busy = true; errorText = ""
        scope.launch {
            try { mutex.withLock { block() } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { errorText = e.localizedMessage ?: "No se pudo sincronizar con el servidor." }
            finally { busy = false }
        }
    }
    suspend fun loadCatalog() {
        val items = (req("/api/concursos") as JSONArray).entriesJson()
        val metadata = try { (req("/api/concursos-web/niveles") as JSONArray).entriesJson() } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
        catalog = items.sortedByDescending { it.optLong("idConcurso") }.map { item ->
            val id = item.getLong("idConcurso")
            metadata.firstOrNull { it.optLong("idConcurso") == id }?.let { m -> m.keys().forEach { k -> item.put(k, m.get(k)) } }
            try { ContestEntry(item, req("/api/intentos/estado/$id") as JSONObject) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { ContestEntry(item, null, e.localizedMessage.orEmpty()) }
        }
    }
    fun catalogPage() { catalog = emptyList(); phase = "catalog"; attempt = 0; control = null; result = null; review = null; selected = null; pausedQuestion = 0; notice = ""; action { loadCatalog() } }
    fun adopt(s: JSONObject) {
        control = s; marked = SystemClock.elapsedRealtime(); now = marked; selected = null
        val last = s.arr("preguntas").lastOrNull { it.str("estado") != "ACTIVA" }
        notice = when (last?.str("motivoPenalizacion")) {
            "CAMBIO_PESTANA" -> "La pregunta anterior recibió 0 puntos por salir de la aplicación."
            "TIEMPO_AGOTADO" -> "Se agotó el tiempo de la pregunta anterior."
            else -> ""
        }
    }
    suspend fun getResult() { result = req("/api/intentos/$attempt/resultado") as JSONObject; phase = "result"; control = null; pausedQuestion = 0 }
    suspend fun sync() {
        if (attempt <= 0) return
        val path = "/api/intentos/$attempt"
        var s = req("$path/control") as JSONObject
        if (pausedQuestion > 0) {
            val old = pausedQuestion
            if (!s.optBoolean("finalizado") && s.optLong("preguntaActual") == old) s = req("$path/control/$old/penalizar", "POST") as JSONObject
            pausedQuestion = 0
        }
        if (s.optBoolean("finalizado")) { getResult(); return }
        if (s.optLong("preguntaActual") <= 0 && questions.isNotEmpty() && s.arr("preguntas").size >= questions.size) {
            try { result = req("$path/finalizar", "POST") as JSONObject; phase = "result"; control = null }
            catch (e: CancellationException) { throw e } catch (_: Exception) { getResult() }
            return
        }
        if (s.optLong("preguntaActual") <= 0 && foreground) s = req("$path/control/iniciar", "POST") as JSONObject
        if (s.optBoolean("finalizado")) { getResult(); return }
        adopt(s)
        if (foreground && s.optLong("preguntaActual") <= 0) error("No se recibió una pregunta activa. Recupera el intento.")
    }
    fun open(item: JSONObject, recover: Boolean) {
        contest = item; result = null; review = null; control = null; questions = emptyList(); attempt = 0; pausedQuestion = 0; selected = null; notice = ""
        action {
            val id = item.getLong("idConcurso")
            val state = req("/api/intentos/estado/$id") as JSONObject
            var active = state.optLong("idIntentoActivo"); number = state.optInt("numeroIntento")
            if (active <= 0) {
                if (recover || !state.optBoolean("puedeParticipar")) error("No tienes participaciones disponibles. Actualiza el catálogo.")
                val created = req("/api/intentos", "POST", JSONObject().put("idConcurso", id).put("idEstudiante", studentId)) as JSONObject
                active = created.getLong("idIntento"); number = created.optInt("numeroIntento")
            }
            attempt = active; phase = "active"
            questions = (req("/api/intentos/$attempt/preguntas") as JSONArray).entriesJson()
            sync()
        }
    }
    fun recover() = action {
        if (questions.isEmpty()) questions = (req("/api/intentos/$attempt/preguntas") as JSONArray).entriesJson()
        sync()
    }
    fun showRanking(item: JSONObject) { contest = item; phase = "ranking"; ranking = emptyList(); action { ranking = (req("/api/concursos-web/ranking/${item.getLong("idConcurso")}") as JSONArray).entriesJson() } }
    fun leave() { if (busy) return; when (phase) { "active" -> leaveDialog = true; "ranking" -> if (result != null) phase = "result" else catalogPage(); "result" -> catalogPage(); else -> back() } }
    BackHandler { leave() }
    LaunchedEffect(Unit) { action { loadCatalog() } }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                foreground = false
                if (phase == "active") {
                    val id = control?.optLong("preguntaActual") ?: 0
                    selected = null
                    if (id > 0) {
                        pausedQuestion = id
                        val currentAttempt = attempt
                        scope.launch {
                            try { mutex.withLock {
                                if (attempt == currentAttempt && pausedQuestion == id) {
                                    val s = req("/api/intentos/$currentAttempt/control/$id/penalizar", "POST") as JSONObject
                                    pausedQuestion = 0; adopt(s)
                                }
                            } } catch (e: CancellationException) { throw e } catch (_: Exception) { errorText = "No se confirmó la penalización; se verificará al regresar." }
                        }
                    }
                }
            } else if (event == Lifecycle.Event.ON_RESUME) { if (!foreground) { foreground = true; resumeVersion++ } }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(resumeVersion) {
        if (resumeVersion > 0 && phase == "active") {
            while (busy || mutex.isLocked) delay(100)
            if (foreground && phase == "active") recover()
        }
    }
    LaunchedEffect(phase, foreground, control) {
        while (phase == "active" && foreground && control != null) { now = SystemClock.elapsedRealtime(); delay(250) }
    }
    val currentId = control?.optLong("preguntaActual") ?: 0
    val question = questions.firstOrNull { it.optLong("idPregunta") == currentId }
    val elapsed = ((now - marked).coerceAtLeast(0) / 1000).toInt()
    val total = ((control?.optInt("segundosConcursoRestantes") ?: 0) - elapsed).coerceAtLeast(0)
    val qtime = ((control?.arr("preguntas")?.firstOrNull { it.optLong("idPregunta") == currentId }?.optInt("segundosRestantes") ?: 0) - elapsed).coerceAtLeast(0)
    val expired = total == 0 || qtime == 0
    LaunchedEffect(expired, phase, foreground, busy, control, errorText) {
        if (phase == "active" && foreground && !busy && control != null && errorText.isBlank() && expired) { delay(500); recover() }
    }
    pendingStart?.let { item -> AlertDialog(onDismissRequest = { pendingStart = null }, title = { Text("¿Iniciar concurso?") }, text = { Text("${item.str("titulo")} · ${item.str("duracionMinutos")} min. Consumirás una oportunidad. El reloj sigue avanzando si sales; la pregunta activa recibirá 0 puntos.") }, confirmButton = { TextButton(onClick = { pendingStart = null; open(item, false) }) { Text("Iniciar") } }, dismissButton = { TextButton(onClick = { pendingStart = null }) { Text("Cancelar") } }) }
    if (leaveDialog) AlertDialog(onDismissRequest = { leaveDialog = false }, title = { Text("¿Salir del concurso?") }, text = { Text("La pregunta activa recibirá 0 puntos. El reloj total seguirá avanzando y podrás recuperar el intento.") }, confirmButton = { TextButton(onClick = { leaveDialog = false; action { if (currentId > 0) req("/api/intentos/$attempt/control/$currentId/penalizar", "POST"); phase = "catalog"; attempt = 0; control = null; result = null; pausedQuestion = 0; loadCatalog() } }) { Text("Salir") } }, dismissButton = { TextButton(onClick = { leaveDialog = false }) { Text("Continuar") } })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SmartBack(if (phase == "catalog") "‹ Inicio" else "‹ Concursos", { leave() }, !busy); Text(when (phase) { "active" -> contest?.str("titulo").orEmpty(); "result" -> "Concurso finalizado"; "ranking" -> "Clasificación"; else -> "Concursos" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (errorText.isNotBlank()) item { ContestCard { Text(errorText, color = MaterialTheme.colorScheme.error); OutlinedButton(onClick = { when (phase) { "active" -> recover(); "ranking" -> contest?.let { showRanking(it) }; "result" -> action { review = (req("/api/kairos/refuerzos/revision/concurso/$attempt") as JSONArray).entriesJson() }; else -> action { loadCatalog() } } }, enabled = !busy) { Text("Recuperar / actualizar") } } }
        when (phase) {
            "catalog" -> {
                item { Text("Desafíos generales de SmartIA. No modifican tus notas oficiales."); TextButton(onClick = { action { loadCatalog() } }, enabled = !busy) { Text("Actualizar") }; Column { for (start in listOf(0, 2)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (i in start..start+1) FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(levels[i]) }) } } }
                val visible = catalog.filter { filter == 0 || it.item.optInt("nivel") == filter }
                if (visible.isEmpty() && !busy) item { Text("No hay concursos con este filtro.") }
                items(visible.size) { i -> val entry = visible[i]; val item = entry.item; val s = entry.state; val active = (s?.optLong("idIntentoActivo") ?: 0) > 0
                    ContestCard { Text("${item.str("area").ifBlank { "General" }} · ${levels.getOrNull(item.optInt("nivel"))?.takeUnless { it == "Todas" } ?: "Sin nivel"}", color = MaterialTheme.colorScheme.primary); Text(item.str("titulo"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(item.str("descripcion")); Text("Duración: ${item.str("duracionMinutos")} min"); Text("Disponibles: ${s?.str("intentosDisponibles")?.ifBlank { "—" } ?: "—"} de ${s?.optInt("maxIntentos", 3) ?: 3}"); Text("Las oportunidades se renuevan 24 h después del tercer inicio.", style = MaterialTheme.typography.bodySmall); if (entry.error.isNotBlank()) Text(entry.error, color = MaterialTheme.colorScheme.error); Button(onClick = { if (active) open(item, true) else pendingStart = item }, enabled = !busy && (active || s?.optBoolean("puedeParticipar") == true), modifier = Modifier.fillMaxWidth()) { Text(if (active) "Continuar concurso" else if (s?.optBoolean("puedeParticipar") == true) "Participar" else "No disponible") }; OutlinedButton(onClick = { result = null; showRanking(item) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Ver clasificación") } }
                }
            }
            "active" -> {
                item { ContestCard { Text("Tiempo total: ${clock(total)}", fontWeight = FontWeight.Bold); if (number > 0) Text("Intento histórico N.º $number"); if (question != null) { Text("Pregunta ${questions.indexOf(question)+1} de ${questions.size} · ${clock(qtime)}"); SmartProgress(questions.indexOf(question).toFloat()/questions.size.coerceAtLeast(1)) }; if (notice.isNotBlank()) Text(notice, color = MaterialTheme.colorScheme.error) } }
                if (question != null && foreground && pausedQuestion == 0L) item { ContestReadingContext(contest, question.str("enunciado")); ContestCard { Text("${question.str("puntos")} puntos · Si sales o se agota el tiempo, esta pregunta vale 0."); Text(academicText(question.str("enunciado")), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); ContestPicture(currentId, fetch) }; Spacer(Modifier.height(8.dp)); Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { question.arr("opciones").forEachIndexed { index, op -> val id = op.getLong("idOpcion"); val chosen = selected == id; Surface(shape = MaterialTheme.shapes.medium, color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) { Row(Modifier.fillMaxWidth().selectable(selected = chosen, enabled = !busy && !expired && errorText.isBlank(), role = Role.RadioButton, onClick = { selected = id }).padding(12.dp), verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = chosen, onClick = null); Text(readableMath("${'A'+index}. ${op.str("texto")}"), Modifier.padding(start = 8.dp)) } } }; Button(onClick = { val choice = selected; if (choice != null) action { try { req("/api/intentos/$attempt/control/$currentId/responder", "POST", JSONObject().put("idPregunta", currentId).put("idOpcion", choice)) } catch (e: CancellationException) { throw e } catch (_: Exception) { /* Verificar estado antes de repetir una escritura. */ }; sync() } }, enabled = selected != null && !busy && !expired && errorText.isBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (questions.lastOrNull() == question) "Confirmar y finalizar" else "Confirmar y continuar") } } }
                else if (!busy) item { Text("Recuperando el estado del concurso…"); OutlinedButton(onClick = { recover() }, enabled = foreground) { Text("Recuperar intento") } }
            }
            "result" -> {
                item { ContestCard { Text(contest?.str("titulo").orEmpty()); Text("${result?.str("puntaje")} puntos", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary); SmartMetric("Aciertos", "${result?.str("respuestasCorrectas")} / ${result?.str("totalPreguntas")}"); Text("Este resultado no es una nota oficial.") } }
                if (review == null) item { OutlinedButton(onClick = { action { review = (req("/api/kairos/refuerzos/revision/concurso/$attempt") as JSONArray).entriesJson() } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Revisar mis respuestas") } }
                else { if (review.orEmpty().isEmpty()) item { Text("Sin detalle disponible.") } else item { ContestReadingContext(contest) }; items(review.orEmpty().size) { i -> val r = review.orEmpty()[i]; ContestCard { Text(academicText(r.str("enunciado")), fontWeight = FontWeight.Bold); ContestPicture(r.optLong("id"), fetch); Text(if (r.str("elegida").isBlank()) "Sin respuesta válida" else if (jsonCorrect(r)) "Correcta" else "Por reforzar"); Text(readableMath("Tu respuesta: ${r.str("elegida").ifBlank { "Sin respuesta válida" }}")) } } }
                item { Button(onClick = { contest?.let { showRanking(it) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Ver clasificación") }; OutlinedButton(onClick = { catalogPage() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Volver a concursos") } }
            }
            "ranking" -> {
                item { Text(contest?.str("titulo").orEmpty(), style = MaterialTheme.typography.titleLarge); Text("Mejor puntaje y, en empate, menor tiempo. Los participantes se muestran con alias y colegio de su matrícula activa.") }
                if (ranking.isEmpty() && !busy) item { Text("No hay participaciones disponibles.") }
                items(ranking.size) { i -> val r = ranking[i]; ContestCard { Text("#${r.str("posicion")} · ${r.str("estudiante")}${if (r.optBoolean("esMio")) " (Tú)" else ""}", fontWeight = FontWeight.Bold, color = if (r.optBoolean("esMio")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface); Text("Colegio: ${r.str("colegio").ifBlank { "Sin colegio" }}"); Text("${r.str("mejorPuntaje")} pts · ${r.str("tiempoSegundos")} s · ${r.str("intentosRealizados")} intentos") } }
            }
        }
    }
}
