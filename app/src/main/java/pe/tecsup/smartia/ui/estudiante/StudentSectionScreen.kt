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

internal class StudentSectionScreen(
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

    fun show() {
        task({ Pair(api("/api/escuela/mis-secciones", "GET", null) as org.json.JSONArray,
            api("/api/escuela/mis-solicitudes", "GET", null) as org.json.JSONArray) }, "Cargando escuela…") { raw ->
            val pair = raw as Pair<*, *>
            val sections = pair.first as org.json.JSONArray; val requests = pair.second as org.json.JSONArray
            val (scroll, body) = page("Mi escuela")
            fun label(value: String, heading: Boolean = false) { body.addView(TextView(activity).apply {
                text = value; textSize = if (heading) 21f else 16f; setTextColor(textCol)
                if (heading) setTypeface(null, Typeface.BOLD); setPadding(0, dp(8), 0, dp(10))
            }) }
            fun button(value: String, action: () -> Unit) { body.addView(Button(activity).apply {
                text = value; isAllCaps = false; setTextColor(Color.WHITE); setBackgroundResource(R.drawable.smartia_button)
                minimumHeight = dp(48); setOnClickListener { action() }
            }) }
            fun info(item: JSONObject) = "${item.optString("institucion")} · ${item.optString("nivel")} ${item.optInt("grado")}.º ${item.optString("letra")} (${item.optInt("anio")})"
            label("Mi escuela", true); button("Volver al inicio", backToHome); button("Actualizar") { show() }
            label("Mis secciones (${sections.length()})", true)
            if (sections.length() == 0) label("Aún no tienes una matrícula aprobada.")
            for (i in 0 until sections.length()) label(info(sections.getJSONObject(i)))
            label("Mis solicitudes (${requests.length()})", true)
            if (requests.length() == 0) label("No has enviado solicitudes.")
            for (i in 0 until requests.length()) { val item = requests.getJSONObject(i); label(info(item) + "\nEstado: " + item.optString("estado")) }
            label("Solicitar matrícula", true); label("Utiliza el código de invitación que te entregó tu docente. La matrícula requiere su aprobación.")
            val code = EditText(activity).apply { hint = "Código de invitación"; setTextColor(textCol); setHintTextColor(subTextCol); setSingleLine(true); filters = arrayOf(android.text.InputFilter.LengthFilter(16)); body.addView(this) }
            button("Solicitar ingreso") {
                val value = code.text.toString().trim().uppercase(java.util.Locale.ROOT)
                if (value.isBlank()) Toast.makeText(activity, "Ingresa el código.", Toast.LENGTH_SHORT).show()
                else task({ api("/api/escuela/solicitudes", "POST", JSONObject().put("codigoInvitacion", value)) }, "Enviando solicitud…") {
                    Toast.makeText(activity, "Solicitud enviada.", Toast.LENGTH_SHORT).show(); show()
                }
            }
            showScreen(scroll)
        }
    }
}
