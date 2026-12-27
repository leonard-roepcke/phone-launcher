package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.R
import io.github.leonardroepcke.launcher.core.Palette
import io.github.leonardroepcke.launcher.core.Theme
import io.github.leonardroepcke.launcher.core.defaultThemeName
import io.github.leonardroepcke.launcher.core.themeNamed
import io.github.leonardroepcke.launcher.core.tintMatrix

@OptIn(ExperimentalTextApi::class)
private fun outfitWeight(weight: FontWeight): Font =
    Font(R.font.outfit, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val outfit = FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map(::outfitWeight))

class UiPalette(palette: Palette) {
    val background = Color(palette.background)
    val foreground = Color(palette.foreground)
    val prompt = Color(palette.prompt)
    val error = Color(palette.error)
    val dim = Color(palette.dim)
    val accent = Color(palette.accent)
    val keyBackground = Color(palette.keyBackground)
    val keyText = Color(palette.keyText)
    val keyBorder = Color(palette.keyBorder)
    val accentSoft = lerp(keyBackground, accent, 0.16f)
    val iconTint = ColorFilter.colorMatrix(ColorMatrix(tintMatrix(palette.iconTint)))
    val baseStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, color = foreground)
    val uiStyle = TextStyle(fontFamily = outfit, fontSize = 15.sp, color = keyText)
}

val LocalPalette = staticCompositionLocalOf { UiPalette(themeNamed(defaultThemeName)!!.palette) }

@Composable
fun TerminalTheme(theme: Theme, content: @Composable () -> Unit) {
    val palette = remember(theme) { UiPalette(theme.palette) }
    CompositionLocalProvider(LocalPalette provides palette, content = content)
}

internal val background: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.background
internal val promptColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.prompt
internal val outputColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.foreground
internal val errorColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.error
internal val dimColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.dim
internal val accentColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
internal val keyBackground: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.keyBackground
internal val keyTextColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.keyText
internal val keyBorder: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.keyBorder
internal val iconTint: ColorFilter @Composable @ReadOnlyComposable get() = LocalPalette.current.iconTint
internal val baseStyle: TextStyle @Composable @ReadOnlyComposable get() = LocalPalette.current.baseStyle

internal val accentSoft: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accentSoft
internal val uiStyle: TextStyle @Composable @ReadOnlyComposable get() = LocalPalette.current.uiStyle

internal val titleStyle: TextStyle
    @Composable @ReadOnlyComposable get() = uiStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
internal val captionStyle: TextStyle
    @Composable @ReadOnlyComposable get() = uiStyle.copy(fontSize = 12.sp, color = dimColor)
internal val tileStyle: TextStyle @Composable @ReadOnlyComposable get() = uiStyle.copy(fontSize = 13.sp)

internal val controlShape = RoundedCornerShape(14.dp)
internal val pillShape = RoundedCornerShape(50)
internal const val fastMillis = 150
internal const val mediumMillis = 300

@Composable
@ReadOnlyComposable
internal fun Modifier.panel(): Modifier =
    clip(controlShape).background(keyBackground).border(1.dp, keyBorder, controlShape).padding(8.dp)
