package pe.tecsup.smartia.ui.common

import android.view.View
import android.view.Window
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

internal fun View.applySafeArea(consume: Boolean = false) {
    val left = paddingLeft
    val top = paddingTop
    val right = paddingRight
    val bottom = paddingBottom

    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val safe = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
        view.setPadding(
            left + safe.left,
            top + safe.top,
            right + safe.right,
            bottom + maxOf(safe.bottom, keyboard.bottom)
        )
        if (consume) WindowInsetsCompat.CONSUMED else insets
    }
}

internal fun Window.setSystemBarIcons(darkIcons: Boolean) {
    val controller = WindowCompat.getInsetsController(this, decorView)
    controller.isAppearanceLightStatusBars = darkIcons
    controller.isAppearanceLightNavigationBars = darkIcons
}
