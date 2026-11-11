package pe.tecsup.smartia.ui.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.tecsup.smartia.R

internal fun moduleIcon(label: String): Int = when (label) {
    "Prácticas", "Contenido educativo" -> R.drawable.sia_study
    "Perfil académico" -> R.drawable.sia_chart
    "KAIROS", "Kairos", "Tutor KAIROS" -> R.drawable.sia_spark
    "Concursos" -> R.drawable.sia_trophy
    "Evaluaciones", "Evaluaciones docentes", "Pruebas" -> R.drawable.sia_exam
    "Mi escuela", "Colegios", "Aulas", "Secciones" -> R.drawable.sia_school
    "Docentes", "Estudiantes", "Matrículas", "Asignaciones" -> R.drawable.sia_people
    else -> R.drawable.sia_gear
}

@Composable internal fun ModuleIcon(label: String, modifier: Modifier = Modifier) {
    Icon(painterResource(moduleIcon(label)), contentDescription = null, modifier = modifier)
}

@Composable internal fun IconTile(label: String) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { ModuleIcon(label, Modifier.size(23.dp)) }
    }
}

@Composable internal fun SmartPanel(tinted: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = if (tinted) colors.surfaceVariant else colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable internal fun SmartMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold)
        }
    }
}

@Composable internal fun SmartHeading(title: String, eyebrow: String? = null, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (eyebrow != null) Text(eyebrow, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (subtitle != null) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable internal fun SmartTag(label: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable internal fun smartNavColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
    selectedTextColor = MaterialTheme.colorScheme.onSurface,
    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)


@Composable internal fun SmartBack(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    TextButton(onClick = onClick, enabled = enabled,
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
        Icon(Icons.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(4.dp))
        Text(label.removePrefix("‹").trim(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

// Sin segmentos ni punto al final; se usa únicamente para progreso de preguntas/diagnóstico.
@Composable internal fun SmartProgress(value: Float, modifier: Modifier = Modifier) {
    val fraction = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
    Surface(modifier = modifier.fillMaxWidth().height(7.dp), shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Box(Modifier.fillMaxSize()) {
            if (fraction > 0f) Surface(Modifier.fillMaxWidth(fraction).fillMaxHeight(),
                shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary) {}
        }
    }
}

internal fun smartDate(raw: String): String {
    // Los valores sin offset se muestran tal como vienen de la BD (igual que web).
    // Solo convertimos una fecha que traiga un offset explícito.
    if (raw.isBlank()) return "—"
    return runCatching {
        java.time.OffsetDateTime.parse(raw.replace(' ', 'T')).atZoneSameInstant(java.time.ZoneId.of("America/Lima"))
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }.getOrElse { raw.replace('T', ' ').take(16) }
}

internal fun jsonCorrect(row: org.json.JSONObject): Boolean = row.optBoolean("correcta") || row.optString("correcta") == "1"


@Composable internal fun SmartSupportImage(bitmap: android.graphics.Bitmap, description: String) {
    var enlarged by remember(bitmap) { mutableStateOf(false) }
    Image(bitmap.asImageBitmap(), description, Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 300.dp)
        .clickable { enlarged = true }, contentScale = ContentScale.Fit)
    TextButton(onClick = { enlarged = true }, modifier = Modifier.fillMaxWidth()) { Text("Ampliar imagen") }
    if (enlarged) Dialog(onDismissRequest = { enlarged = false }) {
        SmartPanel {
            Image(bitmap.asImageBitmap(), description, Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 460.dp), contentScale = ContentScale.Fit)
            OutlinedButton(onClick = { enlarged = false }, modifier = Modifier.fillMaxWidth()) { Text("Cerrar imagen") }
        }
    }
}
