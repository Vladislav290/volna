package io.github.volna.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.volna.core.Prefs
import io.github.volna.phone.Feel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalDark = staticCompositionLocalOf { false }
val LocalFeel = staticCompositionLocalOf { Feel(null) { Prefs(haptics = false) } }

object Hues {
    /** Own colours besides the wallpaper's: sea, forest, sun, coral, rose, violet, blue. */
    val all = listOf(172, 142, 82, 38, 5, 300, 258)

    /** One colour per paired phone, the same on the map, in the list and in the close search. */
    fun peer(i: Int, dark: Boolean): Color = tone(if (dark) 0.80f else 0.60f, if (dark) 0.13f else 0.16f, listOf(172f, 38f, 300f, 82f, 250f, 5f, 142f, 215f)[i.mod(8)])

    fun tone(l: Float, c: Float, hue: Float): Color {
        val rad = hue * PI.toFloat() / 180f
        return Color(l, c * cos(rad), c * sin(rad), 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
    }

    fun scheme(h: Float, dark: Boolean): ColorScheme {
        val a = h + 60f
        fun t(l: Float, c: Float, hue: Float = h) = tone(l, c, hue)
        return if (dark) darkColorScheme(
            primary = t(0.84f, 0.11f), onPrimary = t(0.27f, 0.06f), primaryContainer = t(0.40f, 0.085f), onPrimaryContainer = t(0.93f, 0.05f),
            secondary = t(0.82f, 0.045f), onSecondary = t(0.28f, 0.03f), secondaryContainer = t(0.35f, 0.045f), onSecondaryContainer = t(0.92f, 0.03f),
            tertiary = t(0.84f, 0.10f, a), onTertiary = t(0.28f, 0.06f, a), tertiaryContainer = t(0.41f, 0.085f, a), onTertiaryContainer = t(0.93f, 0.05f, a),
            background = t(0.17f, 0.014f), onBackground = t(0.93f, 0.008f), surface = t(0.17f, 0.014f), onSurface = t(0.93f, 0.008f),
            surfaceVariant = t(0.33f, 0.022f), onSurfaceVariant = t(0.80f, 0.02f), surfaceContainerLowest = t(0.14f, 0.012f), surfaceContainerLow = t(0.205f, 0.016f),
            surfaceContainer = t(0.235f, 0.018f), surfaceContainerHigh = t(0.275f, 0.02f), surfaceContainerHighest = t(0.32f, 0.022f),
            outline = t(0.62f, 0.018f), outlineVariant = t(0.38f, 0.02f), inverseSurface = t(0.93f, 0.01f), inverseOnSurface = t(0.25f, 0.015f), inversePrimary = t(0.47f, 0.10f),
        ) else lightColorScheme(
            primary = t(0.47f, 0.105f), onPrimary = Color.White, primaryContainer = t(0.89f, 0.08f), onPrimaryContainer = t(0.29f, 0.07f),
            secondary = t(0.48f, 0.045f), onSecondary = Color.White, secondaryContainer = t(0.91f, 0.04f), onSecondaryContainer = t(0.30f, 0.04f),
            tertiary = t(0.48f, 0.10f, a), onTertiary = Color.White, tertiaryContainer = t(0.90f, 0.07f, a), onTertiaryContainer = t(0.30f, 0.07f, a),
            background = t(0.98f, 0.008f), onBackground = t(0.22f, 0.012f), surface = t(0.98f, 0.008f), onSurface = t(0.22f, 0.012f),
            surfaceVariant = t(0.90f, 0.02f), onSurfaceVariant = t(0.43f, 0.022f), surfaceContainerLowest = Color.White, surfaceContainerLow = t(0.965f, 0.011f),
            surfaceContainer = t(0.947f, 0.014f), surfaceContainerHigh = t(0.928f, 0.017f), surfaceContainerHighest = t(0.908f, 0.02f),
            outline = t(0.58f, 0.022f), outlineVariant = t(0.84f, 0.02f), inverseSurface = t(0.30f, 0.015f), inverseOnSurface = t(0.96f, 0.01f), inversePrimary = t(0.84f, 0.10f),
        )
    }

    /** Lit pixels only where something is: the page is off, cards are barely lifted from it. */
    fun black(s: ColorScheme): ColorScheme {
        fun down(c: Color, k: Float) = Color(c.red * k, c.green * k, c.blue * k)
        return s.copy(
            background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black, surfaceContainerLow = down(s.surfaceContainerLow, 0.42f),
            surfaceContainer = down(s.surfaceContainer, 0.52f), surfaceContainerHigh = down(s.surfaceContainerHigh, 0.62f), surfaceContainerHighest = down(s.surfaceContainerHighest, 0.72f),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VolnaTheme(p: Prefs, content: @Composable () -> Unit) {
    val dark = true
    val c = LocalContext.current
    val conf = LocalConfiguration.current
    val scheme = remember(p.hue, conf) {
        val s = if (p.hue < 0) (if (dark) dynamicDarkColorScheme(c) else dynamicLightColorScheme(c)) else Hues.scheme(p.hue.toFloat(), dark)
        Hues.black(s)
    }
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { w -> WindowCompat.getInsetsController(w, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark } }
    }
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialExpressiveTheme(
            colorScheme = scheme, motionScheme = MotionScheme.expressive(),
            shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(22.dp), large = RoundedCornerShape(30.dp), extraLarge = RoundedCornerShape(40.dp)),
        ) { CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content) }
    }
}