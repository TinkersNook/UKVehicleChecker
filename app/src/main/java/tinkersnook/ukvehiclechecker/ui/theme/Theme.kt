package tinkersnook.ukvehiclechecker.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import tinkersnook.ukvehiclechecker.domain.Appearance

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6E74),
    onPrimary = Color.White,
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF14212B),
    surface = Color.White,
    onSurface = Color(0xFF14212B),
    onSurfaceVariant = Color(0xFF4A5A66),
    secondaryContainer = Color(0xFFE4EEF0),
    onSecondaryContainer = Color(0xFF0B4F54),
    outlineVariant = Color(0xFFD5DDE3),
    error = Color(0xFFA12A2A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4DB6BD),
    onPrimary = Color(0xFF00363A),
    background = Color(0xFF0F1417),
    onBackground = Color(0xFFE1E3E5),
    surface = Color(0xFF0F1417),
    onSurface = Color(0xFFE1E3E5),
    onSurfaceVariant = Color(0xFFBFC8CA),
    secondaryContainer = Color(0xFF1F3A3D),
    onSecondaryContainer = Color(0xFFCCE8EA),
    outlineVariant = Color(0xFF3F484A),
    error = Color(0xFFFFB4AB),
)

/**
 * The fixed palettes for the Colours setting. The app only uses a main colour and an alert colour, so each palette
 * changes those two and derives the tints. Colour-blind palettes avoid pairing red with green, or blue with yellow.
 * Unverified: chosen from published colour-blind-safe palettes, not tested by anyone with colour blindness.
 */
object Palettes {
    val mainChoices: List<Int> =
        listOf(0xFF0B6E74, 0xFF0072B2, 0xFF2E7D32, 0xFF6A1B9A, 0xFFC2185B, 0xFFE65100, 0xFF455A64, 0xFF000000).map { it.toInt() }
    val alertChoices: List<Int> =
        listOf(0xFFC62828, 0xFFD55E00, 0xFFE69F00, 0xFFC2185B, 0xFF6A1B9A, 0xFF000000, 0xFF0072B2, 0xFF2E7D32).map { it.toInt() }

    private fun tinted(base: ColorScheme, primary: Color, alert: Color, dark: Boolean): ColorScheme = base.copy(
        primary = primary,
        onPrimary = if (primary.luminance() > 0.5f) Color.Black else Color.White,
        secondaryContainer = lerp(base.surface, primary, if (dark) 0.28f else 0.14f),
        onSecondaryContainer = if (dark) lerp(primary, Color.White, 0.6f) else lerp(primary, Color.Black, 0.35f),
        error = alert,
        errorContainer = lerp(base.surface, alert, if (dark) 0.3f else 0.16f),
        onErrorContainer = base.onSurface,
    )

    /** Null for Standard, which follows the phone. */
    fun scheme(appearance: Appearance, dark: Boolean, customMain: Int, customAlert: Int): ColorScheme? {
        val base = if (dark) DarkColors else LightColors
        return when (appearance) {
            Appearance.STANDARD -> null
            Appearance.DEUTAN ->
                if (dark) tinted(base, Color(0xFF56B4E9), Color(0xFFFFA566), true) else tinted(base, Color(0xFF0072B2), Color(0xFFD55E00), false)
            Appearance.PROTAN ->
                if (dark) tinted(base, Color(0xFF56B4E9), Color(0xFFFFC857), true) else tinted(base, Color(0xFF0072B2), Color(0xFFB07400), false)
            Appearance.TRITAN ->
                if (dark) tinted(base, Color(0xFF81C784), Color(0xFFFF8A80), true) else tinted(base, Color(0xFF2E7D32), Color(0xFFC62828), false)
            Appearance.MONOCHROME ->
                if (dark) tinted(base, Color(0xFFE0E0E0), Color.White, true) else tinted(base, Color(0xFF212121), Color.Black, false)
            Appearance.CUSTOM -> tinted(base, Color(customMain), Color(customAlert), dark)
        }
    }

    /** Five colours shown beside each option: main, accent, alert, alert background, text. */
    fun swatches(appearance: Appearance, customMain: Int, customAlert: Int): List<Color> {
        val s = scheme(appearance, false, customMain, customAlert) ?: LightColors
        return listOf(s.primary, s.secondaryContainer, s.error, s.errorContainer, s.onSurface)
    }
}

/** Background and text colours for warnings. Orange in Standard; the other palettes use their own alert colour. */
/** container and onContainer are for filled buttons and cards; accent is orange text or icon colour for delete actions. */
data class WarningColors(val container: Color, val onContainer: Color, val accent: Color)

val LocalWarningColors = staticCompositionLocalOf { WarningColors(Color(0xFFFFCC80), Color(0xFF2B1700), Color(0xFFC25E00)) }

/**
 * Standard follows the phone: light or dark from system settings, and on Android 12 and later the wallpaper colours.
 * The other appearances are fixed palettes that still follow the phone's light or dark setting. Not run on a device.
 */
@Composable
fun AppTheme(
    appearance: Appearance = Appearance.STANDARD,
    customMain: Int = 0xFF0B6E74.toInt(),
    customAlert: Int = 0xFFC62828.toInt(),
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = Palettes.scheme(appearance, darkTheme, customMain, customAlert) ?: when {
        Build.VERSION.SDK_INT >= 31 -> if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    val warning = when {
        appearance != Appearance.STANDARD -> WarningColors(colors.errorContainer, colors.onErrorContainer, colors.error)
        darkTheme -> WarningColors(Color(0xFF8A4B00), Color(0xFFFFEDD9), Color(0xFFFFAB40))
        else -> WarningColors(Color(0xFFFFCC80), Color(0xFF2B1700), Color(0xFFC25E00))
    }
    CompositionLocalProvider(LocalWarningColors provides warning) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
