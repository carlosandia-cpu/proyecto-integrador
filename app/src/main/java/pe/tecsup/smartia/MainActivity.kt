package pe.tecsup.smartia

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import pe.tecsup.smartia.ui.compose.SmartIaTheme
import pe.tecsup.smartia.ui.compose.StudentHomeScreen
import pe.tecsup.smartia.ui.compose.AcademicProfileScreen
import pe.tecsup.smartia.data.repository.AcademicProfileRepository
import pe.tecsup.smartia.data.remote.SmartIaApi
import pe.tecsup.smartia.ui.common.applySafeArea
import pe.tecsup.smartia.ui.common.loadArtwork
import pe.tecsup.smartia.ui.common.studyBanner
import pe.tecsup.smartia.ui.common.showScreenLoading
import pe.tecsup.smartia.ui.navigation.StudentTab
import pe.tecsup.smartia.ui.navigation.studentNavigation
import pe.tecsup.smartia.ui.compose.PracticeCatalog
import pe.tecsup.smartia.ui.compose.PracticeQuestion
import pe.tecsup.smartia.ui.compose.PracticeReading
import pe.tecsup.smartia.ui.compose.PracticeResult
import pe.tecsup.smartia.ui.compose.SchoolScreen
import pe.tecsup.smartia.ui.compose.OfficialEvaluationList
import pe.tecsup.smartia.ui.compose.OfficialEvaluation
import pe.tecsup.smartia.ui.common.setSystemBarIcons
import pe.tecsup.smartia.ui.compose.KairosScreen
import pe.tecsup.smartia.ui.login.LoginScreen
import pe.tecsup.smartia.ui.compose.StaffScreen
import pe.tecsup.smartia.ui.estudiante.StudentEvaluationsScreen
import pe.tecsup.smartia.ui.compose.StudentContestFlow
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.graphics.Color
import android.text.InputType
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.tecsup.smartia.viewmodel.AcademicProfileViewModel

private fun JSONArray.rows() = (0 until length()).map { getJSONObject(it) }

/**
 * Actividad principal de SmartIA. Gestiona de forma dinámica la navegación entre pantallas (Login, Inicio,
 * Ajustes, Perfil académico, Prácticas, Cuestionarios y Tutor Kairos) utilizando vistas nativas en Kotlin.
 */
class MainActivity : ComponentActivity() {
    private lateinit var body: LinearLayout
    private lateinit var status: TextView
    private val profileViewModel by lazy { ViewModelProvider(this)[AcademicProfileViewModel::class.java] }
    private val timer = Handler(Looper.getMainLooper())
    private var busy = false
    private var server = ""
    private lateinit var client: SmartIaApi
    private var accountRole = ""
    private var student = 0L
    private var name = ""
    private var fullName = ""
    private var accountEmail = ""
    private var screen = ""
    private var attempt = 0L
    private var activity = JSONObject()
    private var themeMode = "system" // "system", "claro", "oscuro"
    private var currentLoadingOverlay: View? = null

    // Gestión de modo oscuro / claro según preferencias de apariencia
    private val isDarkMode: Boolean
        get() {
            return when (themeMode) {
                "oscuro" -> true
                "claro" -> false
                else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
        }

    // Colores compartidos adaptados al tema activo (claro / oscuro)
    private val bgCol get() = if (isDarkMode) Color.parseColor("#18182b") else Color.parseColor("#f8f5ef")
    private val cardCol get() = if (isDarkMode) Color.parseColor("#25233a") else Color.parseColor("#FFFFFF")
    private val textCol get() = if (isDarkMode) Color.parseColor("#faf7ff") else Color.parseColor("#211c38")
    private val subTextCol get() = if (isDarkMode) Color.parseColor("#c7c0d4") else Color.parseColor("#615c73")
    private val primaryCol get() = if (isDarkMode) Color.parseColor("#f4ba55") else Color.parseColor("#43358c")
    private val borderCol get() = if (isDarkMode) Color.parseColor("#302b49") else Color.parseColor("#ded9e8")

    private val route get() = "/api/actividades/intentos/$attempt"
    private fun dp(n: Int) = (resources.displayMetrics.density * n).toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // Recupera la dirección del servidor y el tema de apariencia guardados localmente en SharedPreferences
        val prefs = getPreferences(MODE_PRIVATE)
        server = prefs.getString("servidor_django", "http://10.0.2.2:8000")!!
        client = SmartIaApi(server)
        themeMode = prefs.getString("tema", "system")!!
        login()
    }
    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (busy) return
        when (screen) {
            "login" -> super.onBackPressed()
            "register" -> login()
            "teacher", "admin" -> onBackPressedDispatcher.onBackPressed()
            "chat", "kairos-practice", "kairos-question", "kairos-feedback", "kairos-finish" -> chats()
            "home" -> super.onBackPressed()
            "question", "reading", "result" -> catalog()
            "evaluation-open", "contest-compose", "chats" -> onBackPressedDispatcher.onBackPressed()
            "evaluations" -> home()
            else -> if (accountRole == "ESTUDIANTE") home() else logout()
        }
    }
    override fun onDestroy() {
        timer.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    /**
     * Organiza y renderiza la estructura base común de las pantallas secundarias (migas de pan, título y contenedor desplazable).
     */
    private fun page(id: String, title: String) {
        screen = id
        timer.removeCallbacksAndMessages(null)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(bgCol)
        window.decorView.setBackgroundColor(bgCol)
        window.statusBarColor = bgCol
        window.navigationBarColor = bgCol
        window.setSystemBarIcons(darkIcons = !isDarkMode)

        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
        }
        scroll.addView(body)
        showStudentScreen(scroll, id)
        if (id != "login" && id != "home") {
            val navLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, dp(8))
            }
            val btnBack = Button(this).apply {
                text = "← Volver"
                isAllCaps = false
                setBackgroundColor(Color.TRANSPARENT)
                setTextColor(primaryCol)
                textSize = 14f
                minimumHeight = dp(40)
                setPadding(0, 0, dp(12), 0)
                setOnClickListener {
                    when (screen) {
                        "login", "home" -> finish()
                        "chat", "kairos-practice", "kairos-question", "kairos-feedback", "kairos-finish" -> chats()
                        "register" -> login()
                        "question", "reading", "result" -> catalog()
                        "settings" -> home()
                        else -> home()
                    }
                }
            }
            val breadcrumb = TextView(this).apply {
                text = if (id == "register") "SmartIA / Registro" else "SmartIA / Estudiante"
                textSize = 14f
                setTextColor(subTextCol)
            }
            navLayout.addView(btnBack)
            navLayout.addView(breadcrumb)
            body.addView(navLayout)

            TextView(this).apply {
                text = title
                textSize = 28f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(textCol)
                setPadding(0, dp(4), 0, dp(4))
                body.addView(this)
            }
            status = TextView(this).apply {
                textSize = 15f
                setTextColor(Color.rgb(151, 43, 38))
                setPadding(0, 0, 0, dp(12))
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                body.addView(this)
            }
        }
    }

    private fun showStudentScreen(scroll: ScrollView, id: String) {
        val tab = StudentTab.entries.firstOrNull { it.screen == id }
        if (tab == null) {
            scroll.applySafeArea()
            showScreen(scroll)
            scroll.requestApplyInsets()
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cardCol)
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(studentNavigation(tab, isDarkMode, cardCol, subTextCol, primaryCol) { destination ->
                val targetScreen = when (destination) {
                    StudentTab.HOME -> "home"
                    StudentTab.PRACTICE -> "catalog"
                    StudentTab.PROFILE -> "profile"
                    StudentTab.KAIROS -> "chats"
                }
                if (!busy && screen != targetScreen && !(screen == "chat" && destination == StudentTab.KAIROS)) {
                    when (destination) {
                        StudentTab.HOME -> home()
                        StudentTab.PRACTICE -> catalog()
                        StudentTab.PROFILE -> profile()
                        StudentTab.KAIROS -> chats()
                    }
                }
            }, LinearLayout.LayoutParams(-1, -2))
            applySafeArea(consume = true)
        }
        showScreen(root)
        root.requestApplyInsets()
    }

    private fun showScreen(view: View) {
        setContentView(view)
        // Evita que la pantalla anterior reaparezca durante las transiciones.
    }

    private fun <T> task(
        operation: () -> T,
        message: String = "Cargando…",
        screenId: String = "",
        success: (T) -> Unit
    ) {
        if (busy) return
        busy = true
        val content = findViewById<FrameLayout>(android.R.id.content)
        val loading = content?.showScreenLoading(message, isDarkMode, screenId, currentLoadingOverlay)
        if (loading != null) currentLoadingOverlay = loading

        val startTime = SystemClock.elapsedRealtime()
        lifecycleScope.launch {
            val result = try {
                Result.success(withContext(Dispatchers.IO) { operation() })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Result.failure(failure)
            }
            val elapsed = SystemClock.elapsedRealtime() - startTime
            delay((150L - elapsed).coerceAtLeast(0L))
            if (isDestroyed || isFinishing) return@launch
            busy = false
            if (::status.isInitialized) status.text = ""
            try {
                result.onSuccess(success).onFailure {
                    val error = it.localizedMessage ?: "No se pudo completar la solicitud."
                    if (::status.isInitialized) status.text = error
                    Toast.makeText(this@MainActivity, error, Toast.LENGTH_LONG).show()
                }
            } finally {
                // Una tarea encadenada reutiliza la misma cobertura opaca.
                if (!busy) {
                    currentLoadingOverlay?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
                    currentLoadingOverlay = null
                }
            }
        }
    }

    private fun api(path: String, method: String = "GET", data: JSONObject? = null): Any =
        client.request(path, method, data)

    /**
     * Muestra un diálogo para configurar y guardar la dirección del servidor Spring Boot en SharedPreferences.
     */
    private fun showServerDialog() {
        val builder = android.app.AlertDialog.Builder(this)
        builder.setTitle("Configurar servidor")
        val inputField = EditText(this).apply {
            setText(server)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        builder.setView(inputField)
        builder.setPositiveButton("Guardar") { _, _ ->
            val address = inputField.text.toString().trim().trimEnd('/')
            val url = runCatching { java.net.URI(address) }.getOrNull()
            if (url?.scheme !in listOf("http","https") || url?.host.isNullOrEmpty() || url?.userInfo != null || url?.rawQuery != null || url?.rawFragment != null || url?.rawPath.orEmpty().isNotEmpty()) {
                Toast.makeText(this, "Ingresa una dirección válida con http:// o https:// y su puerto.", Toast.LENGTH_LONG).show()
            } else {
                client.clear()
                server = address
                client = SmartIaApi(server)
                getPreferences(MODE_PRIVATE).edit().putString("servidor_django", server).apply()
                Toast.makeText(this, "Servidor guardado con éxito.", Toast.LENGTH_SHORT).show()
            }
        }
        builder.setNegativeButton("Cancelar", null)
        builder.show()
    }

    private fun login() {
        screen = "login"
        timer.removeCallbacksAndMessages(null)
        val loginScreen = LoginScreen(
            activity = this,
            darkMode = isDarkMode,
            configureServer = ::showServerDialog,
            signIn = ::signIn,
            register = ::registerStudent
        )
        status = loginScreen.status
        showScreen(loginScreen.view)
        loginScreen.view.requestApplyInsets()
    }

    private fun signIn(email: String, password: String, role: String) {
        if (busy) return
        if (email.isEmpty() || password.isEmpty()) {
            status.text = "Completa el correo y la contraseña."
            return
        }
        val address = server.trim().trimEnd('/')
        val url = runCatching { java.net.URI(address) }.getOrNull()
        if (url?.scheme !in listOf("http","https") || url?.host.isNullOrEmpty() || url?.userInfo != null || url?.rawQuery != null || url?.rawFragment != null || url?.rawPath.orEmpty().isNotEmpty()) {
            status.text = "Ingresa una dirección de servidor válida."
        } else {
            server = address
            task({ client.signIn(email, password) }) { p ->
                profileViewModel.reset()
                accountRole = p.getString("rol")
                name = p.optString("nombre", "")
                fullName = listOf(name, if (p.isNull("apellidos")) "" else p.optString("apellidos")).filter { it.isNotBlank() }.joinToString(" ")
                accountEmail = if (p.isNull("correo")) email.trim() else p.optString("correo", email.trim())
                getPreferences(MODE_PRIVATE).edit().putString("servidor_django", server).apply()
                when (accountRole) {
                    "DOCENTE" -> teacherDashboard()
                    "ADMIN" -> adminDashboard()
                    "ESTUDIANTE" -> {
                        student = p.getLong("idEstudiante")
                        home()
                    }
                    else -> { client.clear(); login(); status.text = "Rol no reconocido." }
                }
            }
        }
    }


    private fun action(label: String, run: () -> Unit): Button = Button(this).apply {
        text = label; isAllCaps = false; setTextColor(Color.WHITE)
        setBackgroundResource(R.drawable.smartia_button); minimumHeight = dp(48)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        setOnClickListener { if (!busy) run() }; body.addView(this)
    }
    private fun line(value: String, bold: Boolean = false) {
        body.addView(TextView(this).apply {
            text = value; textSize = if (bold) 19f else 16f; setTextColor(textCol)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(12))
        })
    }
    private fun field(label: String, kind: Int = InputType.TYPE_CLASS_TEXT): EditText {
        line(label, true)
        return EditText(this).apply {
            hint = label; setSingleLine(true); inputType = kind; setTextColor(textCol); setHintTextColor(subTextCol)
            background = android.graphics.drawable.GradientDrawable().apply { setColor(cardCol); cornerRadius = dp(12).toFloat(); setStroke(dp(1), borderCol) }
            setPadding(dp(14), dp(12), dp(14), dp(12)); minimumHeight = dp(52)
            if (kind == (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)) transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
            body.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
    }
    private fun registerStudent() {
        if (busy) return
        page("register", "Crea tu cuenta")
        // Registro público: nunca se solicita una sección ni un rol.
        line("Practica a tu ritmo. Después podrás solicitar matrícula con el código de tu docente.")
        val first = field("Nombres")
        val last = field("Apellidos")
        val email = field("Correo electrónico", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val password = field("Contraseña", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val confirm = field("Confirmar contraseña", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        body.addView(CheckBox(this).apply {
            text = "Mostrar contraseñas"; setTextColor(textCol)
            setOnCheckedChangeListener { _, visible ->
                listOf(password, confirm).forEach { field ->
                    field.transformationMethod = if (visible) android.text.method.HideReturnsTransformationMethod.getInstance() else android.text.method.PasswordTransformationMethod.getInstance()
                    field.setSelection(field.text.length)
                }
            }
        })
        line("Mínimo 10 caracteres, máximo 72 bytes.")
        action("Crear cuenta de estudiante") {
            val n = first.text.toString().trim(); val a = last.text.toString().trim()
            val e = email.text.toString().trim(); val pw = password.text.toString()
            if (n.isBlank() || a.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches() || pw.length < 10 || pw.toByteArray(Charsets.UTF_8).size > 72 || pw != confirm.text.toString()) {
                status.text = "Revisa los datos y que las contraseñas coincidan."; return@action
            }
            task({ client.register(JSONObject().put("nombre", n).put("apellidos", a).put("correo", e).put("clave", pw)) }) {
                login(); status.text = "Cuenta creada. Inicia sesión para comenzar."
            }
        }
        action("Volver al inicio de sesión") { login() }
    }
    private fun picker(label: String, options: List<String>): Spinner {
        line(label, true)
        return Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, options)
            // El contexto nativo claro del Spinner conserva texto legible.
            setBackgroundColor(Color.parseColor("#FFFFFF")); body.addView(this, LinearLayout.LayoutParams(-1, dp(50)))
        }
    }
    private fun teacherDashboard() = staffDashboard(false)
    private fun adminDashboard() = staffDashboard(true)
    private fun staffDashboard(admin: Boolean) {
        val sessionClient = client
        composePage(if (admin) "admin" else "teacher") {
            var mode by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(themeMode) }
            SmartIaTheme(dark = when (mode) { "oscuro" -> true; "claro" -> false; else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES }) {
                StaffScreen(name, admin, mode, { value ->
                    mode = value; themeMode = value
                    getPreferences(MODE_PRIVATE).edit().putString("tema", value).apply()
                    window.decorView.setBackgroundColor(bgCol)
                    window.statusBarColor = bgCol; window.navigationBarColor = bgCol
                    findViewById<FrameLayout>(android.R.id.content).getChildAt(0)?.setBackgroundColor(bgCol)
                    window.setSystemBarIcons(darkIcons = !isDarkMode)
                }, sessionClient::request, sessionClient::uploadEvaluationImage, sessionClient::image, ::logout)
            }
        }
    }

    private fun logout() {
        if (busy) return
        profileViewModel.reset()
        task({
            val result = runCatching { api("/sesion/salir", "POST") }
            client.clear()
            result.isSuccess
        }) { closed ->
            client = SmartIaApi(server)
            accountRole = ""; student = 0L; name = ""; fullName = ""; accountEmail = ""; attempt = 0L
            activity = JSONObject(); practiceArea = "MAT"; practiceLevel = ""; schoolTab = 0
            login()
            if (!closed) status.text = "Sesión local cerrada; el servidor no confirmó el cierre."
        }
    }

    private fun studentEvaluations() {
        task({ (api("/api/evaluaciones/estudiante") as JSONArray).rows() }, message = "Cargando evaluaciones…") { rows ->
            composePage("evaluations") {
                OfficialEvaluationList(rows, ::openOfficialEvaluation, ::home, ::studentEvaluations)
            }
        }
    }

    private fun openOfficialEvaluation(ev: JSONObject) {
        composePage("evaluation-open") {
            OfficialEvaluation(ev, lifecycle, ::api, client::image, ::studentEvaluations)
        }
    }

    private fun studentSection() {
        task({ Pair((api("/api/escuela/mis-secciones") as JSONArray).rows(), (api("/api/escuela/mis-solicitudes") as JSONArray).rows()) }, message = "Cargando escuela…") { (sections, requests) ->
            composePage("school") {
                SchoolScreen(sections, requests, schoolTab, { schoolTab = it }, ::home, ::studentSection) { code ->
                    task({ api("/api/escuela/solicitudes", "POST", JSONObject().put("codigoInvitacion", code)) }) {
                        Toast.makeText(this, "Solicitud enviada.", Toast.LENGTH_SHORT).show()
                        schoolTab = 1
                        studentSection()
                    }
                }
            }
        }
    }

    private fun studentContests() {
        composePage("contest-compose") {
            StudentContestFlow(student, lifecycle, ::api, client::image, ::home)
        }
    }

    /**
     * Pantalla de Inicio del estudiante. Presenta el saludo con el nombre real y tres tarjetas de navegación.
     */
    private fun home() {
        if (screen == "home") return
        if (busy) return
        busy = true
        timer.removeCallbacksAndMessages(null)
        val content = findViewById<FrameLayout>(android.R.id.content)
        val loading = content?.showScreenLoading("Cargando inicio…", isDarkMode, "home", currentLoadingOverlay)
        if (loading != null) currentLoadingOverlay = loading

        Handler(Looper.getMainLooper()).postDelayed({
            if (isDestroyed || isFinishing) return@postDelayed
            busy = false
            renderHome()
            currentLoadingOverlay = null
        }, 350)
    }

    // Compose y Android Views conviven durante la migración.
    private fun composePage(id: String, content: @Composable () -> Unit) {
        screen = id
        timer.removeCallbacksAndMessages(null)
        window.decorView.setBackgroundColor(bgCol)
        window.statusBarColor = bgCol
        window.navigationBarColor = bgCol
        window.setSystemBarIcons(darkIcons = !isDarkMode)
        status = TextView(this) // Compatibilidad con los mensajes de las tareas nativas; los errores también salen como Toast.
        val dark = isDarkMode
        val root = FrameLayout(this).apply {
            setBackgroundColor(bgCol)
            addView(ComposeView(this@MainActivity).apply {
                setContent { SmartIaTheme(dark = dark) {
                    androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background,
                        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground) { content() }
                } }
            }, FrameLayout.LayoutParams(-1, -1))
            applySafeArea(consume = true)
        }
        showScreen(root)
        root.requestApplyInsets()
    }

    private fun composeNavigation(tab: StudentTab) {
        if (busy) return
        when (tab) {
            StudentTab.HOME -> if (screen != "home") home()
            StudentTab.PRACTICE -> if (screen != "catalog") catalog()
            StudentTab.PROFILE -> if (screen != "profile") profile()
            StudentTab.KAIROS -> if (screen != "chats") chats()
        }
    }

    private fun renderHome() {
        composePage("home") {
            StudentHomeScreen(
                name = name,
                openSettings = ::settings,
                openKairos = ::chats,
                openPractice = ::catalog,
                openProfile = ::profile,
                openContests = ::studentContests,
                openEvaluations = ::studentEvaluations,
                openSchool = ::studentSection,
                navigate = ::composeNavigation
            )
        }
    }

    /**
     * Pantalla de Ajustes. Permite configurar el tema de apariencia (Sistema, Claro u Oscuro) y cerrar sesión.
     */
    private fun settings() {
        page("settings", "Ajustes")
        body.removeAllViews()

        TextView(this).apply {
            text = "Apariencia"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(textCol)
            setPadding(0, 0, 0, dp(12))
            body.addView(this)
        }

        fun themeOptionCard(title: String, modeValue: String) {
            val selected = themeMode == modeValue
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(cardCol)
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(if (selected) 2 else 1), if (selected) primaryCol else borderCol)
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
                isClickable = true
                setOnClickListener {
                    themeMode = modeValue
                    getPreferences(MODE_PRIVATE).edit().putString("tema", modeValue).apply()
                    settings()
                }
            }
            card.addView(TextView(this).apply {
                text = (if (selected) "✓ " else "   ") + title
                textSize = 16f
                setTypeface(null, if (selected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                setTextColor(textCol)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            body.addView(card)
        }

        themeOptionCard("Sistema (Predeterminado)", "system")
        themeOptionCard("Claro", "claro")
        themeOptionCard("Oscuro", "oscuro")

        TextView(this).apply {
            text = "Sesión"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(textCol)
            setPadding(0, dp(24), 0, dp(12))
            body.addView(this)
        }

        val btnLogout = Button(this).apply {
            text = "Cerrar sesión"
            isAllCaps = false
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.rgb(151, 43, 38))
            minimumHeight = dp(48)
            setOnClickListener {
                logout()
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
        }
        body.addView(btnLogout)

        val btnBackHome = Button(this).apply {
            text = "Volver al inicio"
            isAllCaps = false
            setBackgroundResource(R.drawable.smartia_button)
            setTextColor(Color.WHITE)
            minimumHeight = dp(50)
            setOnClickListener { home() }
        }
        body.addView(btnBackHome)
    }

    /**
     * Perfil académico. Recupera el diagnóstico del estudiante por área y tema, mostrando porcentajes con barras de progreso.
     */
    private fun profile() {
        if (busy) return
        val currentStudent = student
        val sessionClient = client
        val repository = AcademicProfileRepository { path -> sessionClient.request(path, "GET", null) }
        fun reload() = profileViewModel.load(currentStudent, repository)
        reload()
        composePage("profile") {
            val state by profileViewModel.state.collectAsState()
            AcademicProfileScreen(
                name = fullName.ifBlank { name },
                email = accountEmail,
                state = state,
                openSettings = ::settings,
                refresh = ::reload,
                navigate = ::composeNavigation,
                openTutor = ::chats,
                openPractice = { topicId -> openKairos(true, topicId) },
                loadContestReview = { attemptId -> repository.contestReview(attemptId) }
            )
        }
    }

    /**
     * Catálogo de prácticas. Lista las actividades disponibles para el estudiante.
     */
    private var practiceArea = "MAT"
    private var practiceLevel = ""
    private var schoolTab = 0

    private fun catalog() {
        if (busy) return
        task({ (api("/api/actividades") as JSONArray).rows() }, message = "Cargando prácticas…", screenId = "catalog") { list ->
            composePage("catalog") {
                PracticeCatalog(list, practiceArea, practiceLevel, { practiceArea = it }, { practiceLevel = it }, ::openActivity, ::composeNavigation)
            }
        }
    }

    /**
     * Recupera o crea un intento de práctica activo para el estudiante.
     */
    private fun openActivity(item: JSONObject) {
        activity = item
        val id = item.getLong("idActividad")
        task({
            val active = api("/api/actividades/$id/activo?idEstudiante=$student") as JSONObject
            if (active.isNull("idIntentoActividad")) (api("/api/actividades/intentos", "POST", JSONObject().put("idActividad", id).put("idEstudiante", student)) as JSONObject).getLong("idIntentoActividad")
            else active.getLong("idIntentoActividad")
        }) { attempt = it; resumeAttempt() }
    }

    /**
     * Verifica el estado del intento (lectura obligatoria o preguntas).
     */
    private fun optionalPracticeImage(type: String, id: Long): android.graphics.Bitmap? {
        if (id <= 0) return null
        return runCatching {
            val bytes = client.image("/api/practicas-imagenes/$type/$id")
            if (bytes.isEmpty()) null else android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun resumeAttempt() = task({
        val state = api("$route/estado") as JSONObject
        val reading = state.optBoolean("lectura") && !state.optBoolean("lecturaFinalizada")
        Pair(reading, if (reading) optionalPracticeImage("lectura", activity.optLong("idActividad")) else null)
    }) { (reading, image) ->
        if (reading) composePage("reading") {
            PracticeReading(activity.optString("titulo"), activity.optString("contenidoLectura"), image, ::finishReading, ::catalog)
        } else nextQuestion()
    }

    private fun finishReading() { task({ api("$route/finalizar-lectura", "POST") }) { nextQuestion() } }

    private fun nextQuestion() {
        task({
            val questions = (api("$route/preguntas") as JSONArray).rows()
            var control = api("$route/control") as JSONObject
            fun finished(c: JSONObject): Boolean {
                val states = c.optJSONArray("preguntas")?.rows().orEmpty()
                return questions.isNotEmpty() && questions.all { question -> states.any { row -> row.optLong("idPregunta") == question.optLong("idPregunta") && row.optString("estado") in setOf("RESPONDIDA", "VENCIDA", "PENALIZADA") } }
            }
            if (control.isNull("preguntaActual") && !finished(control)) control = api("$route/control/iniciar", "POST") as JSONObject
            val current = questions.find { it.getLong("idPregunta") == control.optLong("preguntaActual", -1) }
            if (current == null) {
                check(finished(control)) { "No se pudo verificar la pregunta activa. Vuelve a abrir la práctica." }
                runCatching { api("$route/finalizar", "POST") }
                Triple(questions, null, api("$route/resultado") as JSONObject)
            } else Triple(questions, current, null)
        }) { (questions, q, result) ->
            if (q == null && result != null) {
                showPracticeResult(result)
            } else if (q != null) {
                val id = q.getLong("idPregunta")
                task({ Pair(optionalPracticeImage("pregunta", id), optionalPracticeImage("lectura", activity.optLong("idActividad"))) }) { (image, readingImage) ->
                    composePage("question") {
                        PracticeQuestion(activity.optString("titulo"), q, questions.indexOf(q) + 1, questions.size,
                            activity.optString("contenidoLectura").takeUnless { it == "null" }.orEmpty(), image, readingImage,
                            { option -> task({ api("$route/control/$id/responder", "POST", JSONObject().put("idPregunta", id).put("idOpcion", option)) }) { nextQuestion() } }, ::catalog)
                    }
                }
            }
        }
    }

    private fun showPracticeResult(result: JSONObject, review: List<JSONObject>? = null) {
        composePage("result") {
            PracticeResult(result, review, {
                task({ (api("/api/kairos/refuerzos/revision/practica/$attempt") as JSONArray).rows() }) { showPracticeResult(result, it) }
            }, ::catalog)
        }
    }

    /**
     * Lista de conversaciones de Tutor Kairos.
     */
    private fun chats() = openKairos(false, null)

    private fun openKairos(startPractice: Boolean, topicId: Long?) {
        if (busy) return
        val sessionClient = client
        composePage("chats") {
            KairosScreen(name, student, sessionClient::request, ::composeNavigation, ::home, startPractice, topicId)
        }
    }
}
