package site.hisaab.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import site.hisaab.app.R
import site.hisaab.app.data.ThemeChoice

/**
 * Money has its own colours: being owed is not "success" and owing is not an "error". The values are
 * app/globals.css converted to sRGB.
 */
@Immutable
data class MoneyColors(
  val positive: Color,
  val positiveSoft: Color,
  val negative: Color,
  val negativeSoft: Color,
  val settled: Color,
  val brand: Color,
  val onBrand: Color,
  /** Categories in a chart. The order keeps neighbours apart for colour-blind readers. */
  val chart: List<Color>,
  val chartOther: Color,
)

private val LightMoney =
  MoneyColors(
    positive = Color(0xFF166040),
    positiveSoft = Color(0xFFD4E9DD),
    negative = Color(0xFFA52F18),
    negativeSoft = Color(0xFFFCDFD8),
    settled = Color(0xFF67625C),
    brand = Color(0xFFF3A230),
    onBrand = Color(0xFF2B1401),
    chart = listOf(Color(0xFF257DE0), Color(0xFFF47230), Color(0xFF00B894), Color(0xFFF2A600), Color(0xFFEE7FAC)),
    chartOther = Color(0xFFA8A198),
  )
private val DarkMoney =
  MoneyColors(
    positive = Color(0xFF5BBB8C),
    positiveSoft = Color(0xFF132C1F),
    negative = Color(0xFFEC775F),
    negativeSoft = Color(0xFF3E1E17),
    settled = Color(0xFF9E9992),
    brand = Color(0xFFFFB03B),
    onBrand = Color(0xFF260F00),
    chart = listOf(Color(0xFF338CED), Color(0xFFE76624), Color(0xFF00A888), Color(0xFFD28E05), Color(0xFFE24D8B)),
    chartOther = Color(0xFF6F6A63),
  )

private val Light =
  lightColorScheme(
    primary = Color(0xFF171310),
    onPrimary = Color(0xFFF6F3ED),
    primaryContainer = Color(0xFFE9E6DE),
    onPrimaryContainer = Color(0xFF171310),
    secondary = Color(0xFF5C554F),
    onSecondary = Color(0xFFF6F3ED),
    secondaryContainer = Color(0xFFE7E2D9),
    onSecondaryContainer = Color(0xFF171310),
    tertiary = Color(0xFFF3A230),
    onTertiary = Color(0xFF2B1401),
    background = Color(0xFFF3F0E9),
    onBackground = Color(0xFF171310),
    surface = Color(0xFFF3F0E9),
    onSurface = Color(0xFF171310),
    surfaceVariant = Color(0xFFEAE7DF),
    onSurfaceVariant = Color(0xFF5C554F),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFFFCFAF6),
    surfaceContainerLow = Color(0xFFFCFAF6),
    surfaceContainer = Color(0xFFF3F0E9),
    surfaceContainerHigh = Color(0xFFFCFAF6),
    surfaceContainerHighest = Color(0xFFEAE7DF),
    outline = Color(0xFFA8A198),
    outlineVariant = Color(0xFFD1CBC3),
    error = Color(0xFFB72315),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCDFD8),
    onErrorContainer = Color(0xFF7A1F10),
    inverseSurface = Color(0xFF171310),
    inverseOnSurface = Color(0xFFF6F3ED),
    inversePrimary = Color(0xFFFFB03B),
  )

private val DarkBackground = Color(0xFF0E0C09)
private val Dark =
  darkColorScheme(
    primary = Color(0xFFECE9E4),
    onPrimary = Color(0xFF13100D),
    primaryContainer = Color(0xFF26231F),
    onPrimaryContainer = Color(0xFFECE9E4),
    secondary = Color(0xFFA19C95),
    onSecondary = Color(0xFF13100D),
    secondaryContainer = Color(0xFF2C2823),
    onSecondaryContainer = Color(0xFFECE9E4),
    tertiary = Color(0xFFFFB03B),
    onTertiary = Color(0xFF260F00),
    background = DarkBackground,
    onBackground = Color(0xFFECE9E4),
    surface = DarkBackground,
    onSurface = Color(0xFFECE9E4),
    surfaceVariant = Color(0xFF26231F),
    onSurfaceVariant = Color(0xFFA19C95),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF171512),
    surfaceContainerLow = Color(0xFF171512),
    surfaceContainer = DarkBackground,
    surfaceContainerHigh = Color(0xFF1D1A17),
    surfaceContainerHighest = Color(0xFF26231F),
    outline = Color(0xFF6B665F),
    outlineVariant = Color(0x26FFFFFF).compositeOver(DarkBackground),
    error = Color(0xFFE3513F),
    onError = Color(0xFF13100D),
    errorContainer = Color(0xFF3E1E17),
    onErrorContainer = Color(0xFFF7B8AB),
    inverseSurface = Color(0xFFECE9E4),
    inverseOnSurface = Color(0xFF13100D),
    inversePrimary = Color(0xFF8A5200),
  )

@OptIn(ExperimentalTextApi::class)
private fun archivo(weight: FontWeight) =
  Font(R.font.archivo, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Archivo =
  FontFamily(archivo(FontWeight.Normal), archivo(FontWeight.Medium), archivo(FontWeight.SemiBold), archivo(FontWeight.Bold))

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) =
  TextStyle(
    fontFamily = Archivo,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
    // Figures line up in a column, and do not jitter while they count.
    fontFeatureSettings = "tnum",
  )

private val Type =
  Typography(
    displayLarge = text(48, 52, FontWeight.SemiBold, -0.035),
    displayMedium = text(40, 44, FontWeight.SemiBold, -0.035),
    displaySmall = text(34, 40, FontWeight.SemiBold, -0.035),
    headlineLarge = text(30, 36, FontWeight.SemiBold, -0.03),
    headlineMedium = text(26, 32, FontWeight.SemiBold, -0.03),
    headlineSmall = text(22, 28, FontWeight.SemiBold, -0.025),
    titleLarge = text(20, 26, FontWeight.SemiBold, -0.02),
    titleMedium = text(16, 22, FontWeight.Medium),
    titleSmall = text(14, 20, FontWeight.Medium),
    bodyLarge = text(16, 24),
    bodyMedium = text(14, 20),
    bodySmall = text(13, 18),
    labelLarge = text(15, 20, FontWeight.Medium),
    labelMedium = text(13, 16, FontWeight.Medium),
    labelSmall = text(12, 16, FontWeight.Medium),
  )

private val Corners =
  Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
  )

private val LocalMoney = staticCompositionLocalOf { LightMoney }
private val LocalDark = staticCompositionLocalOf { false }

val MaterialTheme.money: MoneyColors
  @Composable get() = LocalMoney.current

val MaterialTheme.isDark: Boolean
  @Composable get() = LocalDark.current

/** Fast away, slow to land. The same curve the web app uses. */
val Settle = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun ThemeChoice.isDark(): Boolean =
  when (this) {
    ThemeChoice.System -> isSystemInDarkTheme()
    ThemeChoice.Light -> false
    ThemeChoice.Dark -> true
  }

@Composable
fun HisaabTheme(dark: Boolean, content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalMoney provides if (dark) DarkMoney else LightMoney, LocalDark provides dark) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, shapes = Corners, content = content)
  }
}
