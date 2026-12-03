package pe.tecsup.smartia.ui.login

import android.app.Activity
import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.R as MaterialR
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import pe.tecsup.smartia.R
import pe.tecsup.smartia.ui.common.applySafeArea
import pe.tecsup.smartia.ui.common.loadArtwork
import pe.tecsup.smartia.ui.common.setSystemBarIcons

internal class LoginScreen(
    activity: Activity,
    darkMode: Boolean,
    configureServer: () -> Unit,
    signIn: (String, String, String) -> Unit,
    register: () -> Unit
) {
    private val context = ContextThemeWrapper(
        activity,
        if (darkMode) MaterialR.style.Theme_Material3_Dark_NoActionBar
        else MaterialR.style.Theme_Material3_Light_NoActionBar
    )
    private val surface = color(if (darkMode) "#25233a" else "#FFFFFF")
    private val ink = color(if (darkMode) "#faf7ff" else "#211c38")
    private val secondary = color(if (darkMode) "#c7c0d4" else "#615c73")
    private val outline = color(if (darkMode) "#9288a7" else "#9288a7")
    private val navy = color("#211d50")
    private val blue = color("#43358c")
    private val turquoise = color("#f4ba55")
    private val subtleBg = color(if (darkMode) "#302b49" else "#ebe5f8")


    val view = ScrollView(activity).apply {
        setBackgroundColor(navy)
        isFillViewport = true
        isFocusable = true
        isFocusableInTouchMode = true
        applySafeArea()
    }

    val status = TextView(context).apply {
        setTextColor(color(if (darkMode) "#FFB4AB" else "#9C2926"))
        textSize = 14f
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        visibility = View.GONE
        addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
                visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
            override fun afterTextChanged(text: android.text.Editable?) = Unit
        })
    }

    init {
        activity.window.decorView.setBackgroundColor(navy)
        activity.window.statusBarColor = navy
        activity.window.navigationBarColor = navy
        activity.window.setSystemBarIcons(darkIcons = false)

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(navy)
        }
        view.addView(content)
        content.addView(hero(configureServer), LinearLayout.LayoutParams(-1, dp(220)))

        val card = MaterialCardView(context).apply {
            setRadius(dp(24).toFloat())
            setCardElevation(0f)
            setStrokeWidth(dp(1))
            setStrokeColor(outline)
            setCardBackgroundColor(surface)
        }
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(16), -dp(24), dp(16), dp(24))
        })

        val form = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(24))
        }
        card.addView(form)
        form.addView(label("Inicia sesión", 25f, ink, bold = true))
        form.addView(label("Accede con tu cuenta. El servidor identifica tu rol.", 15f, secondary), row(4))

        form.addView(status, row(10))

        val mailPair = emailField(form, "Correo electrónico")
        val mail = mailPair.first
        val mailWrapper = mailPair.second

        val pass = field(form, "Contraseña", InputType.TYPE_TEXT_VARIATION_PASSWORD, 14)
        mail.imeOptions = EditorInfo.IME_ACTION_NEXT
        mail.nextFocusForwardId = pass.id
        mail.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS)
        pass.setAutofillHints(View.AUTOFILL_HINT_PASSWORD)

        val submit = {
            val emailStr = mail.text.toString().trim()
            if (emailStr.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(emailStr).matches()) {
                mailWrapper.error = "Ingresa un correo electrónico válido"
                mail.requestFocus()
            } else {
                mailWrapper.error = null
                signIn(emailStr, pass.text.toString(), "")
            }
        }
        pass.imeOptions = EditorInfo.IME_ACTION_DONE
        pass.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else false
        }
        form.addView(MaterialButton(context).apply {
            text = "Ingresar"
            isAllCaps = false
            textSize = 16f
            setTextColor(Color.WHITE)
            setBackgroundTintList(ColorStateList.valueOf(blue))
            setCornerRadius(dp(14))
            minimumHeight = dp(52)
            setOnClickListener { submit() }
        }, row(18))
        form.addView(MaterialButton(context).apply {
            text = "Crear cuenta de estudiante"; isAllCaps = false
            setTextColor(ink); setBackgroundTintList(ColorStateList.valueOf(subtleBg))
            setOnClickListener { register() }
        }, row(10))
        form.addView(label("Las cuentas docentes se gestionan desde administración.", 13f, secondary), row(8))
    }

    private fun hero(configureServer: () -> Unit): FrameLayout = FrameLayout(context).apply {
        addView(ImageView(context).apply {
            loadArtwork(R.drawable.smartia_login_hero)
            scaleType = ImageView.ScaleType.CENTER_CROP
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(-1, -1))
        addView(View(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(navy, color("#cc211d50"), color("#8c211d50"))
            )
        }, FrameLayout.LayoutParams(-1, -1))

        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(24))
            addView(Button(context).apply {
                text = "Configurar servidor"
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.TRANSPARENT)
                minimumHeight = dp(40)
                setOnClickListener { configureServer() }
            }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.END })
            val titleView = TextView(context).apply {
                val spannable = android.text.SpannableString("SmartIA").apply {
                    setSpan(android.text.style.ForegroundColorSpan(Color.WHITE), 0, 5, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(android.text.style.ForegroundColorSpan(turquoise), 5, 7, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                text = spannable
                textSize = 46f
                typeface = Typeface.create("serif", Typeface.BOLD)
                letterSpacing = -0.02f
                setSingleLine(true)
                gravity = Gravity.START
                alpha = 0f
                translationY = dp(8).toFloat()
                post {
                    animate().alpha(1f).translationY(0f).setDuration(250).start()
                }
            }
            addView(titleView, row(12))
            addView(label("Prácticas y tutoría con Kairos", 15f, Color.WHITE), row(4))
        }, FrameLayout.LayoutParams(-1, -2))
    }

    private fun emailField(form: LinearLayout, title: String): Pair<TextInputEditText, TextInputLayout> {
        val wrapper = TextInputLayout(context, null, MaterialR.attr.textInputStyle).apply {
            hint = title
            setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE)
            setBoxStrokeColor(blue)
            setDefaultHintTextColor(ColorStateList.valueOf(secondary))
            setBoxCornerRadii(dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat())
            setBoxStrokeWidth(dp(1))
            setBoxStrokeWidthFocused(dp(2))
            setStartIconDrawable(R.drawable.sia_mail)
            setStartIconTintList(ColorStateList.valueOf(secondary))
        }
        val input = TextInputEditText(wrapper.context).apply {
            id = View.generateViewId()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setTextColor(ink)
            setSingleLine(true)

            setOnFocusChangeListener { _, hasFocus ->
                val targetStroke = if (hasFocus) turquoise else blue
                val targetIcon = if (hasFocus) turquoise else secondary
                if (ValueAnimator.areAnimatorsEnabled()) {
                    ValueAnimator.ofArgb(if (hasFocus) blue else turquoise, targetStroke).apply {
                        duration = 200
                        addUpdateListener { anim -> wrapper.setBoxStrokeColor(anim.animatedValue as Int) }
                        start()
                    }
                    ValueAnimator.ofArgb(if (hasFocus) secondary else turquoise, targetIcon).apply {
                        duration = 200
                        addUpdateListener { anim -> wrapper.setStartIconTintList(ColorStateList.valueOf(anim.animatedValue as Int)) }
                        start()
                    }
                } else {
                    wrapper.setBoxStrokeColor(targetStroke)
                    wrapper.setStartIconTintList(ColorStateList.valueOf(targetIcon))
                }

                if (!hasFocus) {
                    val emailText = text.toString().trim()
                    if (emailText.isNotEmpty() && !android.util.Patterns.EMAIL_ADDRESS.matcher(emailText).matches()) {
                        wrapper.error = "Correo electrónico inválido"
                    } else {
                        wrapper.error = null
                    }
                }
            }

            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val emailText = s?.toString()?.trim().orEmpty()
                    if (emailText.isNotEmpty()) {
                        if (android.util.Patterns.EMAIL_ADDRESS.matcher(emailText).matches()) {
                            wrapper.error = null
                            wrapper.setEndIconMode(TextInputLayout.END_ICON_CUSTOM)
                            wrapper.setEndIconDrawable(R.drawable.sia_check)
                            wrapper.setEndIconTintList(ColorStateList.valueOf(turquoise))
                        } else {
                            wrapper.setEndIconMode(TextInputLayout.END_ICON_NONE)
                        }
                    } else {
                        wrapper.error = null
                        wrapper.setEndIconMode(TextInputLayout.END_ICON_NONE)
                    }
                }
                override fun afterTextChanged(s: android.text.Editable?) = Unit
            })
        }
        wrapper.addView(input, LinearLayout.LayoutParams(-1, -2))
        form.addView(wrapper, row(16))
        return Pair(input, wrapper)
    }

    private fun field(form: LinearLayout, title: String, variation: Int, margin: Int): TextInputEditText {
        val wrapper = TextInputLayout(context, null, MaterialR.attr.textInputStyle).apply {
            hint = title
            setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE)
            setBoxStrokeColor(blue)
            setDefaultHintTextColor(ColorStateList.valueOf(secondary))
            setBoxCornerRadii(dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat())
            setBoxStrokeWidth(dp(1))
            setBoxStrokeWidthFocused(dp(2))
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
                setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE)
            }
        }
        val input = TextInputEditText(wrapper.context).apply {
            id = View.generateViewId()
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or variation
            setTextColor(ink)
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
                transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
            }
        }
        wrapper.addView(input, LinearLayout.LayoutParams(-1, -2))
        if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
            input.transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
        }
        form.addView(wrapper, row(margin))
        return input
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(context).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
        }

    private fun row(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun dp(value: Int) = (context.resources.displayMetrics.density * value).toInt()
    private fun color(value: String) = Color.parseColor(value)
}
