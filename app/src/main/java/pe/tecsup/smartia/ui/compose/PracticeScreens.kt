package pe.tecsup.smartia.ui.compose

import android.graphics.Bitmap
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
import org.json.JSONObject
import pe.tecsup.smartia.R
import pe.tecsup.smartia.ui.navigation.StudentTab
import java.util.Locale

private val levels = listOf("" to "Todos", "BASICO" to "Básico", "INTERMEDIO" to "Intermedio", "AVANZADO" to "Avanzado")
private fun JSONObject.string(key: String) = if (isNull(key)) "" else optString(key)
private fun JSONObject.level() = levels.find { it.first == string("dificultad") }?.second ?: string("dificultad")

@Composable
private fun Heading(title: String, back: () -> Unit) {
    SmartBack("‹ Volver", back)
    SmartHeading(title)
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    SmartPanel(content = content)
}

@Composable
private fun SupportImage(bitmap: Bitmap?, description: String) {
    if (bitmap != null) SmartSupportImage(bitmap, description)
}

@Composable
internal fun PracticeCatalog(list: List<JSONObject>, initialArea: String, initialLevel: String,
                             areaChanged: (String) -> Unit, levelChanged: (String) -> Unit,
                             open: (JSONObject) -> Unit, navigate: (StudentTab) -> Unit) {
    var area by remember { mutableStateOf(initialArea) }
    var level by remember { mutableStateOf(initialLevel) }
    val visible = list.filter {
        val subject = it.string("area").lowercase(Locale.ROOT)
        (if (area == "MAT") subject.contains("matem") else subject.contains("lectora")) && (level.isEmpty() || it.string("dificultad") == level)
    }
    Scaffold(contentWindowInsets = WindowInsets(0,0,0,0), bottomBar = { StudentBar(StudentTab.PRACTICE, navigate) }) { inner ->
        LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { SmartHeading("Prácticas", "ÁREA DE APRENDIZAJE", "Entrena a tu ritmo. No afecta las notas oficiales ni el ranking.") }
            item { Artwork(R.drawable.smartia_practice_banner, 112) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("MAT" to "Matemáticas", "LEC" to "Lectura").forEach { (key, label) ->
                        FilterChip(selected = area == key, onClick = { area = key; areaChanged(key) }, label = { Text(label) }, modifier = Modifier.weight(1f))
                    }
                }
            }
            item {
                Text("Dificultad", fontWeight = FontWeight.Medium)
                Column {
                    levels.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (key, label) -> FilterChip(selected = level == key, onClick = { level = key; levelChanged(key) }, label = { Text(label) }, modifier = Modifier.weight(1f)) }
                        }
                    }
                }
            }
            item { Text("${visible.size} actividades disponibles", style = MaterialTheme.typography.labelLarge) }
            if (visible.isEmpty()) item { Panel { Text("No hay prácticas disponibles con estos filtros.") } }
            items(visible) { entry ->
                Panel {
                    SmartTag(entry.level())
                    Text(entry.string("titulo"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (entry.string("descripcion").isNotBlank()) Text(entry.string("descripcion"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { open(entry) }) { Text("Comenzar / continuar") }
                }
            }
        }
    }
}

@Composable
internal fun PracticeReading(title: String, passage: String, bitmap: Bitmap?, next: () -> Unit, back: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Heading(title, back) }
        item { Text("Lee a tu ritmo. Puedes volver a consultar el texto durante la práctica.") }
        item { Panel { Text("Texto de lectura", fontWeight = FontWeight.Bold); Text(passage, style = MaterialTheme.typography.bodyLarge); SupportImage(bitmap, "Imagen de la lectura") } }
        item { Button(onClick = next, modifier = Modifier.fillMaxWidth()) { Text("Ir a las preguntas") } }
    }
}

@Composable
internal fun PracticeQuestion(title: String, question: JSONObject, index: Int, total: Int, passage: String,
                              bitmap: Bitmap?, readingImage: Bitmap?, confirm: (Long) -> Unit, back: () -> Unit) {
    var selected by remember(question.optLong("idPregunta")) { mutableStateOf<Long?>(null) }
    var reading by remember { mutableStateOf(false) }
    val options = question.optJSONArray("opciones")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Heading(title, back) }
        item {
            Text("Pregunta $index de $total", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            SmartProgress((index - 1).toFloat() / total.coerceAtLeast(1), Modifier.padding(top = 8.dp))
        }
        if (passage.isNotBlank() || readingImage != null) item {
            Panel {
                TextButton(onClick = { reading = !reading }) { Text(if (reading) "Ocultar texto de lectura" else "Consultar texto de lectura") }
                if (reading) { Text(passage, style = MaterialTheme.typography.bodyLarge); SupportImage(readingImage, "Imagen de la lectura") }
            }
        }
        item { Panel { Text(academicText(question.string("enunciado")), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text("${question.optInt("puntos")} puntos", color = MaterialTheme.colorScheme.onSurfaceVariant); SupportImage(bitmap, "Imagen de apoyo") } }
        items(options?.length() ?: 0) { i ->
            val option = options!!.getJSONObject(i)
            val id = option.getLong("idOpcion")
            val chosen = selected == id
            Surface(shape = MaterialTheme.shapes.medium, color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().selectable(selected = chosen, onClick = { selected = id }, role = Role.RadioButton).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = chosen, onClick = null)
                    Text(readableMath("${('A' + i)}.  ${option.string("texto")}"), Modifier.weight(1f).padding(start = 8.dp))
                }
            }
        }
        item { Button(onClick = { selected?.let(confirm) }, enabled = selected != null, modifier = Modifier.fillMaxWidth()) { Text("Confirmar respuesta") } }
        item { Text("Puedes cambiar la alternativa antes de confirmar.", style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
internal fun PracticeResult(result: JSONObject, review: List<JSONObject>?, openReview: () -> Unit, back: () -> Unit) {
    val correct = result.optInt("correctas")
    val total = result.optInt("totalPreguntas")
    val percent = result.optDouble("porcentajeAciertos", if (total > 0) correct * 100.0 / total else 0.0)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Heading("Actividad finalizada", back) }
        item { Panel {
            Text("${result.string("puntaje")} puntos", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmartMetric("Aciertos", "$correct / $total", Modifier.weight(1f))
                SmartMetric("Precisión", "${String.format(Locale.getDefault(), "%.1f", percent)} %", Modifier.weight(1f))
            }
            Text(if (percent >= 70) "Aprobado" else "Por reforzar", fontWeight = FontWeight.Bold)
        } }
        if (review == null) item { OutlinedButton(onClick = openReview, modifier = Modifier.fillMaxWidth()) { Text("Revisar mis respuestas") } }
        else {
            item { Text("Revisión de respuestas", style = MaterialTheme.typography.titleLarge) }
            if (review.isEmpty()) item { Text("No hay respuestas registradas.") }
            items(review) { row -> Panel {
                Text(academicText(row.string("enunciado")), fontWeight = FontWeight.Bold)
                Text(if (jsonCorrect(row)) "Correcta" else "Por reforzar", color = if (jsonCorrect(row)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Text(readableMath("Tu respuesta: ${row.string("elegida").ifBlank { "Sin respuesta válida" }}"))
                Text(readableMath("Respuesta correcta: ${row.string("solucion")}"))
                if (row.string("explicacion").isNotBlank()) Text(academicText(row.string("explicacion")))
                if (!jsonCorrect(row) && row.string("temas").isNotBlank()) Text("Repasa: ${row.string("temas")}")
            } }
        }
        item { Button(onClick = back, modifier = Modifier.fillMaxWidth()) { Text("Volver a prácticas") } }
    }
}

@Composable
internal fun SchoolScreen(sections: List<JSONObject>, requests: List<JSONObject>, initialTab: Int, tabChanged: (Int) -> Unit, back: () -> Unit, refresh: () -> Unit, submit: (String) -> Unit) {
    var tab by remember { mutableIntStateOf(initialTab) }
    var code by remember { mutableStateOf("") }
    fun info(row: JSONObject) = "${row.string("nivel")} ${row.string("grado")}.º ${row.string("letra")} · ${row.string("anio")}"
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Heading("Mi escuela", back) }
        item { Text("Consulta tus matrículas y solicitudes de ingreso."); TextButton(onClick = refresh) { Text("Actualizar") } }
        item { Panel { Text("${sections.size} secciones matriculadas", fontWeight = FontWeight.Bold); Text("${requests.count { it.string("estado").equals("PENDIENTE", true) }} solicitudes pendientes") } }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Secciones", "Solicitudes", "Matrícula").forEachIndexed { i, label -> FilterChip(selected = tab == i, onClick = { tab = i; tabChanged(i) }, label = { Text(label, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.weight(1f)) }
            }
        }
        when (tab) {
            0 -> {
                if (sections.isEmpty()) item { Panel { Text("Aún no tienes una matrícula aprobada."); TextButton(onClick = { tab = 2; tabChanged(2) }) { Text("Solicitar matrícula") } } }
                items(sections) { row -> Panel { Text(row.string("institucion"), fontWeight = FontWeight.Bold); Text(info(row)) } }
            }
            1 -> {
                if (requests.isEmpty()) item { Text("No tienes solicitudes registradas.") }
                items(requests) { row -> Panel { Text(row.string("institucion"), fontWeight = FontWeight.Bold); Text(info(row)); Text("Estado: ${row.string("estado")}", color = MaterialTheme.colorScheme.primary) } }
            }
            else -> item { Panel {
                Text("Solicitar matrícula", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Ingresa el código que te entregó tu docente. La matrícula requiere su aprobación.")
                OutlinedTextField(value = code, onValueChange = { code = it.take(16) }, label = { Text("Código de invitación") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = { submit(code.trim().uppercase(Locale.ROOT)) }, enabled = code.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Solicitar ingreso") }
            } }
        }
    }
}
