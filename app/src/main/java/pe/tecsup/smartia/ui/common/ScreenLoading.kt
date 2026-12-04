package pe.tecsup.smartia.ui.common

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.ViewCompat
import pe.tecsup.smartia.R

internal fun FrameLayout.showScreenLoading(message: String, darkMode: Boolean, screenId: String = "", existingOverlay: View? = null): View {
    val context: Context = context
    fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    if (existingOverlay != null && existingOverlay.parent == this) {
        val tv = existingOverlay.findViewWithTag<TextView>("loading_message_tag")
        tv?.text = message
        return existingOverlay
    }

    val overlay = FrameLayout(context).apply {
        setBackgroundColor(Color.parseColor(if (darkMode) "#18182b" else "#f8f5ef"))
        isClickable = true
        isFocusable = true
        ViewCompat.setAccessibilityPaneTitle(this, message)
        // Cobertura opaca desde el primer fotograma.
    }

    val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(20), dp(20), dp(20), dp(20))
    }

    val surfaceColor = Color.parseColor(if (darkMode) "#25233a" else "#FFFFFF")
    val placeholderColor = Color.parseColor(if (darkMode) "#302b49" else "#ebe5f8")
    val textColor = Color.parseColor(if (darkMode) "#faf7ff" else "#211c38")

    val pulseAnimation = AlphaAnimation(0.4f, 1f).apply {
        duration = 800
        repeatMode = Animation.REVERSE
        repeatCount = Animation.INFINITE
    }

    if (screenId == "chats" || screenId == "chat" || message.contains("Kairos", ignoreCase = true)) {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(24), dp(28), dp(24))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(surfaceColor)
                setStroke(dp(1), Color.parseColor(if (darkMode) "#302b49" else "#ded9e8"))
            }

            addView(ImageView(context).apply {
                loadArtwork(R.drawable.kairos_avatar)
                scaleType = ImageView.ScaleType.CENTER_CROP
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.rgb(16, 35, 66))
                }
                clipToOutline = true
            }, LinearLayout.LayoutParams(dp(64), dp(64)).apply { bottomMargin = dp(16) })

            addView(ProgressBar(context).apply {
                indeterminateTintList = ColorStateList.valueOf(Color.parseColor(if (darkMode) "#f4ba55" else "#43358c"))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(dp(36), dp(36)).apply { bottomMargin = dp(12) })

            addView(TextView(context).apply {
                tag = "loading_message_tag"
                text = if (message.contains("Kairos", ignoreCase = true)) message else "Kairos está preparando su respuesta…"
                setTextColor(textColor)
                textSize = 15f
                setTypeface(null, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(-1, -2))
        }
        container.addView(card, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
    } else {
        container.addView(TextView(context).apply {
            tag = "loading_message_tag"
            text = message
            setTextColor(textColor)
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        val count = if (screenId == "catalog") 3 else if (screenId == "profile") 2 else 3
        for (i in 0 until count) {
            val skeletonCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(surfaceColor)
                    setStroke(dp(1), Color.parseColor(if (darkMode) "#302b49" else "#ded9e8"))
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
                startAnimation(pulseAnimation)

                addView(View(context).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(6).toFloat()
                        setColor(placeholderColor)
                    }
                }, LinearLayout.LayoutParams(dp(180), dp(16)).apply { bottomMargin = dp(10) })

                addView(View(context).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(4).toFloat()
                        setColor(placeholderColor)
                    }
                }, LinearLayout.LayoutParams(-1, dp(12)))
            }
            container.addView(skeletonCard)
        }
    }

    overlay.addView(container, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).apply {
        marginStart = dp(24)
        marginEnd = dp(24)
    })

    addView(overlay, FrameLayout.LayoutParams(-1, -1))
    return overlay
}
