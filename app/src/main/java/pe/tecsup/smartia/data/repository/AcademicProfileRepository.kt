package pe.tecsup.smartia.data.repository

import org.json.JSONArray
import org.json.JSONObject

internal data class AcademicMetric(
    val label: String, val percent: Double, val area: String, val topicId: Long,
    val total: Int, val correct: Int, val incorrect: Int, val unanswered: Int,
    val distinct: Int, val diagnosis: String
)
internal data class AcademicProfile(val areas: List<AcademicMetric>, val topics: List<AcademicMetric>) {
    val total get() = areas.sumOf { it.total }
    val correct get() = areas.sumOf { it.correct }
    val incorrect get() = areas.sumOf { it.incorrect }
    val unanswered get() = areas.sumOf { it.unanswered }
    val percent get() = if (total > 0) correct * 100.0 / total else 0.0
}
internal data class OfficialGrade(val id: Long, val title: String, val area: String, val section: String, val score: String, val maximum: String)
internal data class ContestAttempt(val id: Long, val contestId: Long, val title: String, val area: String,
    val number: Int, val score: Double, val date: String, val seconds: Long?)
internal data class ContestAnswer(val question: String, val chosen: String, val correct: Boolean)
internal data class AiPracticeRecord(val topic: String, val level: String, val date: String, val correct: Int, val answered: Int, val total: Int)

/** Lecturas del servidor autenticado, ejecutadas fuera del hilo de UI por el ViewModel. */
internal class AcademicProfileRepository(private val get: (String) -> Any) {
    fun load(studentId: Long): AcademicProfile {
        require(studentId > 0) { "Inicia sesión como estudiante." }
        val response = get("/api/estudiantes/$studentId/diagnostico") as JSONObject
        return AcademicProfile(metrics(response.getJSONArray("areas"), "area"), metrics(response.getJSONArray("temas"), "tema"))
    }
    fun officialGrades(): List<OfficialGrade> = rows(get("/api/evaluaciones/estudiante") as JSONArray)
        .filter { it.optBoolean("entregada") || it.text("entregada") == "1" }
        .map { e ->
            val grade = e.text("grado")
            val section = listOf(e.text("nivel"), if (grade.isBlank()) "" else "$grade.º", e.text("letra")).filter { it.isNotBlank() }.joinToString(" ")
            OfficialGrade(e.getLong("idEvaluacion"), e.text("titulo"), e.text("area"), section, e.text("puntaje"), e.text("maximo"))
        }
    fun aiHistory(): List<AiPracticeRecord> = rows(get("/api/kairos-ia/historial") as JSONArray).map { h ->
        AiPracticeRecord(h.text("tema"), h.text("dificultad"), h.text("fecha").take(10), h.getInt("aciertos"), h.getInt("respondidas"), h.getInt("total"))
    }
    fun contests(): List<ContestAttempt> = rows(get("/api/kairos/refuerzos/concursos") as JSONArray).map { r ->
        ContestAttempt(r.getLong("idIntento"), r.getLong("idConcurso"), r.text("titulo"), r.text("area"),
            r.optInt("numeroIntento"), r.optDouble("puntaje", 0.0), r.text("fecha"),
            r.optLong("tiempoSegundos", -1L).takeIf { it >= 0L })
    }
    fun contestReview(id: Long): List<ContestAnswer> = rows(get("/api/kairos/refuerzos/revision/concurso/$id") as JSONArray).map { r ->
        ContestAnswer(r.text("enunciado"), r.text("elegida"), r.optBoolean("correcta") || r.text("correcta") == "1")
    }
    private fun metrics(array: JSONArray, key: String): List<AcademicMetric> = rows(array).map { item ->
        val raw = item.optDouble("porcentajeAciertos", 0.0)
        AcademicMetric(item.text(key).ifBlank { "Sin nombre" }, if (raw.isFinite()) raw.coerceIn(0.0, 100.0) else 0.0,
            item.text("area"), item.optLong("idTema"), item.getInt("totalPreguntas"), item.getInt("correctas"),
            item.getInt("incorrectas"), item.optInt("sinResponder"), item.optInt("preguntasDistintas"), item.text("diagnostico"))
    }
    private fun rows(array: JSONArray): List<JSONObject> = (0 until array.length()).map { array.getJSONObject(it) }
    private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)
}
