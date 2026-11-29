package pe.tecsup.smartia.ui.admin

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
import pe.tecsup.smartia.ui.navigation.AdminTab
import pe.tecsup.smartia.ui.navigation.adminNavigation

private fun JSONArray.rows(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

internal class AdminDashboard(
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

    private fun showAdminScreen(scroll: ScrollView, tab: AdminTab) {
        scroll.applySafeArea()
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(effectiveCardCol)
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(activity.adminNavigation(tab, effectiveDarkMode, effectiveCardCol, effectiveSubTextCol, effectivePrimaryCol) { destination ->
                when (destination) {
                    AdminTab.HOME -> showHome()
                    AdminTab.GESTION -> showGestion()
                    AdminTab.PROFILE -> showProfile()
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
            text = "Rol: Administrador"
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

        showAdminScreen(scroll, AdminTab.PROFILE)
    }

    fun showHome() {
        task({
            val resumen = runCatching { api("/api/admin/resumen", "GET", null) as? JSONObject }.getOrNull() ?: JSONObject()
            val cuentasCount = runCatching {
                val cuentas = api("/api/admin/usuarios", "GET", null)
                if (cuentas is JSONArray) cuentas.length() else 0
            }.getOrElse {
                runCatching {
                    val usuarios = api("/api/admin/usuarios", "GET", null)
                    if (usuarios is JSONArray) usuarios.length() else 0
                }.getOrDefault(0)
            }
            Pair(resumen, cuentasCount)
        }, "Cargando panel de administración…") { rawResult ->
            @Suppress("UNCHECKED_CAST")
            val pair = rawResult as Pair<JSONObject, Int>
            val data = pair.first
            val cuentasCount = pair.second

            val (scroll, body) = page("Panel Administrador", showBack = false)
            body.addView(activity.studyBanner(R.drawable.smartia_home_banner, 130))

            // Summary Stats at the top
            body.addView(TextView(activity).apply {
                text = "Métricas globales"
                textSize = 20f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectiveTextCol)
                setPadding(0, dp(12), 0, dp(10))
            })

            val rawUsr = listOf(
                data.optInt("totalUsuarios", -1),
                data.optInt("usuarios", -1),
                data.optInt("total", -1),
                data.optInt("totalCuentas", -1)
            ).firstOrNull { it >= 0 } ?: -1
            val totalUsr = if (rawUsr > 0) rawUsr else if (cuentasCount > 0) cuentasCount else rawUsr.coerceAtLeast(0)

            val totalEst = listOf(data.optInt("totalEstudiantes", -1), data.optInt("estudiantes", -1)).firstOrNull { it >= 0 }?.takeIf { it >= 0 } ?: 0
            val totalDoc = listOf(data.optInt("totalDocentes", -1), data.optInt("docentes", -1)).firstOrNull { it >= 0 }?.takeIf { it >= 0 } ?: 0
            val totalSec = listOf(data.optInt("totalSecciones", -1), data.optInt("secciones", -1)).firstOrNull { it >= 0 }?.takeIf { it >= 0 } ?: 0
            val totalInst = listOf(data.optInt("totalInstituciones", -1), data.optInt("instituciones", -1)).firstOrNull { it >= 0 }?.takeIf { it >= 0 } ?: 0

            val statsGrid = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
            }
            fun addStatRow(label1: String, val1: String, label2: String, val2: String) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
                }
                fun statBox(label: String, value: String): LinearLayout {
                    val box = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        background = GradientDrawable().apply {
                            setColor(effectiveCardCol)
                            cornerRadius = dp(12).toFloat()
                            setStroke(dp(1), effectiveBorderCol)
                        }
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    }
                    box.addView(TextView(activity).apply {
                        text = value
                        textSize = 22f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectivePrimaryCol)
                    })
                    box.addView(TextView(activity).apply {
                        text = label
                        textSize = 13f
                        setTextColor(effectiveSubTextCol)
                        setPadding(0, dp(2), 0, 0)
                    })
                    return box
                }
                row.addView(statBox(label1, val1), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
                row.addView(statBox(label2, val2), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
                statsGrid.addView(row)
            }

            addStatRow("Usuarios", totalUsr.toString(), "Estudiantes", totalEst.toString())
            addStatRow("Docentes", totalDoc.toString(), "Secciones", totalSec.toString())
            
            val singleRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
            }
            val instBox = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = GradientDrawable().apply {
                    setColor(effectiveCardCol)
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), effectiveBorderCol)
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2)
            }
            instBox.addView(TextView(activity).apply {
                text = totalInst.toString()
                textSize = 22f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectivePrimaryCol)
            })
            instBox.addView(TextView(activity).apply {
                text = "Instituciones"
                textSize = 13f
                setTextColor(effectiveSubTextCol)
                setPadding(0, dp(2), 0, 0)
            })
            singleRow.addView(instBox, LinearLayout.LayoutParams(-1, -2))
            statsGrid.addView(singleRow)
            body.addView(statsGrid)

            // Shortcut Cards for Admin
            body.addView(TextView(activity).apply {
                text = "Accesos rápidos"
                textSize = 20f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectiveTextCol)
                setPadding(0, dp(8), 0, dp(10))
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

            shortcutCard("🏢", "Instituciones", "Administra las instituciones educativas registradas", ::showInstituciones)
            shortcutCard("📚", "Secciones", "Visualiza y administra las secciones académicas", ::showSecciones)
            shortcutCard("👥", "Cuentas", "Gestiona cuentas de usuarios, estudiantes y docentes", ::showCuentas)
            shortcutCard("🔗", "Asignaciones", "Gestiona asignaciones de docentes a secciones y cursos", ::showAsignaciones)

            showAdminScreen(scroll, AdminTab.HOME)
        }
    }

    fun showGestion() {
        val (scroll, body) = page("Gestión del sistema", showBack = false)

        body.addView(TextView(activity).apply {
            text = "Módulos de administración"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(effectiveTextCol)
            setPadding(0, dp(4), 0, dp(12))
        })

        fun menuCard(title: String, desc: String, onClick: () -> Unit) {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = GradientDrawable().apply {
                    setColor(effectiveCardCol)
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), effectiveBorderCol)
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
                isClickable = true
                setOnClickListener { onClick() }
            }
            card.addView(TextView(activity).apply {
                text = title
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(effectiveTextCol)
            })
            card.addView(TextView(activity).apply {
                text = desc
                textSize = 14f
                setTextColor(effectiveSubTextCol)
                setPadding(0, dp(4), 0, 0)
            })
            body.addView(card)
        }

        menuCard("Resumen general", "Estadísticas y métricas globales detalladas del sistema.", ::showResumen)
        menuCard("Instituciones", "Administra las instituciones educativas registradas.", ::showInstituciones)
        menuCard("Secciones", "Visualiza y administra las secciones académicas con detalle.", ::showSecciones)
        menuCard("Cuentas", "Gestiona cuentas de usuarios, estudiantes, docentes y administradores.", ::showCuentas)
        menuCard("Asignaciones", "Gestiona asignaciones de docentes a secciones y cursos.", ::showAsignaciones)

        showAdminScreen(scroll, AdminTab.GESTION)
    }

    private fun showResumen() {
        task({
            val res = api("/api/admin/resumen", "GET", null)
            val json = if (res is JSONObject) res else JSONObject()
            val cuentasCount = runCatching {
                val cuentas = api("/api/admin/usuarios", "GET", null)
                if (cuentas is JSONArray) cuentas.length() else 0
            }.getOrElse { 0 }
            Pair(json, cuentasCount)
        }, "Cargando resumen…") { rawPair ->
            @Suppress("UNCHECKED_CAST")
            val pair = rawPair as Pair<JSONObject, Int>
            val data = pair.first
            val cuentasCount = pair.second

            val (scroll, body) = page("Resumen general", showBack = true, backText = "← Volver a gestión") { showGestion() }

            fun statCard(label: String, value: String) {
                val card = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(dp(16), dp(16), dp(16), dp(16))
                    background = GradientDrawable().apply {
                        setColor(effectiveCardCol)
                        cornerRadius = dp(14).toFloat()
                        setStroke(dp(1), effectiveBorderCol)
                    }
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                }
                card.addView(TextView(activity).apply {
                    text = label
                    textSize = 16f
                    setTextColor(effectiveTextCol)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                })
                card.addView(TextView(activity).apply {
                    text = value
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(effectivePrimaryCol)
                })
                body.addView(card)
            }

            val rawUsr = listOf(
                data.optInt("totalUsuarios", -1),
                data.optInt("usuarios", -1),
                data.optInt("total", -1),
                data.optInt("totalCuentas", -1)
            ).firstOrNull { it >= 0 } ?: -1
            val totalUsr = if (rawUsr > 0) rawUsr else if (cuentasCount > 0) cuentasCount else rawUsr.coerceAtLeast(0)

            val totalEst = listOf(data.optInt("totalEstudiantes", -1), data.optInt("estudiantes", -1)).firstOrNull { it >= 0 }?.takeIf { it >= 0 } ?: 0
            val totalDoc = listOf(data.optInt("totalDocentes", -1), data.optInt("docentes", -1)).firstOrNull { it >= 0 }?.takeIf { it >= 0 } ?: 0
            val totalSec = listOf(data.optInt("totalSecciones", -1), data.optInt("secciones", -1)).firstOrNull { it >= 0 }?.takeIf { it >= 0 } ?: 0
            val totalInst = listOf(data.optInt("totalInstituciones", -1), data.optInt("instituciones", -1)).firstOrNull { it >= 0 }?.takeIf { it >= 0 } ?: 0

            statCard("Total Usuarios", totalUsr.toString())
            statCard("Total Estudiantes", totalEst.toString())
            statCard("Total Docentes", totalDoc.toString())
            statCard("Total Secciones", totalSec.toString())
            statCard("Total Instituciones", totalInst.toString())

            showScreen(scroll)
        }
    }

    private fun showInstituciones() {
        task({
            val res = api("/api/admin/instituciones", "GET", null)
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando instituciones…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Instituciones", showBack = true, backText = "← Volver a gestión") { showGestion() }

            if (list.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay instituciones registradas."
                    textSize = 15f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            } else {
                list.forEach { inst ->
                    val name = inst.optString("nombre", inst.optString("nombreInstitucion", ""))
                    val displayName = if (name.isNotBlank()) name else "«No disponible»"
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
                    card.addView(TextView(activity).apply {
                        text = displayName
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                    })
                    body.addView(card)
                }
            }
            showScreen(scroll)
        }
    }

    private fun showSecciones() {
        task({
            val res = api("/api/admin/secciones", "GET", null)
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando secciones…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Secciones", showBack = true, backText = "← Volver a gestión") { showGestion() }

            if (list.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay secciones registradas."
                    textSize = 15f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            } else {
                list.forEach { sec ->
                    val nombreSec = sec.optString("nombre", sec.optString("codigo", ""))
                    val institucion = sec.optString("institucion", sec.optString("nombreInstitucion", sec.optString("institucionNombre", "")))
                    val grado = sec.optString("grado", "")
                    val letra = sec.optString("letra", "")
                    val materia = sec.optString("materia", sec.optString("curso", sec.optString("nombreCurso", "")))

                    val displayNombre = if (nombreSec.isNotBlank()) nombreSec else "Sección"
                    val displayInst = if (institucion.isNotBlank()) institucion else "«No disponible»"
                    val displayGrado = if (grado.isNotBlank()) grado else "«No disponible»"
                    val displayLetra = if (letra.isNotBlank()) letra else "«No disponible»"
                    val displayMateria = if (materia.isNotBlank()) materia else "«No disponible»"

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
                    card.addView(TextView(activity).apply {
                        text = displayNombre
                        textSize = 17f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                    })
                    card.addView(TextView(activity).apply {
                        text = "Institución: $displayInst\nGrado: $displayGrado | Letra: $displayLetra\nMateria/Curso: $displayMateria"
                        textSize = 14f
                        setTextColor(effectiveSubTextCol)
                        setPadding(0, dp(4), 0, 0)
                    })
                    body.addView(card)
                }
            }
            showScreen(scroll)
        }
    }

    private fun showCuentas() {
        task({
            val res = runCatching { api("/api/admin/usuarios", "GET", null) }.getOrElse {
                runCatching { api("/api/admin/usuarios", "GET", null) }.getOrDefault(JSONArray())
            }
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando cuentas…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Cuentas de usuario", showBack = true, backText = "← Volver a gestión") { showGestion() }

            if (list.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay cuentas registradas."
                    textSize = 15f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            } else {
                list.forEach { acc ->
                    val name = acc.optString("nombre", "Usuario")
                    val rol = acc.optString("rol", "ROL")
                    val email = acc.optString("correo", acc.optString("email", ""))
                    val displayName = if (name.isNotBlank()) name else "«No disponible»"
                    val displayRol = if (rol.isNotBlank()) rol else "«No disponible»"
                    val displayEmail = if (email.isNotBlank()) email else "«No disponible»"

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
                    card.addView(TextView(activity).apply {
                        text = displayName
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                    })
                    card.addView(TextView(activity).apply {
                        text = "Rol: $displayRol | Correo: $displayEmail"
                        textSize = 14f
                        setTextColor(effectiveSubTextCol)
                        setPadding(0, dp(4), 0, 0)
                    })
                    body.addView(card)
                }
            }
            showScreen(scroll)
        }
    }

    private fun showAsignaciones() {
        task({
            val res = api("/api/admin/asignaciones", "GET", null)
            if (res is JSONArray) res.rows() else emptyList<JSONObject>()
        }, "Cargando asignaciones…") { rawList ->
            val list = rawList as? List<JSONObject> ?: emptyList()
            val (scroll, body) = page("Asignaciones", showBack = true, backText = "← Volver a gestión") { showGestion() }

            if (list.isEmpty()) {
                body.addView(TextView(activity).apply {
                    text = "No hay asignaciones registradas."
                    textSize = 15f
                    setTextColor(effectiveSubTextCol)
                    setPadding(0, dp(16), 0, 0)
                })
            } else {
                list.forEach { asg ->
                    val docente = asg.optString("docente", asg.optString("nombreDocente", ""))
                    val seccion = asg.optString("seccion", asg.optString("nombreSeccion", ""))
                    val institucion = asg.optString("institucion", asg.optString("nombreInstitucion", ""))
                    val grado = asg.optString("grado", "")
                    val letra = asg.optString("letra", "")
                    val materia = asg.optString("materia", asg.optString("curso", ""))

                    val displayDocente = if (docente.isNotBlank()) docente else "«No disponible»"
                    val displaySeccion = if (seccion.isNotBlank()) seccion else "«No disponible»"
                    val displayInst = if (institucion.isNotBlank()) institucion else "«No disponible»"
                    val displayGrado = if (grado.isNotBlank()) grado else "«No disponible»"
                    val displayLetra = if (letra.isNotBlank()) letra else "«No disponible»"
                    val displayMateria = if (materia.isNotBlank()) materia else "«No disponible»"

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
                    card.addView(TextView(activity).apply {
                        text = "Docente: $displayDocente"
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(effectiveTextCol)
                    })
                    card.addView(TextView(activity).apply {
                        text = "Sección: $displaySeccion\nInstitución: $displayInst\nGrado: $displayGrado | Letra: $displayLetra\nMateria: $displayMateria"
                        textSize = 14f
                        setTextColor(effectiveSubTextCol)
                        setPadding(0, dp(4), 0, 0)
                    })
                    body.addView(card)
                }
            }
            showScreen(scroll)
        }
    }
}
