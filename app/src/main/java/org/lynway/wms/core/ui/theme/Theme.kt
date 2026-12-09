package org.lynway.wms.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import org.lynway.wms.core.ui.theme.AmberAccent

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

val AmberAccent = Color(0xFFB87314)
val AmberHover = Color(0xFFC97E18)
val StatusSuccess = Color(0xFF2E9E5B)
val StatusDanger = Color(0xFFC94624)
val BrandGraphite = Color(0xFF353531)

val DarkColors = darkColorScheme(
    background = Color(0xFF090908),       // Фон экрана
    surface = Color(0xFF111110),          // Карточки товаров
    surfaceVariant = Color(0xFF181816),   // Поля ввода и плашки статусов
    outline = Color(0xFF262623),          // Тонкие границы карточек
    outlineVariant = BrandGraphite,       // Выделенные рамки (ячейки)

    onBackground = Color(0xFFF5F5F3),     // Основной текст
    onSurface = Color(0xFFF5F5F3),        // Текст на карточках
    onSurfaceVariant = Color(0xFFA8A8A2), // Второстепенный текст (подписи)

    primary = AmberAccent,                // Главные кнопки (Подтвердить скан)
    onPrimary = Color(0xFF111110),        // Темный текст на янтарной кнопке

    secondary = BrandGraphite,            // Второстепенные кнопки
    onSecondary = Color(0xFFF5F5F3),

    error = StatusDanger,                 // Ошибка сканирования / брак
    onError = Color(0xFFFFFFFF),

    primaryContainer = AmberAccent,       // FAB
    onPrimaryContainer = Color(0xFF111110)
)


// Светлая схема
val LightColors = lightColorScheme(
    background = Color(0xFFF4F4F1),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEAEAE5),
    outline = Color(0xFFDCDCD5),
    outlineVariant = Color(0xFFB8B8B0),

    onBackground = Color(0xFF1C1C19),
    onSurface = Color(0xFF1C1C19),
    onSurfaceVariant = Color(0xFF5C5C56),

    primary = AmberAccent,
    onPrimary = Color(0xFFFFFFFF),

    secondary = Color(0xFFEAEAE5),
    onSecondary = Color(0xFF1C1C19),

    error = StatusDanger,
    onError = Color(0xFFFFFFFF),

    primaryContainer = AmberAccent,       // FAB
    onPrimaryContainer = Color(0xFF111110)
)

@Composable
fun LynwayTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }


    MaterialTheme(
        colorScheme = if (useDarkTheme) DarkColors else LightColors,
        content = content,
    )
}

@Immutable
data class ExtendedColors(
    val success: Color,
    val warning: Color,
    val accentHover: Color
)

// Ex: LocalColors.current.accentHover
val LocalColors = staticCompositionLocalOf {
    ExtendedColors(
        success = StatusSuccess,
        warning = AmberAccent,
        accentHover = AmberHover
    )
}