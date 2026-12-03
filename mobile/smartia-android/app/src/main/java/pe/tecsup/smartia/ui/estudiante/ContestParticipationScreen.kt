package pe.tecsup.smartia.ui.estudiante

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import pe.tecsup.smartia.R
import pe.tecsup.smartia.ui.common.applySafeArea
import pe.tecsup.smartia.ui.common.setSystemBarIcons

private fun JSONArray.rows(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

internal class ContestParticipationScreen(
    private val activity: Activity,
    private val intentoId: Long,
    private val concursoId: Long,
    private val isDarkMode: Boolean,
    private val bgCol: Int,
    private val cardCol: Int,
    private val textCol: Int,
    private val subTextCol: Int,
    private val primaryCol: Int,
    private val borderCol: Int,
    private val task: (() -> Any, String, (Any) -> Unit) -> Unit,
    private val api: (String, String, JSONObject?) -> Any,
    private val openResult: (Long, Long) -> Unit,
    private val showScreen: (View) -> Unit
) {
    private val timer = Handler(Looper.getMainLooper())
    private var isBusy = false
    private lateinit var body: LinearLayout

    private fun dp(n: Int) = (activity.resources.displayMetrics.density * n).toInt()

    private fun page(title: String): ScrollView {
        val scroll = ScrollView(activity).apply {
            setBackgroundColor(bgCol)
            activity.window.statusBarColor = bgCol
            activity.window.navigationBarColor = bgCol
            activity.window.setSystemBarIcons(darkIcons = !isDarkMode)
            applySafeArea()
        }
        body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
        }
        scroll.addView(body)
        TextView(activity).apply {
            text = title
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textCol)
            setPadding(0, 0, 0, dp(16))
            body.addView(this)
        }
        return scroll
    }

    fun start() {
        loadQuestionFlow()
    }

    private fun loadQuestionFlow() {
        if (isBusy) return
        isBusy = true
        val scroll = page("Concurso en progreso")
        
        task({
            val questions = (api("/api/intentos/$intentoId/preguntas", "GET", null) as? JSONArray)?.rows() ?: emptyList()
            val control = runCatching { api("/api/intentos/$intentoId/control/iniciar", "POST", null) as? JSONObject }.getOrNull()
                ?: runCatching { api("/api/intentos/$intentoId/control", "GET", null) as? JSONObject }.getOrNull()
                ?: JSONObject()
            Triple(questions, control, false)
        }, "Cargando pregunta…") { rawTriple ->
            isBusy = false
            @Suppress("UNCHECKED_CAST")
            val triple = rawTriple as Triple<List<JSONObject>, JSONObject, Boolean>
            val questions = triple.first
            val control = triple.second

            val currentId = control.optLong("preguntaActual", control.optLong("idPregunta", -1L))
            val currentQ = questions.find { it.optLong("idPregunta", it.optLong("id", 0L)) == currentId }
            val finished = control.optBoolean("finalizado", false) || currentQ == null || questions.isEmpty()

            if (finished) {
                finalizeAttempt()
            } else {
                renderQuestion(questions, currentQ!!, control)
            }
        }
    }

    private fun renderQuestion(questions: List<JSONObject>, q: JSONObject, control: JSONObject) {
        body.removeAllViews()
        TextView(activity).apply {
            text = "Concurso Activo"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textCol)
            setPadding(0, 0, 0, dp(12))
            body.addView(this)
        }

        val qId = q.optLong("idPregunta", q.optLong("id", 0L))
        val enunciado = q.optString("enunciado", "Pregunta")
        val rawOpciones = q.optJSONArray("opciones") ?: q.optJSONArray("options")
        val opciones = if (rawOpciones != null) rawOpciones.rows() else emptyList<JSONObject>()

        // Timers card (contest time & question time)
        val qSeconds = control.optInt("segundosPregunta", control.optInt("tiempoPregunta", 60))
        val contestSeconds = control.optInt("segundosConcurso", control.optInt("tiempoRestante", 300))

        val timerCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                setColor(cardCol)
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), borderCol)
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        }
        val tvQTimer = TextView(activity).apply {
            text = "Pregunta: ${qSeconds}s"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(primaryCol)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val tvCansTimer = TextView(activity).apply {
            text = "Total: ${contestSeconds}s"
            textSize = 14f
            setTextColor(subTextCol)
        }
        timerCard.addView(tvQTimer)
        timerCard.addView(tvCansTimer)
        body.addView(timerCard)

        // Question card
        val qCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(cardCol)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), borderCol)
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
        }
        qCard.addView(TextView(activity).apply {
            text = enunciado
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textCol)
        })
        body.addView(qCard)

        // Options
        opciones.forEach { op ->
            val opId = op.optLong("idOpcion", op.optLong("id", 0L))
            val opText = op.optString("texto", "Opción")
            val btnOp = Button(activity).apply {
                text = opText
                isAllCaps = false
                setBackgroundResource(R.drawable.smartia_button)
                setTextColor(Color.WHITE)
                minimumHeight = dp(50)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                setOnClickListener {
                    submitAnswer(qId, opId)
                }
            }
            body.addView(btnOp)
        }

        // Optional penalize button
        val btnPenalize = Button(activity).apply {
            text = "Saltar / Penalizar (-)"
            isAllCaps = false
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.rgb(151, 43, 38))
            minimumHeight = dp(44)
            setOnClickListener {
                penalizeQuestion(qId)
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        }
        body.addView(btnPenalize)

        showScreen(body.parent as View)
    }

    private fun submitAnswer(preguntaId: Long, opcionId: Long) {
        if (isBusy) return
        isBusy = true
        task({
            val payload = JSONObject().put("idPregunta", preguntaId).put("idOpcion", opcionId)
            api("/api/intentos/$intentoId/control/$preguntaId/responder", "POST", payload)
        }, "Enviando respuesta…") {
            isBusy = false
            loadQuestionFlow()
        }
    }

    private fun penalizeQuestion(preguntaId: Long) {
        if (isBusy) return
        isBusy = true
        task({
            runCatching { api("/api/intentos/$intentoId/control/$preguntaId/penalizar", "POST", null) }
        }, "Penalizando pregunta…") {
            isBusy = false
            loadQuestionFlow()
        }
    }

    private fun finalizeAttempt() {
        task({
            api("/api/intentos/$intentoId/finalizar", "POST", null)
        }, "Finalizando intento…") {
            openResult(intentoId, concursoId)
        }
    }
}
