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

internal class StudentContestsScreen(
    private val activity: Activity,
    private val studentId: Long,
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
    private val openParticipation: (Long, Long) -> Unit,
    private val openRanking: (Long) -> Unit,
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
            val res = api("/api/concursos", "GET", null)
            val list = if (res is JSONArray) res.rows() else emptyList<JSONObject>()
            // Fetch status for each contest
            list.map { concurso ->
                val idC = concurso.optLong("idConcurso", concurso.optLong("id", 0L))
                val estado = api("/api/intentos/estado/$idC", "GET", null) as JSONObject
                Pair(concurso, estado)
            }
        }, "Cargando concursos…") { rawPairs ->
            @Suppress("UNCHECKED_CAST")
            val pairs = rawPairs as? List<Pair<JSONObject, JSONObject>> ?: emptyList()
            val (scroll, body) = page("Concursos y Rankings")
            body.addView(activity.studyBanner(R.drawable.smartia_practice_banner, 134))

            val btnBack = Button(activity).apply {
                text = "← Volver al inicio"
                isAllCaps = false
                setBackgroundColor(Color.TRANSPARENT)
                setTextColor(primaryCol)
                setOnClickListener { backToHome() }
            }
            body.addView(btnBack)

            if (pairs.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay concursos disponibles en este momento."
                    textSize = 15f
                    setTextColor(subTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            } else {
                pairs.forEach { (concurso, estado) ->
                    val idConcurso = concurso.optLong("idConcurso", concurso.optLong("id", 0L))
                    val titulo = concurso.optString("titulo", "Concurso")
                    val desc = concurso.optString("descripcion", "")
                    val intentosRealizados = estado.optInt("intentosUtilizados", 0)
                    val intentosPermitidos = estado.optInt("maxIntentos", 3)
                    val idIntentoActivo = estado.optLong("idIntentoActivo", estado.optLong("idIntento", 0L))
                    val activo = estado.optBoolean("activo", true)

                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(16), dp(16), dp(16), dp(16))
                        background = GradientDrawable().apply {
                            setColor(cardCol)
                            cornerRadius = dp(14).toFloat()
                            setStroke(dp(1), borderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
                    }

                    card.addView(TextView(activity).apply {
                        text = titulo
                        textSize = 18f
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

                    val infoText = TextView(activity).apply {
                        text = "Disponibles: ${estado.optInt("intentosDisponibles", 0)} / $intentosPermitidos"
                        textSize = 13f
                        setTextColor(primaryCol)
                        setPadding(0, dp(8), 0, dp(12))
                    }
                    card.addView(infoText)

                    val buttonsRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = android.view.Gravity.CENTER_VERTICAL
                    }

                    val btnAction = Button(activity).apply {
                        text = if (idIntentoActivo > 0L) "Continuar intento" else if (estado.optBoolean("puedeParticipar")) "Participar" else "No disponible"
                        isEnabled = idIntentoActivo > 0L || estado.optBoolean("puedeParticipar")
                        isAllCaps = false
                        setBackgroundResource(R.drawable.smartia_button)
                        setTextColor(Color.WHITE)
                        minimumHeight = dp(44)
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) }
                        setOnClickListener {
                            if (idIntentoActivo > 0L) {
                                openParticipation(idIntentoActivo, idConcurso)
                            } else {
                                startNewAttempt(idConcurso)
                            }
                        }
                    }

                    val btnRank = Button(activity).apply {
                        text = "🏆 Ranking"
                        isAllCaps = false
                        setBackgroundColor(Color.TRANSPARENT)
                        setTextColor(primaryCol)
                        minimumHeight = dp(44)
                        setOnClickListener { openRanking(idConcurso) }
                    }

                    buttonsRow.addView(btnAction)
                    buttonsRow.addView(btnRank)
                    card.addView(buttonsRow)

                    body.addView(card)
                }
            }
            showScreen(scroll)
        }
    }

    private fun startNewAttempt(idConcurso: Long) {
        task({
            val payload = JSONObject().put("idConcurso", idConcurso).put("idEstudiante", studentId)
            val res = api("/api/intentos", "POST", payload) as JSONObject
            res.optLong("idIntento", res.optLong("idIntentoEvaluacion", res.optLong("id", 0L)))
        }, "Creando intento…") { intentoId ->
            val id = (intentoId as? Number)?.toLong() ?: 0L
            if (id > 0L) {
                openParticipation(id, idConcurso)
            } else {
                Toast.makeText(activity, "No se pudo iniciar el intento.", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
