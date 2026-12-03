package pe.tecsup.smartia.ui.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.tecsup.smartia.R
import pe.tecsup.smartia.data.repository.AcademicMetric
import pe.tecsup.smartia.viewmodel.AcademicProfileState
import pe.tecsup.smartia.viewmodel.ProfileSection
import pe.tecsup.smartia.data.repository.AcademicProfile
import pe.tecsup.smartia.ui.navigation.StudentTab
import java.util.Locale
import pe.tecsup.smartia.data.repository.ContestAttempt
import pe.tecsup.smartia.data.repository.ContestAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun StudentBar(current: StudentTab, navigate: (StudentTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, windowInsets = WindowInsets(0, 0, 0, 0)) {
        StudentTab.entries.forEach { tab ->
            val icon = when (tab) {
                StudentTab.HOME -> Icons.Filled.Home
                StudentTab.PRACTICE -> Icons.Filled.List
                StudentTab.PROFILE -> Icons.Filled.Person
                StudentTab.KAIROS -> Icons.Filled.Email
            }
            NavigationBarItem(
                selected = tab == current, onClick = { navigate(tab) },
                icon = { if (tab == StudentTab.HOME || tab == StudentTab.PROFILE) Icon(icon, contentDescription = null) else ModuleIcon(tab.label) },
                label = { Text(tab.label, maxLines = 1) }, colors = smartNavColors()
            )
        }
    }
}

@Composable
private fun Header(title: String, settings: () -> Unit, refresh: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (refresh != null) IconButton(onClick = refresh) { Icon(Icons.Filled.Refresh, "Actualizar") }
        IconButton(onClick = settings) { Icon(Icons.Filled.Settings, "Ajustes") }
    }
}

@Composable
internal fun Artwork(resource: Int, height: Int, modifier: Modifier = Modifier) {
    Image(painterResource(resource), contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(14.dp)))
}

@Composable
private fun ModuleCard(title: String, subtitle: String, artwork: Int?, open: () -> Unit,
                       modifier: Modifier = Modifier, featured: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = open, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (featured) colors.primaryContainer else colors.surface,
            contentColor = if (featured) colors.onPrimaryContainer else colors.onSurface)) {
        if (featured) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("TUTOR INTELIGENTE", style = MaterialTheme.typography.labelSmall)
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                    Text("Conversar o practicar  ›", style = MaterialTheme.typography.labelLarge)
                }
                if (artwork != null) Image(painterResource(artwork), null, Modifier.size(76.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
            }
        } else if (artwork == null) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(title)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Icon(painterResource(R.drawable.sia_arrow), null, tint = colors.primary)
            }
        } else {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Artwork(artwork, 92)
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text("Abrir ›", style = MaterialTheme.typography.labelMedium, color = colors.primary)
            }
        }
    }
}

@Composable
internal fun StudentHomeScreen(
    name: String, openSettings: () -> Unit, openKairos: () -> Unit, openPractice: () -> Unit,
    openProfile: () -> Unit, openContests: () -> Unit, openEvaluations: () -> Unit,
    openSchool: () -> Unit, navigate: (StudentTab) -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0), bottomBar = { StudentBar(StudentTab.HOME, navigate) }) { inner ->
        LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Header("SmartIA", openSettings) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SmartHeading("Hola, ${name.ifBlank { "estudiante" }}", "TU ESPACIO DE APRENDIZAJE", "¿Qué quieres aprender hoy?")
                }
            }
            item { ModuleCard("Tutor KAIROS", "Resuelve dudas y practica con inteligencia artificial.", R.drawable.kairos_avatar, openKairos, featured = true) }
            item { Text("Aprendizaje", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 320.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModuleCard("Prácticas", "Matemáticas y lectura", R.drawable.smartia_practice_banner, openPractice, Modifier.weight(1f))
                            ModuleCard("Perfil académico", "Consulta tus avances", R.drawable.smartia_profile_banner, openProfile, Modifier.weight(1f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModuleCard("Prácticas", "Matemáticas y lectura", R.drawable.smartia_practice_banner, openPractice)
                            ModuleCard("Perfil académico", "Consulta tus avances", R.drawable.smartia_profile_banner, openProfile)
                        }
                    }
                }
            }
            item { ModuleCard("Concursos", "Participa y consulta la clasificación.", null, openContests) }
            item { Text("Mi espacio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item { ModuleCard("Evaluaciones docentes", "Consulta las pruebas asignadas a tu sección.", null, openEvaluations) }
            item { ModuleCard("Mi escuela", "Matrícula, secciones y solicitudes.", null, openSchool) }
        }
    }
}

private fun percentLabel(value: Double): String = java.text.NumberFormat.getNumberInstance(Locale("es", "PE")).apply {
    maximumFractionDigits = 2
}.format(value) + " %"

private fun diagnosisLabel(code: String): String = when (code) {
    "SIN_RESPUESTAS" -> "Sin respuestas registradas"
    "DATOS_INSUFICIENTES" -> "Datos insuficientes"
    "FORTALEZA_PRELIMINAR" -> "Fortaleza preliminar"
    "EN_PROCESO" -> "En proceso"
    "REQUIERE_REFUERZO" -> "Requiere refuerzo"
    else -> "Diagnóstico no disponible"
}
private fun suggestion(metric: AcademicMetric): String = when {
    metric.correct + metric.incorrect == 0 -> "Resuelve una práctica de este tema para obtener información inicial."
    metric.diagnosis == "DATOS_INSUFICIENTES" -> "Practica con preguntas nuevas. Todavía no hay variedad suficiente para evaluar el dominio del tema."
    metric.diagnosis == "REQUIERE_REFUERZO" -> "Conviene repasar los conceptos básicos y resolver ejercicios paso a paso."
    metric.diagnosis == "EN_PROCESO" -> "Continúa practicando y revisa las respuestas que te resultaron difíciles."
    metric.diagnosis == "FORTALEZA_PRELIMINAR" -> "Prueba ejercicios un poco más exigentes para consolidar lo aprendido."
    else -> "Continúa practicando para reunir más información."
}
private fun levelLabel(code: String): String = when (code) {
    "BASICO" -> "Básico"; "INTERMEDIO" -> "Intermedio"; "AVANZADO" -> "Avanzado"; else -> code
}

@Composable
private fun ProfileMetricCard(metric: AcademicMetric, topic: Boolean = false) {
    SmartPanel {
        if (topic) Text(metric.area, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(metric.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(percentLabel(metric.percent), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        SmartProgress((metric.percent / 100).toFloat())
        Text(if (topic) "${metric.correct} correctas de ${metric.total} registros · ${metric.distinct} preguntas distintas" else "${metric.correct} correctas · ${metric.incorrect} incorrectas · ${metric.unanswered} sin responder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SmartTag(diagnosisLabel(metric.diagnosis))
        if (topic) Text(suggestion(metric), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ProfileLoading() {
    SmartPanel { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(24.dp)); Text("Cargando resultados…")
    } }
}
@Composable
private fun ProfileError(message: String, refresh: () -> Unit) {
    SmartPanel { Text("No se pudo cargar esta sección", fontWeight = FontWeight.Bold); Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = refresh) { Text("Reintentar") } }
}

@Composable
internal fun AcademicProfileScreen(name: String, email: String, state: AcademicProfileState, openSettings: () -> Unit,
                                   refresh: () -> Unit, navigate: (StudentTab) -> Unit, openTutor: () -> Unit,
                                   openPractice: (Long?) -> Unit, loadContestReview: (Long) -> List<ContestAnswer>) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var area by rememberSaveable { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Scaffold(containerColor = colors.background, contentColor = colors.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0), bottomBar = { StudentBar(StudentTab.PROFILE, navigate) }) { inner ->
        LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Header("Mi perfil académico", openSettings, refresh) }
            item { Text("Tus resultados y recomendaciones para seguir aprendiendo.", color = colors.onSurfaceVariant) }
            item { SmartPanel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(28.dp), color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                        Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) { Text(name.trim().take(1).uppercase().ifBlank { "E" }, style = MaterialTheme.typography.headlineSmall) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(name.ifBlank { "Estudiante" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (email.isNotBlank()) Text(email, style = MaterialTheme.typography.bodySmall)
                        Text("Estudiante · Perfil privado", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    }
                }
            } }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(listOf(0 to "Resumen", 1 to "Por tema"), listOf(2 to "Notas oficiales", 4 to "Concursos"), listOf(3 to "Refuerzo")).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { (index, label) -> FilterChip(selected = tab == index, onClick = { tab = index; expanded = false }, label = { Text(label) }, modifier = Modifier.weight(1f)) }
                        }
                    }
                }
            }
            if (tab == 2) {
                item { SmartHeading("Calificaciones oficiales", subtitle = "Solo evaluaciones entregadas a tus docentes. No incluye prácticas ni concursos.") }
                when (val section = state.grades) {
                    ProfileSection.Loading -> item { ProfileLoading() }
                    is ProfileSection.Error -> item { ProfileError(section.message, refresh) }
                    is ProfileSection.Ready -> {
                        if (section.data.isEmpty()) item { SmartPanel { Text("Aún no tienes calificaciones oficiales.") } }
                        items(section.data, key = { it.id }) { grade -> SmartPanel {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                IconTile("Evaluaciones docentes")
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(grade.title, fontWeight = FontWeight.Bold)
                                    Text(listOf(grade.area, grade.section).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                Text("${grade.score.ifBlank { "—" }} / ${grade.maximum.ifBlank { "—" }}", color = colors.primary, fontWeight = FontWeight.Bold)
                            }
                        } }
                    }
                }
            } else if (tab == 4) {
                item { SmartHeading("Mi historial de concursos", subtitle = "Intentos finalizados. No forman parte de tus notas oficiales.") }
                when (val section = state.contests) {
                    ProfileSection.Loading -> item { ProfileLoading() }
                    is ProfileSection.Error -> item { ProfileError(section.message, refresh) }
                    is ProfileSection.Ready -> {
                        val rows = section.data
                        val groups = rows.groupBy { it.contestId }
                        item { SmartPanel {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmartMetric("Concursos", groups.size.toString(), Modifier.weight(1f))
                                SmartMetric("Participaciones", rows.size.toString(), Modifier.weight(1f))
                            }
                            SmartMetric("Mejor puntaje registrado", rows.maxOfOrNull { it.score }?.let { scoreLabel(it) + " pts" } ?: "—")
                        } }
                        if (rows.isEmpty()) item { SmartPanel { Text("Aún no tienes concursos finalizados.") } }
                        items(groups.values.toList(), key = { it.first().contestId }) { group ->
                            ProfileContestCard(group, loadContestReview)
                        }
                    }
                }
            } else if (tab == 3) {
                item { SmartHeading("Refuerzo personalizado", subtitle = "Sugerencias basadas en prácticas y concursos finalizados. No son conclusiones definitivas.") }
                when (val section = state.diagnosis) {
                    ProfileSection.Loading -> item { ProfileLoading() }
                    is ProfileSection.Error -> item { ProfileError(section.message, refresh) }
                    is ProfileSection.Ready -> {
                        val priority = section.data.topics.filter { it.incorrect > 0 || it.unanswered > 0 }.sortedBy { it.percent }.take(3)
                        if (priority.isEmpty()) item { SmartPanel { Text("Aún no hay temas prioritarios registrados. Puedes seguir practicando con KAIROS.") } }
                        items(priority) { topic -> SmartPanel {
                            Text(topic.area, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text(topic.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            SmartTag(diagnosisLabel(topic.diagnosis))
                            Text(suggestion(topic), style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = { openPractice(topic.topicId.takeIf { it > 0 }) }, modifier = Modifier.fillMaxWidth()) { Text("Practicar este tema") }
                        } }
                    }
                }
                item { SmartPanel(true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { IconTile("KAIROS"); Text("Tutor KAIROS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                    Text("Genera ejercicios nuevos o conversa sobre tus resultados. Las prácticas de IA son privadas y no modifican notas ni ranking.")
                    Button(onClick = { openPractice(null) }, modifier = Modifier.fillMaxWidth()) { Text("Generar práctica con IA") }
                    OutlinedButton(onClick = openTutor, modifier = Modifier.fillMaxWidth()) { Text("Conversar con KAIROS") }
                } }
                item { Text("Historial de prácticas con IA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                when (val section = state.aiHistory) {
                    ProfileSection.Loading -> item { ProfileLoading() }
                    is ProfileSection.Error -> item { ProfileError(section.message, refresh) }
                    is ProfileSection.Ready -> {
                        val history = section.data
                        val answered = history.sumOf { it.answered }
                        val correct = history.sumOf { it.correct }
                        item { SmartPanel {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmartMetric("Prácticas registradas", history.size.toString(), Modifier.weight(1f))
                                SmartMetric("Precisión IA", if (answered > 0) percentLabel(correct * 100.0 / answered) else "—", Modifier.weight(1f))
                            }
                            Text("Historial disponible: $correct aciertos de $answered respuestas confirmadas. ${history.count { it.answered >= it.total }} completas · ${history.count { it.answered < it.total }} parciales.", style = MaterialTheme.typography.bodySmall)
                            if (history.isEmpty()) Text("Todavía no hay prácticas registradas.")
                            else TextButton(onClick = { showHistory = !showHistory }) { Text(if (showHistory) "Ocultar historial" else "Ver historial (${history.size})") }
                        } }
                        if (showHistory) items(history) { h -> SmartPanel {
                            Text(h.topic, fontWeight = FontWeight.Bold)
                            Text("${levelLabel(h.level)} · ${h.date}", style = MaterialTheme.typography.bodySmall)
                            Text("${h.correct}/${h.answered} aciertos · ${h.answered}/${h.total} respondidas")
                            SmartTag(if (h.answered >= h.total) "Completa" else "Parcial")
                        } }
                    }
                }
            } else {
                when (val section = state.diagnosis) {
                    ProfileSection.Loading -> item { ProfileLoading() }
                    is ProfileSection.Error -> item { ProfileError(section.message, refresh) }
                    is ProfileSection.Ready -> {
                        val data: AcademicProfile = section.data
                        if (tab == 0) {
                            item { Text("Indicadores de prácticas y concursos finalizados. No son notas oficiales.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
                            item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmartMetric("Preguntas evaluadas", data.total.toString(), Modifier.weight(1f)); SmartMetric("Correctas", data.correct.toString(), Modifier.weight(1f))
                            } }
                            item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmartMetric("Incorrectas", data.incorrect.toString(), Modifier.weight(1f)); SmartMetric("Sin responder", data.unanswered.toString(), Modifier.weight(1f))
                            } }
                            item { SmartPanel { Text("Aciertos registrados", style = MaterialTheme.typography.labelLarge); Text(if (data.total > 0) percentLabel(data.percent) else "—", style = MaterialTheme.typography.headlineMedium, color = colors.primary, fontWeight = FontWeight.Bold); Text("Incluye varios intentos y preguntas no respondidas.", style = MaterialTheme.typography.bodySmall) } }
                            item { Text("Rendimiento por materia", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                            if (data.areas.isEmpty()) item { SmartPanel { Text("Aún no tienes actividades finalizadas.") } }
                            items(data.areas) { ProfileMetricCard(it) }
                        } else {
                            val areas = data.topics.map { it.area }.filter { it.isNotBlank() }.distinct()
                            val visible = data.topics.filter { area.isBlank() || area !in areas || it.area == area }
                            item { SmartHeading("Análisis por tema", subtitle = "Una pregunta puede aparecer en varios intentos. Cuando hay pocas preguntas distintas, el resultado es provisional.") }
                            item { Box {
                                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("Materia: ${area.takeIf { it in areas } ?: "Todas"} ▾") }
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    (listOf("") + areas).forEach { value -> DropdownMenuItem(text = { Text(value.ifBlank { "Todas" }) }, onClick = { area = value; expanded = false }) }
                                }
                            } }
                            if (visible.isEmpty()) item { SmartPanel { Text("Todavía no hay resultados por temas.") } }
                            visible.groupBy { it.area }.forEach { (subject, topics) ->
                                item { Text(subject.ifBlank { "Materia" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                                items(topics) { ProfileMetricCard(it, topic = true) }
                            }
                        }
                    }
                }
            }
        }
    }
}


private fun scoreLabel(value: Double): String = java.text.NumberFormat.getNumberInstance(Locale("es", "PE")).apply { maximumFractionDigits = 2 }.format(value)

@Composable private fun ProfileContestCard(attempts: List<ContestAttempt>, loadReview: (Long) -> List<ContestAnswer>) {
    val best = attempts.sortedWith(compareByDescending<ContestAttempt> { it.score }.thenBy { it.seconds ?: Long.MAX_VALUE }.thenBy { it.id }).first()
    var expanded by rememberSaveable(best.contestId) { mutableStateOf(false) }
    SmartPanel {
        Text(best.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(best.area, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${scoreLabel(best.score)} pts", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text("${attempts.size} intento(s) finalizado(s) · Mejor tiempo asociado: ${best.seconds?.let { "$it s" } ?: "—"}", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Text(if (expanded) "Ocultar historial" else "Ver historial de intentos")
        }
        if (expanded) attempts.forEach { attempt -> key(attempt.id) {
            HorizontalDivider()
            Text("Intento ${attempt.number} · ${scoreLabel(attempt.score)} pts", fontWeight = FontWeight.Bold)
            Text("${smartDate(attempt.date)} · ${attempt.seconds?.let { "$it s" } ?: "—"}", style = MaterialTheme.typography.bodySmall)
            ProfileContestReview(attempt.id, loadReview)
        } }
    }
}

@Composable private fun ProfileContestReview(id: Long, loadReview: (Long) -> List<ContestAnswer>) {
    val scope = rememberCoroutineScope()
    var review by remember(id) { mutableStateOf<List<ContestAnswer>?>(null) }
    var expanded by remember(id) { mutableStateOf(false) }
    var busy by remember(id) { mutableStateOf(false) }
    var error by remember(id) { mutableStateOf("") }
    OutlinedButton(onClick = {
        if (expanded) expanded = false else {
            expanded = true
            if (review == null) {
                busy = true; error = ""
                scope.launch {
                    try { review = withContext(Dispatchers.IO) { loadReview(id) } }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { error = e.localizedMessage ?: "No se pudo cargar el intento." }
                    finally { busy = false }
                }
            }
        }
    }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (expanded) "Ocultar respuestas" else "Revisar mis respuestas") }
    if (expanded) {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(error + " Cierra y vuelve a abrir la revisión.", color = MaterialTheme.colorScheme.error)
        if (review?.isEmpty() == true) Text("No hay detalle disponible.")
        review.orEmpty().forEach { answer ->
            Text(academicText(answer.question), fontWeight = FontWeight.Bold)
            Text(if (answer.chosen.isBlank()) "Sin respuesta válida." else if (answer.correct) "Correcta · Elegiste: ${answer.chosen}" else "Incorrecta · Elegiste: ${answer.chosen}",
                color = if (answer.correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
