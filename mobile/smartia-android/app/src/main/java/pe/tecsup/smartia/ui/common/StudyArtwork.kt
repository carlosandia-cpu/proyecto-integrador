package pe.tecsup.smartia.ui.common

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import com.bumptech.glide.Glide

internal fun ImageView.loadArtwork(@DrawableRes image: Int) {
    Glide.with(this).load(image).centerCrop().into(this)
}

internal fun Context.studyBanner(@DrawableRes image: Int, heightDp: Int): ImageView {
    val density = resources.displayMetrics.density
    fun dp(value: Int) = (value * density).toInt()

    return ImageView(this).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Color.rgb(16, 35, 66))
        }
        clipToOutline = true
        layoutParams = LinearLayout.LayoutParams(-1, dp(heightDp)).apply {
            bottomMargin = dp(16)
        }
        loadArtwork(image)
    }
}
