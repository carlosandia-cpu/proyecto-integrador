package pe.tecsup.smartia.ui.estudiante

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import pe.tecsup.smartia.R
import pe.tecsup.smartia.ui.common.applySafeArea
import pe.tecsup.smartia.ui.common.studyBanner
import pe.tecsup.smartia.ui.common.setSystemBarIcons

private fun JSONArray.rows(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

internal class StudentEvaluationsScreen(
    private val activity: Activity,
    private val isDarkMode: Boolean,
    private val bgCol: Int,
    private val cardCol: Int,
    private val textCol: Int,
    private val subTextCol: Int,
    private val primaryCol: Int,
    private val borderCol: Int,
    private val task: (() -> Any, String, (Any) -> Unit) -> Unit,
    private val api: (String, String, JSONObject?) -> Any,
    private val backToHome: () -> Unit,
    private val showScreen: (View) -> Unit
) {
    private fun dp(n: Int) = (activity.resources.displayMetrics.density * n).toInt()

    private fun page(title: String): Pair<ScrollView, LinearLayout> {
        val scroll = ScrollView(activity).apply {
            setBackgroundColor(bgCol)
            activity.window.statusBarColor = bgCol
            activity.window.navigationBarColor = bgCol
            activity.window.setSystemBarIcons(darkIcons = !isDarkMode)
            applySafeArea()
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
        }
        scroll.addView(body)
        return Pair(scroll, body)
    }

    fun showList() {
        task({
            val res = api("/api/evaluaciones/estudiante", "GET", null)
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando evaluaciones…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Evaluaciones")
            body.addView(activity.studyBanner(R.drawable.smartia_practice_banner, 134))

            val btnBack = Button(activity).apply {
                text = "← Volver al inicio"
                isAllCaps = false
                setBackgroundColor(Color.TRANSPARENT)
                setTextColor(primaryCol)
                setOnClickListener { backToHome() }
            }
            body.addView(btnBack)

            if (list.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay evaluaciones disponibles en este momento."
                    textSize = 15f
                    setTextColor(subTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            } else {
                list.forEach { eval ->
                    val id = eval.optLong("idEvaluacion", eval.optLong("id", 0L))
                    val titulo = eval.optString("titulo", "Evaluación")
                    val desc = eval.optString("descripcion", "")

                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(16), dp(16), dp(16), dp(16))
                        background = GradientDrawable().apply {
                            setColor(cardCol)
                            cornerRadius = dp(14).toFloat()
                            setStroke(dp(1), borderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
                        isClickable = true
                        setOnClickListener { startEvaluation(id) }
                    }
                    card.addView(TextView(activity).apply {
                        text = titulo
                        textSize = 17f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(textCol)
                    })
                    if (desc.isNotEmpty()) {
                        card.addView(TextView(activity).apply {
                            text = desc
                            textSize = 14f
                            setTextColor(subTextCol)
                            setPadding(0, dp(4), 0, 0)
                        })
                    }
                    body.addView(card)
                }
            }
            showScreen(scroll)
        }
    }

    private fun startEvaluation(evalId: Long) {
        task({
            api("/api/evaluaciones/estudiante/$evalId/intentos", "POST", null) as JSONObject
        }, "Iniciando evaluación…") { rawIntento ->
            val intento = rawIntento as? JSONObject ?: JSONObject()
            val intentoId = intento.optLong("idIntentoEvaluacion", intento.optLong("id", 0L))
            showEvaluationQuestion(evalId, intentoId)
        }
    }

    private fun showEvaluationQuestion(evalId: Long, intentoId: Long) {
        task({
            val state = api("/api/evaluaciones/estudiante/intentos/$intentoId/estado", "GET", null) as JSONObject
            val rawQuestions = runCatching { api("/api/evaluaciones/estudiante/intentos/$intentoId/preguntas", "GET", null) }.getOrNull()
            val questions = if (rawQuestions is JSONArray) rawQuestions.rows() else emptyList<JSONObject>()
            val currentId = state.optLong("preguntaActual", -1L)
            val currentQ = questions.find { it.optLong("idPregunta") == currentId } ?: questions.firstOrNull()
            val finished = state.optBoolean("finalizado", false) || currentQ == null
            val result = if (finished) api("/api/evaluaciones/estudiante/intentos/$intentoId/finalizar", "POST", null) as JSONObject else null
            Triple(questions, currentQ, result)
        }, "Cargando pregunta…") { rawTriple ->
            @Suppress("UNCHECKED_CAST")
            val triple = rawTriple as Triple<List<JSONObject>, JSONObject?, JSONObject?>
            val questions = triple.first
            val q = triple.second
            val result = triple.third

            if (q == null || result != null) {
                val (scroll, body) = page("Resultado de evaluación")
                val card = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(24), dp(20), dp(24), dp(20))
                    background = GradientDrawable().apply {
                        setColor(cardCol)
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), borderCol)
                    }
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
                }
                val puntaje = result?.optDouble("puntaje", 0.0) ?: 0.0
                card.addView(TextView(activity).apply {
                    text = "Evaluación finalizada"
                    textSize = 20f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(textCol)
                    setPadding(0, 0, 0, dp(8))
                })
                card.addView(TextView(activity).apply {
                    text = "Puntaje obtenido: $puntaje"
                    textSize = 16f
                    setTextColor(primaryCol)
                })
                body.addView(card)

                val btnList = Button(activity).apply {
                    text = "Volver a evaluaciones"
                    isAllCaps = false
                    setBackgroundResource(R.drawable.smartia_button)
                    setTextColor(Color.WHITE)
                    minimumHeight = dp(50)
                    setOnClickListener { showList() }
                }
                body.addView(btnList)
                showScreen(scroll)
            } else {
                val (scroll, body) = page("Evaluación")
                body.addView(TextView(activity).apply {
                    text = q.getString("enunciado")
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(textCol)
                    setPadding(0, 0, 0, dp(16))
                })

                val qId = q.getLong("idPregunta")
                val rawOpciones = q.optJSONArray("opciones")
                val opciones = if (rawOpciones != null) rawOpciones.rows() else emptyList<JSONObject>()
                opciones.forEach { op ->
                    val opId = op.getLong("idOpcion")
                    val btnOp = Button(activity).apply {
                        text = op.getString("texto")
                        isAllCaps = false
                        setBackgroundResource(R.drawable.smartia_button)
                        setTextColor(Color.WHITE)
                        minimumHeight = dp(50)
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                        setOnClickListener {
                            task({
                                api("/api/evaluaciones/estudiante/intentos/$intentoId/responder", "POST", JSONObject().put("idPregunta", qId).put("idOpcion", opId))
                            }, "Enviando respuesta...") {
                                showEvaluationQuestion(evalId, intentoId)
                            }
                        }
                    }
                    body.addView(btnOp)
                }
                showScreen(scroll)
            }
        }
    }
}
