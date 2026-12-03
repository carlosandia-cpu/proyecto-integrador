package pe.tecsup.smartia.ui.estudiante

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.*
import org.json.JSONObject
import pe.tecsup.smartia.R
import pe.tecsup.smartia.ui.common.applySafeArea
import pe.tecsup.smartia.ui.common.studyBanner
import pe.tecsup.smartia.ui.common.setSystemBarIcons

internal class ContestResultScreen(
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
    private val backToContests: () -> Unit,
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

    fun show() {
        task({
            runCatching { api("/api/intentos/$intentoId/resultado", "GET", null) as? JSONObject }.getOrNull()
                ?: JSONObject()
        }, "Cargando resultado…") { rawRes ->
            val res = rawRes as? JSONObject ?: JSONObject()
            val (scroll, body) = page("Resultado del concurso")
            body.addView(activity.studyBanner(R.drawable.smartia_practice_banner, 134))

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

            val puntaje = res.optDouble("puntaje", res.optDouble("score", 0.0))
            val correctas = res.optInt("respuestasCorrectas", 0)
            val total = res.optInt("totalPreguntas", res.optInt("totalQuestions", 0))

            card.addView(TextView(activity).apply {
                text = "¡Intento finalizado!"
                textSize = 20f
                setTypeface(null, Typeface.BOLD)
                setTextColor(textCol)
                setPadding(0, 0, 0, dp(8))
            })

            card.addView(TextView(activity).apply {
                text = "Puntaje oficial: $puntaje"
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(primaryCol)
                setPadding(0, 0, 0, dp(4))
            })

            if (total > 0) {
                card.addView(TextView(activity).apply {
                    text = "Aciertos: $correctas de $total preguntas"
                    textSize = 15f
                    setTextColor(subTextCol)
                })
            }

            body.addView(card)

            val btnRanking = Button(activity).apply {
                text = "🏆 Ver Ranking"
                isAllCaps = false
                setBackgroundResource(R.drawable.smartia_button)
                setTextColor(Color.WHITE)
                minimumHeight = dp(50)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                setOnClickListener { openRanking(concursoId) }
            }
            body.addView(btnRanking)

            val btnBack = Button(activity).apply {
                text = "Volver a concursos"
                isAllCaps = false
                setBackgroundColor(Color.TRANSPARENT)
                setTextColor(primaryCol)
                minimumHeight = dp(48)
                setOnClickListener { backToContests() }
            }
            body.addView(btnBack)

            showScreen(scroll)
        }
    }
}
