package io.github.leonardroepcke.launcher.core

data class Palette(
    val background: Long,
    val foreground: Long,
    val prompt: Long,
    val error: Long,
    val dim: Long,
    val accent: Long,
    val keyBackground: Long,
    val keyText: Long,
    val keyBorder: Long,
    val iconTint: Long,
)

data class Theme(val name: String, val palette: Palette)

const val defaultThemeName = "moss-night"

val themes: List<Theme> = listOf(
    Theme(
        "moss-night",
        Palette(
            background = 0xFF1A1B26, foreground = 0xFFC0CAF5, prompt = 0xFFA3B57E, error = 0xFFF7768E,
            dim = 0xFF8B93BD, accent = 0xFFA3B57E, keyBackground = 0xFF24283B, keyText = 0xFFC0CAF5,
            keyBorder = 0xFF343A5A, iconTint = 0xFFC0CAF5,
        ),
    ),
    Theme(
        "green",
        Palette(
            background = 0xFF000000, foreground = 0xFFD0D0D0, prompt = 0xFF4AF626, error = 0xFFFF5555,
            dim = 0xFF808080, accent = 0xFF4AF626, keyBackground = 0xFF000000, keyText = 0xFF4AF626,
            keyBorder = 0xFF1F5F12, iconTint = 0xFF4AF626,
        ),
    ),
    Theme(
        "amber",
        Palette(
            background = 0xFF0D0800, foreground = 0xFFE8C07A, prompt = 0xFFFFB000, error = 0xFFFF6E40,
            dim = 0xFF8A6A2E, accent = 0xFFFFB000, keyBackground = 0xFF0D0800, keyText = 0xFFFFB000,
            keyBorder = 0xFF5C3F00, iconTint = 0xFFFFB000,
        ),
    ),
    Theme(
        "tokyo-night",
        Palette(
            background = 0xFF1A1B26, foreground = 0xFFC0CAF5, prompt = 0xFF7AA2F7, error = 0xFFF7768E,
            dim = 0xFF565F89, accent = 0xFFBB9AF7, keyBackground = 0xFF24283B, keyText = 0xFFC0CAF5,
            keyBorder = 0xFF414868, iconTint = 0xFF7AA2F7,
        ),
    ),
    Theme(
        "gruvbox",
        Palette(
            background = 0xFF282828, foreground = 0xFFEBDBB2, prompt = 0xFFB8BB26, error = 0xFFFB4934,
            dim = 0xFF928374, accent = 0xFFFABD2F, keyBackground = 0xFF3C3836, keyText = 0xFFEBDBB2,
            keyBorder = 0xFF504945, iconTint = 0xFFFABD2F,
        ),
    ),
    Theme(
        "catppuccin-mocha",
        Palette(
            background = 0xFF1E1E2E, foreground = 0xFFCDD6F4, prompt = 0xFFA6E3A1, error = 0xFFF38BA8,
            dim = 0xFF6C7086, accent = 0xFFCBA6F7, keyBackground = 0xFF313244, keyText = 0xFFCDD6F4,
            keyBorder = 0xFF45475A, iconTint = 0xFF89B4FA,
        ),
    ),
    Theme(
        "nord",
        Palette(
            background = 0xFF2E3440, foreground = 0xFFD8DEE9, prompt = 0xFF88C0D0, error = 0xFFBF616A,
            dim = 0xFF7B88A1, accent = 0xFF81A1C1, keyBackground = 0xFF3B4252, keyText = 0xFFECEFF4,
            keyBorder = 0xFF4C566A, iconTint = 0xFF88C0D0,
        ),
    ),
    Theme(
        "solarized-light",
        Palette(
            background = 0xFFFDF6E3, foreground = 0xFF586E75, prompt = 0xFF859900, error = 0xFFDC322F,
            dim = 0xFF93A1A1, accent = 0xFF268BD2, keyBackground = 0xFFEEE8D5, keyText = 0xFF586E75,
            keyBorder = 0xFFC9C2AE, iconTint = 0xFF268BD2,
        ),
    ),
)

val themeNames: List<String> = themes.map { it.name }

fun themeNamed(name: String): Theme? = themes.find { it.name == name.lowercase() }

fun themeOf(config: Config): Theme = themeNamed(config.theme) ?: themes.first { it.name == defaultThemeName }

fun themeListLines(current: String): List<String> =
    themes.map { if (it.name == current) "* ${it.name}" else "  ${it.name}" }

private fun channel(color: Long, shift: Int): Float = ((color shr shift) and 0xFF).toFloat() / 255f

fun relativeLuminance(color: Long): Float =
    0.299f * channel(color, 16) + 0.587f * channel(color, 8) + 0.114f * channel(color, 0)

fun isLight(palette: Palette): Boolean = relativeLuminance(palette.background) > 0.5f

private val lumaWeights = listOf(0.299f, 0.587f, 0.114f)

fun tintMatrix(tint: Long): FloatArray {
    val colorRows = listOf(16, 8, 0).flatMap { shift ->
        lumaWeights.map { weight -> weight * channel(tint, shift) } + listOf(0f, 0f)
    }
    return (colorRows + listOf(0f, 0f, 0f, 1f, 0f)).toFloatArray()
}
