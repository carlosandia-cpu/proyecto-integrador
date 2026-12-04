package pe.tecsup.smartia.ui.home

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import pe.tecsup.smartia.R
import pe.tecsup.smartia.ui.common.studyBanner

internal class StudyDashboard(
    private val context: Context,
    private val surface: Int,
    private val ink: Int,
    private val muted: Int,
    private val border: Int
) {
    fun addTo(
        parent: LinearLayout,
        openKairos: () -> Unit,
        openPractice: () -> Unit,
        openProfile: () -> Unit,
        openContests: () -> Unit
    ) {
        parent.addView(card(
            R.drawable.kairos_avatar, 130, "Tutor Kairos",
            "Resuelve tus dudas paso a paso.", featured = true, open = openKairos
        ), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })

        val sideBySide = context.resources.configuration.screenWidthDp >= 360 &&
            context.resources.configuration.fontScale <= 1.25f
        val tiles = LinearLayout(context).apply {
            orientation = if (sideBySide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setBaselineAligned(false)
        }
        val practice = card(R.drawable.smartia_practice_banner, 84, "Prácticas",
            "Ejercicios guiados", featured = false, open = openPractice)
        val profile = card(R.drawable.smartia_profile_banner, 84, "Perfil académico",
            "Revisa tus avances", featured = false, open = openProfile)
        if (sideBySide) {
            tiles.addView(practice, LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(12) })
            tiles.addView(profile, LinearLayout.LayoutParams(0, -1, 1f))
        } else {
            tiles.addView(practice, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            tiles.addView(profile, LinearLayout.LayoutParams(-1, -2))
        }
        parent.addView(tiles, LinearLayout.LayoutParams(-1, -2))

        parent.addView(card(
            R.drawable.smartia_home_banner, 84, "Concursos",
            "Competencias y rankings", featured = false, open = openContests
        ), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
    }

    private fun card(
        image: Int,
        imageHeight: Int,
        title: String,
        description: String,
        featured: Boolean,
        open: () -> Unit
    ) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(12), dp(12), dp(16))
        val fill = GradientDrawable().apply {
            setColor(if (featured) Color.rgb(16, 35, 66) else surface)
            cornerRadius = dp(22).toFloat()
            if (!featured) setStroke(dp(1), border)
        }
        background = RippleDrawable(ColorStateList.valueOf(0x338CAEFF), fill, null)
        isFocusable = true
        contentDescription = "$title. $description"
        setOnClickListener { open() }
        addView(context.studyBanner(image, imageHeight).apply {
            if (featured) {
                val avatarSize = dp(108)
                layoutParams = LinearLayout.LayoutParams(avatarSize, avatarSize).apply {
                    bottomMargin = dp(12)
                }
            }
        })
        addView(TextView(context).apply {
            text = title
            textSize = if (featured) 22f else 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (featured) Color.WHITE else ink)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        addView(TextView(context).apply {
            text = description
            textSize = 14f
            setTextColor(if (featured) Color.rgb(218, 232, 255) else muted)
            setPadding(0, dp(4), 0, 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
    }

    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).toInt()
}
