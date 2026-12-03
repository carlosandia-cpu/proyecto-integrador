package pe.tecsup.smartia.ui.navigation

import android.content.Context
import android.content.res.ColorStateList
import android.view.ContextThemeWrapper
import com.google.android.material.R as MaterialR
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView

internal enum class TeacherTab(val screen: String, val label: String, val icon: Int) {
    HOME("home", "Inicio", android.R.drawable.ic_menu_view),
    SECCIONES("secciones", "Secciones", android.R.drawable.ic_menu_agenda),
    ESTUDIANTES("estudiantes", "Estudiantes", android.R.drawable.ic_menu_sort_by_size),
    EVALUACIONES("evaluaciones", "Evaluaciones", android.R.drawable.ic_menu_edit),
    PROFILE("profile", "Perfil", android.R.drawable.ic_menu_myplaces);

    val menuId: Int get() = ordinal + 1
}

internal fun Context.teacherNavigation(
    current: TeacherTab,
    darkMode: Boolean,
    surface: Int,
    foreground: Int,
    accent: Int,
    navigate: (TeacherTab) -> Unit
): BottomNavigationView {
    val theme = if (darkMode) MaterialR.style.Theme_Material3_Dark_NoActionBar
        else MaterialR.style.Theme_Material3_Light_NoActionBar
    val themedContext = ContextThemeWrapper(this, theme)
    val colors = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(accent, foreground)
    )

    return BottomNavigationView(themedContext).apply {
        setBackgroundColor(surface)
        elevation = 6 * resources.displayMetrics.density
        labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_LABELED
        itemIconTintList = colors
        itemTextColor = colors
        for (tab in TeacherTab.entries) {
            menu.add(0, tab.menuId, tab.ordinal, tab.label).setIcon(tab.icon)
        }
        selectedItemId = current.menuId
        setOnItemSelectedListener { item ->
            if (item.itemId == current.menuId) {
                true
            } else {
                navigate(TeacherTab.entries.first { it.menuId == item.itemId })
                false
            }
        }
    }
}
