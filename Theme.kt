package uz.dinov.auralis.ui

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import android.graphics.drawable.BitmapDrawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.dinov.auralis.R
import uz.dinov.auralis.data.Artwork
import uz.dinov.auralis.data.Track

/** AURALIS dizayn tizimi ranglari (brend palitrasi). */
object Aur {
    val Obsidian = Color(0xFF080B14)
    val Obsidian2 = Color(0xFF101523)
    val Card = Color(0xFF161D2D)
    val Cyan = Color(0xFF00D9FF)
    val Blue = Color(0xFF387BFF)
    val Violet = Color(0xFF8155FF)
    val Magenta = Color(0xFFD946EF)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF94A3B8)
    val TextTertiary = Color(0xFF64748B)
    val Glass = Color(0x0FFFFFFF)
    val GlassStrong = Color(0x1AFFFFFF)
    val Stroke = Color(0x24FFFFFF)
    val Danger = Color(0xFFFF5C7A)
}

@Immutable
data class AccentColors(val primary: Color, val secondary: Color)

@Immutable
data class ThemeFlags(val amoled: Boolean, val animationLevel: Int) {
    val background: Color get() = if (amoled) Color.Black else Aur.Obsidian
    val animations: Boolean get() = animationLevel > 0
}

val LocalAccent = staticCompositionLocalOf { AccentColors(Aur.Cyan, Aur.Violet) }
val LocalThemeFlags = staticCompositionLocalOf { ThemeFlags(false, 2) }

val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
)
val Unbounded = FontFamily(Font(R.font.unbounded_semibold, FontWeight.SemiBold))

private fun style(size: Int, weight: FontWeight, line: Int = (size * 1.3f).toInt(), spacing: Float = 0f, family: FontFamily = Manrope) =
    TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp)

val AuralisTypography = Typography(
    displayLarge = style(44, FontWeight.SemiBold, 52, -0.5f, Unbounded),
    displayMedium = style(34, FontWeight.SemiBold, 42, -0.25f, Unbounded),
    displaySmall = style(28, FontWeight.Bold, 34),
    headlineLarge = style(30, FontWeight.Bold, 36, -0.3f),
    headlineMedium = style(26, FontWeight.Bold, 32, -0.2f),
    headlineSmall = style(22, FontWeight.Bold, 28),
    titleLarge = style(20, FontWeight.Bold, 26),
    titleMedium = style(16, FontWeight.SemiBold, 22),
    titleSmall = style(14, FontWeight.SemiBold, 20),
    bodyLarge = style(16, FontWeight.Normal, 24),
    bodyMedium = style(14, FontWeight.Normal, 20),
    bodySmall = style(12, FontWeight.Normal, 16),
    labelLarge = style(14, FontWeight.SemiBold, 20, 0.1f),
    labelMedium = style(12, FontWeight.SemiBold, 16, 0.3f),
    labelSmall = style(11, FontWeight.Medium, 14, 0.4f),
)

@Composable
fun AuralisTheme(flags: ThemeFlags, accent: AccentColors, content: @Composable () -> Unit) {
    val primary by animateColorAsState(accent.primary, tween(900), label = "accentPrimary")
    val secondary by animateColorAsState(accent.secondary, tween(900), label = "accentSecondary")
    val scheme = darkColorScheme(
        primary = primary,
        onPrimary = Aur.Obsidian,
        secondary = secondary,
        onSecondary = Aur.TextPrimary,
        tertiary = Aur.Magenta,
        background = flags.background,
        onBackground = Aur.TextPrimary,
        surface = if (flags.amoled) Color.Black else Aur.Obsidian2,
        onSurface = Aur.TextPrimary,
        surfaceVariant = Aur.Card,
        onSurfaceVariant = Aur.TextSecondary,
        surfaceContainer = Aur.Card,
        surfaceContainerHigh = Color(0xFF1B2335),
        surfaceContainerHighest = Color(0xFF222B40),
        outline = Aur.Stroke,
        outlineVariant = Color(0x14FFFFFF),
        error = Aur.Danger,
    )
    MaterialTheme(colorScheme = scheme, typography = AuralisTypography) {
        CompositionLocalProvider(
            LocalContentColor provides Aur.TextPrimary,
            LocalAccent provides AccentColors(primary, secondary),
            LocalThemeFlags provides flags,
            content = content,
        )
    }
}

/**
 * Albom muqovasidan olingan nozik aksent (brend ranglari bilan aralashtirilgan — identitet saqlanadi).
 */
@Composable
fun rememberArtworkAccent(track: Track?): AccentColors {
    val context = LocalContext.current
    var accent by remember { mutableStateOf(AccentColors(Aur.Cyan, Aur.Violet)) }
    LaunchedEffect(track?.id) {
        if (track == null) { accent = AccentColors(Aur.Cyan, Aur.Violet); return@LaunchedEffect }
        val bmp = withContext(Dispatchers.IO) {
            val req = ImageRequest.Builder(context).data(Artwork.of(track)).size(160).allowHardware(false).build()
            ((context.imageLoader.execute(req) as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
        }
        accent = if (bmp == null) AccentColors(Aur.Cyan, Aur.Violet) else withContext(Dispatchers.Default) { accentFrom(bmp) }
    }
    return accent
}

fun accentFrom(bmp: Bitmap): AccentColors {
    val p = Palette.from(bmp).maximumColorCount(16).generate()
    val main = p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.dominantSwatch ?: return AccentColors(Aur.Cyan, Aur.Violet)
    val second = p.darkVibrantSwatch ?: p.mutedSwatch ?: main
    fun glow(rgb: Int, brand: Color): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(rgb, hsl)
        hsl[1] = hsl[1].coerceIn(0.55f, 0.95f)
        hsl[2] = hsl[2].coerceIn(0.55f, 0.68f)
        val c = Color(ColorUtils.HSLToColor(hsl))
        return lerp(brand, c, 0.6f)
    }
    return AccentColors(glow(main.rgb, Aur.Cyan), glow(second.rgb, Aur.Violet))
}

fun Color.hex(): String = String.format("#%06X", 0xFFFFFF and toArgb())
