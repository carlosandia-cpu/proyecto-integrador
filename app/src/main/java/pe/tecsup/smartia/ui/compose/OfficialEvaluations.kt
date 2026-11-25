package pe.tecsup.smartia.ui.compose

import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.txt(k: String) = if (isNull(k)) "" else optString(k)
private fun JSONObject.flag(k: String) = optBoolean(k) || txt(k) == "1"
private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
private fun JSONObject.seconds(k: String): Int? = if (isNull(k)) null else optInt(k, -1).takeIf { it >= 0 }
private fun timeLabel(n: Int?) = n?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "Sin límite"

@Composable private fun ExamPanel(content: @Composable ColumnScope.() -> Unit) {
    SmartPanel(content = content)
}

@Composable internal fun OfficialEvaluationList(rows: List<JSONObject>, open: (JSONObject) -> Unit, back: () -> Unit, refresh: () -> Unit) {
    var filter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val visible = rows.filter { (filter == 0 || (filter == 2) == it.flag("entregada")) && (it.txt("titulo") + " " + it.txt("area")).contains(query, ignoreCase = true) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SmartBack("‹ Inicio", back); SmartHeading("Evaluaciones docentes", "MI ESPACIO") }
        item { Text("Calificaciones oficiales de tu sección. Una entrega por evaluación.") }
        item { ExamPanel { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SmartMetric("Asignadas", rows.size.toString(), Modifier.weight(1f)); SmartMetric("Pendientes", rows.count { !it.flag("entregada") }.toString(), Modifier.weight(1f)) }; Text("${rows.count { it.flag("entregada") }} entregadas", style = MaterialTheme.typography.bodyMedium); TextButton(onClick = refresh) { Text("Actualizar") } } }
        item { OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Buscar evaluación") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf("Todas", "Pendientes", "Entregadas").forEachIndexed { i, label -> FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label, style = MaterialTheme.typography.labelSmall) }) } } }
        if (visible.isEmpty()) item { ExamPanel { Text("No hay evaluaciones con estos filtros.") } }
        items(visible, key = { it.getLong("idEvaluacion") }) { ev ->
            ExamPanel {
                val delivered = ev.flag("entregada")
                Text(ev.txt("titulo"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${ev.txt("area")} · ${ev.txt("nivel")} ${ev.txt("grado")}.º ${ev.txt("letra")} · ${ev.txt("anio")}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (delivered) "Entregada · ${ev.txt("puntaje")} / ${ev.txt("maximo")} puntos" else "Pendiente", color = MaterialTheme.colorScheme.primary)
                Button(onClick = { open(ev) }, modifier = Modifier.fillMaxWidth()) { Text(if (delivered) "Ver resultados" else "Abrir evaluación") }
            }
        }
    }
}

@Composable private fun ExamImage(id: Long, fetch: (String) -> ByteArray) {
    var bitmap by remember(id) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (id > 0) try {
            bitmap = withContext(Dispatchers.IO) { val bytes = fetch("/api/evaluaciones/imagenes/$id"); BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
            failed = bitmap == null
        } catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
    bitmap?.let { SmartSupportImage(it, "Imagen de la evaluación") }
    if (failed) Text("No se pudo cargar la imagen de apoyo.", color = MaterialTheme.colorScheme.error)
}

@Composable private fun ExamOptions(q: JSONObject, selected: Long?, enabled: Boolean, choose: (Long) -> Unit) {
    val opts = q.getJSONArray("opciones")
    for (i in 0 until opts.length()) {
        val option = opts.getJSONObject(i); val id = option.getLong("idOpcion"); val chosen = selected == id
        Surface(shape = MaterialTheme.shapes.medium, color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
            Row(Modifier.fillMaxWidth().selectable(selected = chosen, enabled = enabled, role = Role.RadioButton, onClick = { choose(id) }).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = chosen, onClick = null, enabled = enabled)
                Text(readableMath("${('A' + i)}. ${option.txt("texto")}"), Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable private fun ReviewRows(rows: List<JSONObject>) {
    if (rows.isEmpty()) Text("No hay detalle de respuestas disponible.")
    rows.forEach { row -> ExamPanel {
        Text(academicText(row.txt("enunciado")), fontWeight = FontWeight.Bold)
        Text(if (row.flag("correcta")) "Correcta" else "Por reforzar", color = if (row.flag("correcta")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        Text(readableMath("Tu respuesta: ${row.txt("elegida").ifBlank { "Sin respuesta válida" }}"))
        Text(readableMath("Respuesta correcta: ${row.txt("solucion")}"))
        if (row.txt("explicacion").isNotBlank()) Text(academicText(row.txt("explicacion")))
    } }
}

@Composable internal fun OfficialEvaluation(ev: JSONObject, lifecycle: Lifecycle, api: (String, String, JSONObject?) -> Any, fetch: (String) -> ByteArray, back: () -> Unit) {
    val id = ev.getLong("idEvaluacion")
    val route = "/api/evaluaciones/estudiante/$id"
    val form = ev.flag("modoFormulario")
    val scope = rememberCoroutineScope()
    val mutex = remember { Mutex() }
    var state by remember { mutableStateOf<JSONObject?>(null) }
    var legacyQuestions by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    val legacyAnswers = remember { mutableStateMapOf<Long, Long>() }
    var result by remember { mutableStateOf<JSONObject?>(if (ev.flag("entregada")) ev else null) }
    var review by remember { mutableStateOf<List<JSONObject>?>(null) }
    var selected by remember { mutableStateOf<Long?>(null) }
    var errorText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var marked by remember { mutableLongStateOf(now) }
    var confirmation by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var generation by remember { mutableIntStateOf(0) }
    var recovering by remember { mutableStateOf(false) }
    suspend fun req(path: String, method: String = "GET", data: JSONObject? = null): Any = withContext(Dispatchers.IO) { api(path, method, data) }
    fun adopt(value: JSONObject) {
        state = value; marked = SystemClock.elapsedRealtime(); now = marked; selected = null
        if (value.txt("etapa") == "FINALIZADA") result = value.optJSONObject("resultado") ?: error("El servidor no devolvió la calificación. Actualiza el listado.")
    }
    fun action(block: suspend () -> Unit) {
        if (busy) return
        busy = true; errorText = ""
        scope.launch {
            try { mutex.withLock { block() } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { errorText = e.localizedMessage ?: "No se pudo completar la solicitud." }
            finally { busy = false }
        }
    }
    fun refresh() {
        if (result != null) return
        action { if (form) adopt(req("$route/estado") as JSONObject) else legacyQuestions = (req("$route/preguntas") as JSONArray).objects() }
    }
    fun post(suffix: String, payload: JSONObject? = null) = action { adopt(req("$route/$suffix", "POST", payload) as JSONObject) }
    fun penaltyPath(snapshot: JSONObject?): String? {
        val stage = snapshot?.txt("etapa") ?: return null
        return if (stage in listOf("LECTURA", "PREGUNTAS") && snapshot.txt("restriccionSalida") !in listOf("", "NINGUNA")) "$route/penalizar?indice=${snapshot.optInt("indicePregunta")}&etapa=$stage" else null
    }
    fun leave() { if (result == null && state?.txt("etapa") in listOf("LECTURA", "PREGUNTAS")) confirmation = "leave" else back() }
    BackHandler { if (!busy && !recovering) leave() }
    LaunchedEffect(id) { refresh() }
    DisposableEffect(lifecycle, id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                active = false
                recovering = form && result == null
                val path = if (result == null) penaltyPath(state) else null
                selected = null
                if (path != null) scope.launch {
                    try { mutex.withLock { adopt(req(path, "POST") as JSONObject) } }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { errorText = "No se confirmó la penalización. Recupera la evaluación al volver." }
                }
            } else if (event == Lifecycle.Event.ON_RESUME) { if (!active) { active = true; generation++ } }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(generation) {
        if (generation > 0 && form && result == null) {
            while (busy || mutex.isLocked) delay(100)
            refresh()
            while (busy) delay(100)
            recovering = false
        } else if (generation > 0) recovering = false
    }
    LaunchedEffect(active, state, result) {
        while (active && form && result == null && state?.txt("etapa") in listOf("LECTURA", "PREGUNTAS")) {
            now = SystemClock.elapsedRealtime(); delay(250)
        }
    }
    val stage = state?.txt("etapa").orEmpty()
    fun remaining(k: String): Int? = state?.seconds(k)?.let { (it - ((now - marked).coerceAtLeast(0) / 1000).toInt()).coerceAtLeast(0) }
    val total = remaining("segundosTotal"); val qTime = remaining("segundosPregunta"); val readingTime = remaining("segundosLectura")
    val expired = total == 0 || (stage == "PREGUNTAS" && qTime == 0) || (stage == "LECTURA" && readingTime == 0)
    LaunchedEffect(expired, active, stage, busy, state, errorText) { if (expired && active && !busy && errorText.isBlank() && result == null && stage in listOf("LECTURA", "PREGUNTAS")) { delay(1000); refresh() } }
    if (confirmation.isNotEmpty()) AlertDialog(onDismissRequest = { confirmation = "" }, title = { Text(if (confirmation == "leave") "¿Salir de la evaluación?" else "¿Entregar evaluación?") }, text = { Text(if (confirmation == "leave") "El reloj sigue avanzando y puede aplicarse la penalización configurada por tu docente." else "Las preguntas sin responder valdrán 0 puntos. No podrás volver a entregarla.") }, confirmButton = { TextButton(onClick = {
        val choice = confirmation; confirmation = ""
        if (choice == "leave") action { val path = penaltyPath(state); if (path != null) req(path, "POST"); back() }
        else if (form) post("finalizar") else action {
            val answers = JSONArray(); legacyAnswers.forEach { (qid, oid) -> answers.put(JSONObject().put("idPregunta", qid).put("idOpcion", oid)) }
            result = req("$route/entregar", "POST", JSONObject().put("respuestas", answers)) as JSONObject
        }
    }) { Text("Confirmar") } }, dismissButton = { TextButton(onClick = { confirmation = "" }) { Text("Cancelar") } })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SmartBack("‹ Evaluaciones", { leave() }, !busy && !recovering); Text(ev.txt("titulo"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text("Evaluación oficial del docente", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (errorText.isNotBlank()) item { Text(errorText, color = MaterialTheme.colorScheme.error); OutlinedButton(onClick = { if (result != null) action { review = (req("/api/kairos/refuerzos/revision/evaluacion/$id") as JSONArray).objects() } else refresh() }, enabled = !busy) { Text("Reintentar consulta") } }
        val score = result
        if (score != null) {
            item { ExamPanel { Text("Evaluación entregada", fontWeight = FontWeight.Bold); Text("${score.txt("puntaje")} / ${score.txt("maximo")} puntos", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary); Text("Esta calificación ya está registrada. No puedes volver a responder la evaluación.") } }
            item { if (review == null) OutlinedButton(onClick = { action { review = (req("/api/kairos/refuerzos/revision/evaluacion/$id") as JSONArray).objects() } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Revisar mis respuestas") } else ReviewRows(review.orEmpty()) }
            item { Button(onClick = back, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Volver a evaluaciones") } }
        } else if (!form) {
            items(legacyQuestions, key = { it.getLong("idPregunta") }) { q -> ExamPanel { Text(academicText(q.txt("enunciado")), fontWeight = FontWeight.Bold); if (q.txt("contenidoLectura").isNotBlank()) Text(q.txt("contenidoLectura")); val qid = q.getLong("idPregunta"); ExamOptions(q, legacyAnswers[qid], !busy) { legacyAnswers[qid] = it } } }
            if (legacyQuestions.isNotEmpty()) item { Button(onClick = { confirmation = "finish" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Entregar evaluación") } }
        } else if (state != null) {
            val data = state!!
            when (stage) {
                "NO_INICIADA" -> item { ExamPanel { Text("Antes de comenzar", fontWeight = FontWeight.Bold); Text(data.txt("descripcion")); Text("Duración: ${data.txt("duracionMinutos").ifBlank { "Sin límite" }}${if (data.isNull("duracionMinutos")) "" else " min"}"); Text("Por pregunta: ${data.txt("tiempoPreguntaSegundos").ifBlank { "Sin límite" }}${if (data.isNull("tiempoPreguntaSegundos")) "" else " s"}"); Text(when (data.txt("restriccionSalida")) { "PENALIZAR" -> "Si sales de la aplicación, la pregunta activa recibe 0 puntos."; "FINALIZAR" -> "Salir de la aplicación finaliza esta evaluación (regla de una evaluación anterior)."; else -> if (data.isNull("duracionMinutos") && data.isNull("tiempoPreguntaSegundos")) "Sin penalización por salir. Esta evaluación no tiene límite de tiempo." else "Sin penalización por salir. El reloj no se detiene." }); Button(onClick = { post("iniciar") }, enabled = !busy && !recovering && active, modifier = Modifier.fillMaxWidth()) { Text("Comenzar evaluación") } } }
                "LECTURA", "PREGUNTAS" -> {
                    item { ExamPanel { Text("Tiempo total: ${timeLabel(total)}", fontWeight = FontWeight.Bold); Text(if (stage == "LECTURA") "Lectura: ${timeLabel(readingTime)}" else "Pregunta: ${timeLabel(qTime)}"); if (stage == "PREGUNTAS") { val n = data.optInt("indicePregunta"); val count = data.optInt("totalPreguntas").coerceAtLeast(1); Text("Pregunta ${n+1} de $count"); SmartProgress(n.toFloat()/count) } } }
                    if (stage == "LECTURA") item { ExamPanel { Text("Lectura inicial", fontWeight = FontWeight.Bold); Text(data.txt("lectura")); ExamImage(data.optLong("idImagenLectura"), fetch); Button(onClick = { post("continuar") }, enabled = !busy && !expired && active && !recovering) { Text("Comenzar preguntas") } } }
                    else data.optJSONObject("pregunta")?.let { q -> item { ExamPanel { Text(academicText(q.txt("enunciado")), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text("${q.txt("puntos")} puntos"); ExamImage(q.optLong("idImagen"), fetch) }; Spacer(Modifier.height(12.dp)); Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { ExamOptions(q, selected, !busy && !expired && active && !recovering) { selected = it }; Button(onClick = { selected?.let { post("responder", JSONObject().put("idPregunta", q.getLong("idPregunta")).put("idOpcion", it)) } }, enabled = selected != null && !busy && !expired && active && !recovering, modifier = Modifier.fillMaxWidth()) { Text("Responder y continuar") }; OutlinedButton(onClick = { post("omitir") }, enabled = !busy && !expired && active && !recovering, modifier = Modifier.fillMaxWidth()) { Text("Omitir pregunta") }; TextButton(onClick = { confirmation = "finish" }, enabled = !busy && !expired && active && !recovering) { Text("Finalizar ahora") } } } }
                }
                else -> item { Text("Estado de evaluación: $stage"); OutlinedButton(onClick = { refresh() }, enabled = !busy) { Text("Consultar estado") } }
            }
        }
    }
}
