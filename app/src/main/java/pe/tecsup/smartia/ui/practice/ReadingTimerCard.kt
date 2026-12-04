package pe.tecsup.smartia.ui.practice

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.util.Locale

internal class ReadingTimerCard(context: Context, private val totalSeconds: Int) : LinearLayout(context) {
    private val time = TextView(context).apply {
        textSize = 34f
        typeface = Typeface.MONOSPACE
        setTextColor(Color.WHITE)
    }
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = totalSeconds
        progressTintList = ColorStateList.valueOf(Color.parseColor("#62E0DF"))
        progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#496292"))
    }

    init {
        orientation = VERTICAL
        setPadding(dp(18), dp(14), dp(18), dp(14))
        layoutParams = LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#102342"), Color.parseColor("#244AB0"))
        ).apply { cornerRadius = dp(20).toFloat() }

        addView(TextView(context).apply {
            text = "Tiempo de lectura restante"
            textSize = 14f
            setTextColor(Color.parseColor("#DAE8FF"))
        })
        addView(time)
        addView(progress, LayoutParams(-1, dp(8)).apply { topMargin = dp(8) })
        update(totalSeconds.toLong())
    }

    fun update(seconds: Long) {
        val remaining = seconds.coerceIn(0L, totalSeconds.toLong())
        time.text = String.format(Locale.ROOT, "%02d:%02d", remaining / 60, remaining % 60)
        progress.progress = remaining.toInt()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
