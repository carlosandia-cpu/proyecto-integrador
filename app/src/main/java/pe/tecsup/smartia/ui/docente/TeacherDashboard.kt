package pe.tecsup.smartia.ui.docente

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
import pe.tecsup.smartia.ui.navigation.TeacherTab
import pe.tecsup.smartia.ui.navigation.teacherNavigation

private fun JSONArray.rows(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

internal class TeacherDashboard(
    private val activity: Activity,
    private val name: String,
    private val isDarkMode: Boolean,
    private val bgCol: Int,
    private val cardCol: Int,
    private val textCol: Int,
    private val subTextCol: Int,
    private val primaryCol: Int,
    private val borderCol: Int,
    private val task: (() -> Any, String, (Any) -> Unit) -> Unit,
    private val api: (String, String, JSONObject?) -> Any,
    private val logout: () -> Unit,
    private val showScreen: (View) -> Unit,
    private val refresh: () -> Unit,
    private val updateTheme: (String) -> Unit
) {
    private val prefs = activity.getPreferences(Activity.MODE_PRIVATE)
    private val effectiveDarkMode: Boolean
        get() {
            val mode = prefs.getString("tema", "system") ?: "system"
            return when (mode) {
                "oscuro" -> true
                "claro" -> false
                else -> (activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
        }
    private val effectiveBgCol get() = if (effectiveDarkMode) Color.parseColor("#101724") else Color.parseColor("#F2F5FB")
    private val effectiveCardCol get() = if (effectiveDarkMode) Color.parseColor("#1B2638") else Color.parseColor("#FFFFFF")
    private val effectiveTextCol get() = if (effectiveDarkMode) Color.parseColor("#EAF0FA") else Color.parseColor("#14213A")
    private val effectiveSubTextCol get() = if (effectiveDarkMode) Color.parseColor("#94A3B8") else Color.parseColor("#52627B")
    private val effectivePrimaryCol get() = if (effectiveDarkMode) Color.parseColor("#8CAEFF") else Color.parseColor("#2456D3")
    private val effectiveBorderCol get() = if (effectiveDarkMode) Color.parseColor("#2D3748") else Color.parseColor("#DDEEF2")

    private fun dp(n: Int) = (activity.resources.displayMetrics.density * n).toInt()

    private fun page(title: String, showBack: Boolean = true, backText: String = "← Volver", onBack: () -> Unit = {}): Pair<ScrollView, LinearLayout> {
        val scroll = ScrollView(activity).apply {
            setBackgroundColor(effectiveBgCol)
            activity.window.statusBarColor = effectiveBgCol
            activity.window.navigationBarColor = effectiveBgCol
            activity.window.setSystemBarIcons(darkIcons = !effectiveDarkMode)
            applySafeArea()
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
        }
        scroll.addView(body)

        if (showBack) {
            val btnBack = Button(activity).apply {
                text = backText
                isAllCaps = false
                setBackgroundColor(Color.TRANSPARENT)
                setTextColor(effectivePrimaryCol)
                textSize = 14f
                minimumHeight = dp(40)
                setPadding(0, 0, dp(12), 0)
                setOnClickListener { onBack() }
            }
            body.addView(btnBack)

            body.addView(TextView(activity).apply {
                text = title
                textSize = 28f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectiveTextCol)
                setPadding(0, dp(4), 0, dp(16))
            })
        } else {
            val headerRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(16))
            }
            headerRow.addView(TextView(activity).apply {
                text = title
                textSize = 28f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectiveTextCol)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            val btnProfile = Button(activity).apply {
                text = "👤"
                textSize = 22f
                setBackgroundColor(Color.TRANSPARENT)
                minimumHeight = dp(48)
                setOnClickListener { showProfile() }
            }
            headerRow.addView(btnProfile)
            body.addView(headerRow)
        }

        return Pair(scroll, body)
    }

    private fun showTeacherScreen(scroll: ScrollView, tab: TeacherTab) {
        scroll.applySafeArea()
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(effectiveCardCol)
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(activity.teacherNavigation(tab, effectiveDarkMode, effectiveCardCol, effectiveSubTextCol, effectivePrimaryCol) { destination ->
                when (destination) {
                    TeacherTab.HOME -> showHome()
                    TeacherTab.SECCIONES -> showSecciones()
                    TeacherTab.ESTUDIANTES -> showEstudiantes()
                    TeacherTab.EVALUACIONES -> showEvaluaciones()
                    TeacherTab.PROFILE -> showProfile()
                }
            }, LinearLayout.LayoutParams(-1, -2))
            applySafeArea(consume = true)
        }
        showScreen(root)
        root.requestApplyInsets()
    }

    fun showProfile() {
        val (scroll, body) = page("Mi perfil", showBack = false)

        val userCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(effectiveCardCol)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), effectiveBorderCol)
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
        }
        userCard.addView(TextView(activity).apply {
            text = name
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(effectiveTextCol)
        })
        userCard.addView(TextView(activity).apply {
            text = "Rol: Docente"
            textSize = 14f
            setTextColor(effectiveSubTextCol)
            setPadding(0, dp(4), 0, 0)
        })
        body.addView(userCard)

        body.addView(TextView(activity).apply {
            text = "Apariencia"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(effectiveTextCol)
            setPadding(0, 0, 0, dp(12))
        })

        val currentTheme = prefs.getString("tema", "system") ?: "system"

        fun themeOptionCard(title: String, modeValue: String) {
            val selected = currentTheme == modeValue
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable().apply {
                    setColor(effectiveCardCol)
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(if (selected) 2 else 1), if (selected) effectivePrimaryCol else effectiveBorderCol)
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                isClickable = true
                setOnClickListener {
                    prefs.edit().putString("tema", modeValue).apply()
                    updateTheme(modeValue)
                    refresh()
                    showProfile()
                }
            }
            card.addView(TextView(activity).apply {
                text = (if (selected) "✓ " else "   ") + title
                textSize = 16f
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(effectiveTextCol)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            body.addView(card)
        }

        themeOptionCard("Sistema (Predeterminado)", "system")
        themeOptionCard("Claro", "claro")
        themeOptionCard("Oscuro", "oscuro")

        body.addView(TextView(activity).apply {
            text = "Sesión"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(effectiveTextCol)
            setPadding(0, dp(24), 0, dp(12))
        })

        val btnLogout = Button(activity).apply {
            text = "Cerrar sesión"
            isAllCaps = false
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.rgb(151, 43, 38))
            minimumHeight = dp(48)
            setOnClickListener {
                android.app.AlertDialog.Builder(activity)
                    .setTitle("Cerrar sesión")
                    .setMessage("¿Estás seguro de que deseas cerrar sesión?")
                    .setPositiveButton("Sí") { _, _ ->
                        logout()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
        }
        body.addView(btnLogout)

        showTeacherScreen(scroll, TeacherTab.PROFILE)
    }

    fun showHome() {
        val (scroll, body) = page("Panel Docente", showBack = false)
        body.addView(activity.studyBanner(R.drawable.smartia_home_banner, 130))

        // Prominent Creation CTA Card
        val createCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2456D3"))
                cornerRadius = dp(18).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12); bottomMargin = dp(16) }
        }
        createCard.addView(TextView(activity).apply {
            text = "Crear nueva evaluación"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        createCard.addView(TextView(activity).apply {
            text = "Diseña cuestionarios y exámenes interactivos para tus estudiantes."
            textSize = 14f
            setTextColor(Color.rgb(218, 232, 255))
            setPadding(0, dp(4), 0, dp(12))
        })
        val btnCreateCta = Button(activity).apply {
            text = "+ Crear evaluación"
            isAllCaps = false
            setBackgroundResource(R.drawable.smartia_button)
            setTextColor(Color.WHITE)
            minimumHeight = dp(46)
            setOnClickListener { showCrearEvaluacion() }
        }
        createCard.addView(btnCreateCta)
        body.addView(createCard)

        body.addView(TextView(activity).apply {
            text = "Accesos rápidos"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(effectiveTextCol)
            setPadding(0, dp(4), 0, dp(10))
        })

        fun shortcutCard(emoji: String, title: String, desc: String, onClick: () -> Unit) {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable().apply {
                    setColor(effectiveCardCol)
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), effectiveBorderCol)
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                isClickable = true
                setOnClickListener { onClick() }
            }
            card.addView(TextView(activity).apply {
                text = emoji
                textSize = 24f
                setPadding(0, 0, dp(14), 0)
            })
            val info = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            info.addView(TextView(activity).apply {
                text = title
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectiveTextCol)
            })
            info.addView(TextView(activity).apply {
                text = desc
                textSize = 13f
                setTextColor(effectiveSubTextCol)
                setPadding(0, dp(2), 0, 0)
            })
            card.addView(info)
            card.addView(TextView(activity).apply {
                text = "›"
                textSize = 20f
                setTextColor(effectiveSubTextCol)
            })
            body.addView(card)
        }

        shortcutCard("📚", "Mis secciones", "Gestiona tus secciones, estudiantes matriculados y solicitudes de ingreso", ::showSecciones)
        shortcutCard("👥", "Mis estudiantes", "Consulta el rendimiento y diagnóstico académico de tus estudiantes", ::showEstudiantes)
        shortcutCard("📝", "Evaluaciones", "Crea, publica y evalúa cuestionarios y exámenes", ::showEvaluaciones)

        showTeacherScreen(scroll, TeacherTab.HOME)
    }

    fun showSecciones() {
        task({
            val res = api("/api/escuela/docente/secciones", "GET", null)
            if (res is JSONArray) res.rows() else if (res is JSONObject && res.has("secciones")) res.getJSONArray("secciones").rows() else emptyList<JSONObject>()
        }, "Cargando secciones…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Mis secciones", showBack = true, backText = "← Volver al panel") { showHome() }

            if (list.isEmpty()) {
                val emptyCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18), dp(20), dp(18), dp(20))
                    background = GradientDrawable().apply {
                        setColor(effectiveCardCol)
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), effectiveBorderCol)
                    }
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
                }
                emptyCard.addView(TextView(activity).apply {
                    text = "No tienes secciones asignadas"
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(effectiveTextCol)
                })
                emptyCard.addView(TextView(activity).apply {
                    text = "Tus secciones académicas aparecerán aquí cuando sean asignadas por la institución o el administrador. Como docente, aquí podrás supervisar el progreso de tus grupos, aprobar solicitudes de ingreso de nuevos estudiantes y revisar el rendimiento general."
                    textSize = 14f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(4), 0, 0)
                })
                body.addView(emptyCard)
            } else {
                list.forEach { sec ->
                    val id = sec.optLong("idSeccion", sec.optLong("id", 0L))
                    val nombre = sec.optString("nombre", sec.optString("codigo", "Sección"))
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(16), dp(16), dp(16), dp(16))
                        background = GradientDrawable().apply {
                            setColor(effectiveCardCol)
                            cornerRadius = dp(14).toFloat()
                            setStroke(dp(1), effectiveBorderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
                        isClickable = true
                        setOnClickListener { showSeccionDetalle(id, nombre) }
                    }
                    card.addView(TextView(activity).apply {
                        text = nombre
                        textSize = 17f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                    })
                    if (sec.has("institucion") || sec.has("curso") || sec.has("grado")) {
                        val inst = sec.optString("institucion", sec.optString("nombreInstitucion", ""))
                        val curso = sec.optString("curso", sec.optString("materia", ""))
                        val grado = sec.optString("grado", "")
                        val details = listOf(inst, grado, curso).filter { it.isNotBlank() }.joinToString(" • ")
                        if (details.isNotBlank()) {
                            card.addView(TextView(activity).apply {
                                text = details
                                textSize = 14f
                                setTextColor(effectiveSubTextCol)
                                setPadding(0, dp(4), 0, 0)
                            })
                        }
                    }
                    body.addView(card)
                }
            }
            showTeacherScreen(scroll, TeacherTab.SECCIONES)
        }
    }

    private fun showSeccionDetalle(seccionId: Long, seccionNombre: String) {
        task({
            val detail = JSONObject()
            val estudiantes = (api("/api/escuela/docente/secciones/$seccionId/estudiantes", "GET", null) as JSONArray).rows()
            val solicitudes = (api("/api/escuela/docente/secciones/$seccionId/solicitudes", "GET", null) as JSONArray).rows().filter { it.optString("estado") == "PENDIENTE" }
            Triple(detail, estudiantes, solicitudes)
        }, "Cargando detalle de sección…") { rawTriple ->
            @Suppress("UNCHECKED_CAST")
            val triple = rawTriple as Triple<JSONObject, List<JSONObject>, List<JSONObject>>
            val estudiantes = triple.second
            val solicitudes = triple.third

            val (scroll, body) = page(seccionNombre, showBack = true, backText = "← Volver a secciones") { showSecciones() }

            // Solicitudes pendientes
            body.addView(TextView(activity).apply {
                text = "Solicitudes pendientes (${solicitudes.size})"
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectiveTextCol)
                setPadding(0, dp(12), 0, dp(8))
            })
            if (solicitudes.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay solicitudes pendientes en esta sección. Las solicitudes de inscripción de nuevos estudiantes aparecerán aquí para que puedas aprobarlas o rechazarlas."
                    textSize = 14f
                    setTextColor(effectiveSubTextCol)
                })
            } else {
                solicitudes.forEach { sol ->
                    val solId = sol.optLong("idSolicitud", sol.optLong("id", 0L))
                    val estName = listOf(sol.optString("nombre"), sol.optString("apellidos")).joinToString(" ").trim().ifBlank { "Estudiante" }
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = GradientDrawable().apply {
                            setColor(effectiveCardCol)
                            cornerRadius = dp(12).toFloat()
                            setStroke(dp(1), effectiveBorderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                    }
                    card.addView(TextView(activity).apply {
                        text = estName
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                    })
                    val btnRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(0, dp(8), 0, 0)
                    }
                    val btnApprove = Button(activity).apply {
                        text = "Aprobar"
                        isAllCaps = false
                        setTextColor(Color.WHITE)
                        setBackgroundColor(Color.parseColor("#16A34A"))
                        setOnClickListener {
                            task({ api("/api/escuela/docente/solicitudes/$solId/resolver", "POST", JSONObject().put("aprobar", true)) }, "Aprobando solicitud...") {
                                showSeccionDetalle(seccionId, seccionNombre)
                            }
                        }
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) }
                    }
                    val btnReject = Button(activity).apply {
                        text = "Rechazar"
                        isAllCaps = false
                        setTextColor(Color.WHITE)
                        setBackgroundColor(Color.parseColor("#DC2626"))
                        setOnClickListener {
                            task({ api("/api/escuela/docente/solicitudes/$solId/resolver", "POST", JSONObject().put("aprobar", false)) }, "Rechazando solicitud...") {
                                showSeccionDetalle(seccionId, seccionNombre)
                            }
                        }
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) }
                    }
                    btnRow.addView(btnApprove)
                    btnRow.addView(btnReject)
                    card.addView(btnRow)
                    body.addView(card)
                }
            }

            // Estudiantes matriculados
            body.addView(TextView(activity).apply {
                text = "Estudiantes matriculados (${estudiantes.size})"
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectiveTextCol)
                setPadding(0, dp(20), 0, dp(8))
            })
            if (estudiantes.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay estudiantes matriculados en esta sección."
                    textSize = 14f
                    setTextColor(effectiveSubTextCol)
                })
            } else {
                estudiantes.forEach { est ->
                    val estId = est.optLong("idEstudiante", est.optLong("id", 0L))
                    val estName = est.optString("nombre", "Estudiante")
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = GradientDrawable().apply {
                            setColor(effectiveCardCol)
                            cornerRadius = dp(12).toFloat()
                            setStroke(dp(1), effectiveBorderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                        isClickable = true
                        setOnClickListener { showEstudianteDiagnostico(estId, estName) }
                    }
                    card.addView(TextView(activity).apply {
                        text = estName
                        textSize = 16f
                        setTextColor(effectiveTextCol)
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    })
                    card.addView(TextView(activity).apply {
                        text = "›"
                        textSize = 20f
                        setTextColor(effectiveSubTextCol)
                    })
                    body.addView(card)
                }
            }

            scroll.applySafeArea()
            showScreen(scroll)
            scroll.requestApplyInsets()
        }
    }

    fun showEstudiantes() {
        task({
            val res = api("/api/escuela/docente/estudiantes", "GET", null)
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando estudiantes…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Mis estudiantes", showBack = true, backText = "← Volver al panel") { showHome() }

            if (list.isEmpty()) {
                val emptyCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18), dp(20), dp(18), dp(20))
                    background = GradientDrawable().apply {
                        setColor(effectiveCardCol)
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), effectiveBorderCol)
                    }
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
                }
                emptyCard.addView(TextView(activity).apply {
                    text = "No hay estudiantes asignados"
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(effectiveTextCol)
                })
                emptyCard.addView(TextView(activity).apply {
                    text = "Los estudiantes matriculados en tus secciones aparecerán aquí para consultar su diagnóstico y rendimiento detallado por área y tema."
                    textSize = 14f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(4), 0, 0)
                })
                body.addView(emptyCard)
            } else {
                list.forEach { est ->
                    val id = est.optLong("idEstudiante", est.optLong("id", 0L))
                    val nombre = est.optString("nombre", "Estudiante")
                    val email = est.optString("correo", est.optString("email", ""))
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        background = GradientDrawable().apply {
                            setColor(effectiveCardCol)
                            cornerRadius = dp(14).toFloat()
                            setStroke(dp(1), effectiveBorderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                        isClickable = true
                        setOnClickListener { showEstudianteDiagnostico(id, nombre) }
                    }
                    val infoLayout = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    }
                    infoLayout.addView(TextView(activity).apply {
                        text = nombre
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                    })
                    if (email.isNotEmpty()) {
                        infoLayout.addView(TextView(activity).apply {
                            text = email
                            textSize = 14f
                            setTextColor(effectiveSubTextCol)
                        })
                    }
                    card.addView(infoLayout)
                    card.addView(TextView(activity).apply {
                        text = "›"
                        textSize = 22f
                        setTextColor(effectiveSubTextCol)
                    })
                    body.addView(card)
                }
            }
            showTeacherScreen(scroll, TeacherTab.ESTUDIANTES)
        }
    }

    private fun showEstudianteDiagnostico(estId: Long, nombreEstudiante: String) {
        task({ api("/api/escuela/docente/estudiantes/$estId/diagnostico", "GET", null) as JSONObject }, "Cargando diagnóstico…") { rawData ->
            val data = rawData as? JSONObject ?: JSONObject()
            val (scroll, body) = page("Diagnóstico: $nombreEstudiante", showBack = true, backText = "← Volver a estudiantes") { showEstudiantes() }

            val areas = data.optJSONArray("areas")?.rows() ?: emptyList()
            val temas = data.optJSONArray("temas")?.rows() ?: emptyList()

            if (areas.isNotEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "Por área"
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(effectiveTextCol)
                    setPadding(0, dp(12), 0, dp(8))
                })
                areas.forEach { item ->
                    body.addView(createMetricCard(item.optString("area", "Área"), item.optDouble("porcentajeAciertos", 0.0)))
                }
            }
            if (temas.isNotEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "Por tema"
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(effectiveTextCol)
                    setPadding(0, dp(16), 0, dp(8))
                })
                temas.forEach { item ->
                    body.addView(createMetricCard(item.optString("tema", "Tema"), item.optDouble("porcentajeAciertos", 0.0)))
                }
            }
            if (areas.isEmpty() && temas.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "El estudiante aún no tiene registros en su diagnóstico."
                    textSize = 15f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            }
            scroll.applySafeArea()
            showScreen(scroll)
            scroll.requestApplyInsets()
        }
    }

    private fun createMetricCard(title: String, percent: Double): LinearLayout {
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(effectiveCardCol)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), effectiveBorderCol)
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        }
        val headerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        headerRow.addView(TextView(activity).apply {
            text = title
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(effectiveTextCol)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        headerRow.addView(TextView(activity).apply {
            text = "%.1f %%".format(percent)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(effectivePrimaryCol)
        })
        card.addView(headerRow)
        val pBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(8) }
            background = GradientDrawable().apply {
                setColor(effectiveBorderCol)
                cornerRadius = dp(4).toFloat()
            }
        }
        val p = percent.coerceIn(0.0, 100.0)
        if (p > 0.0) {
            pBar.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(8), p.toFloat())
                background = GradientDrawable().apply { setColor(effectivePrimaryCol); cornerRadius = dp(4).toFloat() }
            })
            pBar.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(8), (100.0 - p).toFloat())
            })
        } else {
            pBar.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(8)) })
        }
        card.addView(pBar)
        return card
    }

    fun showEvaluaciones() {
        task({
            val res = api("/api/evaluaciones/docente", "GET", null)
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando evaluaciones…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Evaluaciones", showBack = true, backText = "← Volver al panel") { showHome() }

            val btnCreate = Button(activity).apply {
                text = "+ Crear evaluación"
                isAllCaps = false
                setBackgroundResource(R.drawable.smartia_button)
                setTextColor(Color.WHITE)
                minimumHeight = dp(48)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
                setOnClickListener { showCrearEvaluacion() }
            }
            body.addView(btnCreate)

            if (list.isEmpty()) {
                val emptyCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18), dp(20), dp(18), dp(20))
                    background = GradientDrawable().apply {
                        setColor(effectiveCardCol)
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), effectiveBorderCol)
                    }
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(16) }
                }
                emptyCard.addView(TextView(activity).apply {
                    text = "Crea tu primera evaluación"
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(effectiveTextCol)
                })
                emptyCard.addView(TextView(activity).apply {
                    text = "Aún no has creado ninguna evaluación. Diseña cuestionarios y exámenes interactivos para evaluar el aprendizaje de tus estudiantes y publícalos con un solo toque."
                    textSize = 14f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(4), 0, dp(14))
                })
                val btnCreateFirst = Button(activity).apply {
                    text = "Crear evaluación ahora"
                    isAllCaps = false
                    setBackgroundResource(R.drawable.smartia_button)
                    setTextColor(Color.WHITE)
                    minimumHeight = dp(44)
                    setOnClickListener { showCrearEvaluacion() }
                }
                emptyCard.addView(btnCreateFirst)
                body.addView(emptyCard)
            } else {
                list.forEach { eval ->
                    val id = eval.optLong("idEvaluacion", eval.optLong("id", 0L))
                    val titulo = eval.optString("titulo", "Evaluación")
                    val publicada = eval.optBoolean("publicada", false)

                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(16), dp(16), dp(16), dp(16))
                        background = GradientDrawable().apply {
                            setColor(effectiveCardCol)
                            cornerRadius = dp(14).toFloat()
                            setStroke(dp(1), effectiveBorderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
                    }
                    card.addView(TextView(activity).apply {
                        text = titulo
                        textSize = 17f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                    })
                    card.addView(TextView(activity).apply {
                        text = if (publicada) "Estado: Publicada" else "Estado: Borrador"
                        textSize = 14f
                        setTextColor(if (publicada) Color.parseColor("#16A34A") else Color.parseColor("#D97706"))
                        setPadding(0, dp(4), 0, dp(8))
                    })

                    val btnRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                    }
                    val btnPublish = Button(activity).apply {
                        text = if (publicada) "Despublicar" else "Publicar"
                        isAllCaps = false
                        setTextColor(Color.WHITE)
                        setBackgroundColor(if (publicada) Color.parseColor("#DC2626") else Color.parseColor("#16A34A"))
                        setOnClickListener {
                            task({ api("/api/evaluaciones/docente/$id/publicacion", "PUT", JSONObject().put("publicada", !publicada)) }, "Actualizando publicación...") {
                                showEvaluaciones()
                            }
                        }
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) }
                    }
                    val btnResults = Button(activity).apply {
                        text = "Resultados"
                        isAllCaps = false
                        setTextColor(Color.WHITE)
                        setBackgroundColor(effectivePrimaryCol)
                        setOnClickListener { showResultadosEvaluacion(id, titulo) }
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4) }
                    }
                    btnRow.addView(btnPublish)
                    btnRow.addView(btnResults)
                    card.addView(btnRow)
                    body.addView(card)
                }
            }
            showTeacherScreen(scroll, TeacherTab.EVALUACIONES)
        }
    }

    private fun showCrearEvaluacion() {
        val (scroll, body) = page("Crear evaluación", showBack = true, backText = "← Volver a evaluaciones") { showEvaluaciones() }

        val titleInput = EditText(activity).apply {
            hint = "Título de la evaluación"
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundResource(R.drawable.smartia_input)
            setTextColor(effectiveTextCol)
            setHintTextColor(effectiveSubTextCol)
        }
        body.addView(titleInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val descInput = EditText(activity).apply {
            hint = "Descripción / Instrucciones"
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundResource(R.drawable.smartia_input)
            setTextColor(effectiveTextCol)
            setHintTextColor(effectiveSubTextCol)
        }
        body.addView(descInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val btnSubmit = Button(activity).apply {
            text = "Guardar evaluación"
            isAllCaps = false
            setBackgroundResource(R.drawable.smartia_button)
            setTextColor(Color.WHITE)
            minimumHeight = dp(50)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) }
            setOnClickListener {
                val t = titleInput.text.toString().trim()
                val d = descInput.text.toString().trim()
                if (t.isEmpty()) {
                    Toast.makeText(activity, "Ingresa un título", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val payload = JSONObject().put("titulo", t).put("descripcion", d)
                task({ api("/api/evaluaciones/docente/formulario", "POST", payload) }, "Creando evaluación...") {
                    Toast.makeText(activity, "Evaluación creada con éxito", Toast.LENGTH_SHORT).show()
                    showEvaluaciones()
                }
            }
        }
        body.addView(btnSubmit)
        scroll.applySafeArea()
        showScreen(scroll)
        scroll.requestApplyInsets()
    }

    private fun showResultadosEvaluacion(evalId: Long, titulo: String) {
        task({
            val res = api("/api/evaluaciones/docente/$evalId/resultados", "GET", null)
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando resultados…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Resultados: $titulo", showBack = true, backText = "← Volver a evaluaciones") { showEvaluaciones() }

            if (list.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay resultados registrados para esta evaluación."
                    textSize = 15f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            } else {
                list.forEach { r ->
                    val est = r.optString("nombreEstudiante", r.optString("estudiante", "Estudiante"))
                    val puntaje = r.optDouble("puntaje", r.optDouble("nota", 0.0))
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = GradientDrawable().apply {
                            setColor(effectiveCardCol)
                            cornerRadius = dp(12).toFloat()
                            setStroke(dp(1), effectiveBorderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                    }
                    card.addView(TextView(activity).apply {
                        text = est
                        textSize = 15f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    })
                    card.addView(TextView(activity).apply {
                        text = "Puntaje: $puntaje"
                        textSize = 15f
                        setTextColor(effectivePrimaryCol)
                    })
                    body.addView(card)
                }
            }
            scroll.applySafeArea()
            showScreen(scroll)
            scroll.requestApplyInsets()
        }
    }
}
