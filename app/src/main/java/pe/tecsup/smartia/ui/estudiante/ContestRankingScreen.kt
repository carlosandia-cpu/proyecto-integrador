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

internal class ContestRankingScreen(
    private val activity: Activity,
    private val concursoId: Long,
    private val currentStudentId: Long,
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
            val res = api("/api/concursos-web/ranking/$concursoId", "GET", null)
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando ranking…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Ranking del Concurso")
            body.addView(activity.studyBanner(R.drawable.smartia_profile_banner, 134))

            val btnBack = Button(activity).apply {
                text = "← Volver a concursos"
                isAllCaps = false
                setBackgroundColor(Color.TRANSPARENT)
                setTextColor(primaryCol)
                setOnClickListener { backToContests() }
            }
            body.addView(btnBack)

            if (list.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "Aún no hay registros en el ranking de este concurso."
                    textSize = 15f
                    setTextColor(subTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            } else {
                list.forEachIndexed { index, item ->
                    val pos = item.optInt("puesto", item.optInt("posicion", index + 1))
                    val name = item.getString("estudiante")
                    val score = item.getDouble("mejorPuntaje")
                    val attempts = item.getInt("intentosRealizados")
                    val time = item.optLong("tiempo", item.optLong("tiempoSegundos", 0L))
                    val isCurrent = item.getBoolean("esMio")

                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        background = GradientDrawable().apply {
                            setColor(if (isCurrent) (if (isDarkMode) Color.parseColor("#1E3A8A") else Color.parseColor("#E8F0FE")) else cardCol)
                            cornerRadius = dp(14).toFloat()
                            setStroke(dp(if (isCurrent) 2 else 1), if (isCurrent) primaryCol else borderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                        gravity = android.view.Gravity.CENTER_VERTICAL
                    }

                    val posView = TextView(activity).apply {
                        text = "#$pos"
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(if (isCurrent) primaryCol else textCol)
                        layoutParams = LinearLayout.LayoutParams(dp(48), -2)
                    }

                    val detailsLayout = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    }
                    detailsLayout.addView(TextView(activity).apply {
                        text = name + if (isCurrent) " (Tú)" else ""
                        textSize = 16f
                        setTypeface(null, if (isCurrent) Typeface.BOLD else Typeface.NORMAL)
                        setTextColor(textCol)
                    })
                    detailsLayout.addView(TextView(activity).apply {
                        text = "${item.optString("colegio", "Sin colegio registrado")}\nIntentos: $attempts | Tiempo: ${time}s"
                        textSize = 13f
                        setTextColor(subTextCol)
                        setPadding(0, dp(2), 0, 0)
                    })

                    val scoreView = TextView(activity).apply {
                        text = "%.1f pts".format(score)
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(primaryCol)
                    }

                    card.addView(posView)
                    card.addView(detailsLayout)
                    card.addView(scoreView)
                    body.addView(card)
                }
            }

            showScreen(scroll)
        }
    }
}
