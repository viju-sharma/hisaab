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
 * Money has its own colours: being owed is not "success" and owing is not an "error". Outside the
 * three lit cards and the charts it is the only saturated colour in the app.
 */
@Immutable
data class MoneyColors(
  val positive: Color,
  val negative: Color,
  val settled: Color,
  /** Categories in a chart. The order keeps neighbours apart for colour-blind readers. */
  val chart: List<Color>,
  val chartOther: Color,
)

/** The neutral surfaces. Black, white and grey only: colour belongs to money and to [Glow]. */
@Immutable
data class HisaabColors(
  val page: Color,
  /** Cards and lists run from [layerTop] to [layerBottom]; in light both are white. */
  val layerTop: Color,
  val layerBottom: Color,
  /** One flat colour for a layer that is drawn in pieces, where a gradient would show its seams. */
  val layerSolid: Color,
  val text: Color,
  val textDim: Color,
  val hairline: Color,
  /** Fields, and the small panes inside a lit card. */
  val chip: Color,
  /** The lit top edge of a layer. */
  val shine: Color,
  /** See-through fills, for when what is behind is blurred. */
  val barGlass: Color,
  val sheetGlass: Color,
  /** The same two, for when it is not: nearly solid, so text on them always reads. */
  val barSolid: Color,
  val sheetSolid: Color,
  val skeleton: Color,
  val shadow: Color,
)

private val LightColors =
  HisaabColors(
    page = Color(0xFFF4F4F2),
    layerTop = Color(0xFFFFFFFF),
    layerBottom = Color(0xFFFFFFFF),
    layerSolid = Color(0xFFFFFFFF),
    text = Color(0xFF111113),
    textDim = Color(0xFF6C6C74),
    hairline = Color(0x17111113),
    chip = Color(0x99FFFFFF),
    shine = Color(0xE6FFFFFF),
    barGlass = Color(0xB8FFFFFF),
    sheetGlass = Color(0xEBFFFFFF),
    barSolid = Color(0xF5FFFFFF),
    sheetSolid = Color(0xFFFFFFFF),
    skeleton = Color(0x14111113),
    shadow = Color(0x24111113),
  )
private val DarkColors =
  HisaabColors(
    page = Color(0xFF070709),
    layerTop = Color(0xFF1D1D22),
    layerBottom = Color(0xFF131316),
    layerSolid = Color(0xFF18181C),
    text = Color(0xFFFFFFFF),
    textDim = Color(0xFFA3A3AD),
    hairline = Color(0x1AFFFFFF),
    chip = Color(0x14FFFFFF),
    shine = Color(0x33FFFFFF),
    barGlass = Color(0x8C26262E),
    sheetGlass = Color(0xC71E1E24),
    barSolid = Color(0xF526262E),
    sheetSolid = Color(0xFF1E1E24),
    skeleton = Color(0x1AFFFFFF),
    shadow = Color(0x99000000),
  )

private val LightMoney =
  MoneyColors(
    positive = Color(0xFF0E7A55),
    negative = Color(0xFFC23F2A),
    settled = LightColors.textDim,
    chart = listOf(Color(0xFF257DE0), Color(0xFFF47230), Color(0xFF00B894), Color(0xFFF2A600), Color(0xFFEE7FAC)),
    chartOther = Color(0xFFA8A8B0),
  )
private val DarkMoney =
  MoneyColors(
    positive = Color(0xFF4ADE9F),
    negative = Color(0xFFFF7A66),
    settled = DarkColors.textDim,
    chart = listOf(Color(0xFF338CED), Color(0xFFE76624), Color(0xFF00A888), Color(0xFFD28E05), Color(0xFFE24D8B)),
    chartOther = Color(0xFF6E6E78),
  )

/** Which way a balance leans. It picks the words, the money colour and the light in a lit card. */
enum class Tone { Owed, Owe, Settled }

fun toneOf(minor: Long): Tone = if (minor > 0) Tone.Owed else if (minor < 0) Tone.Owe else Tone.Settled

/** The light inside a lit card: a main colour, a fainter second one, and how strong both are. */
@Immutable data class Glow(val a: Color, val b: Color, val strength: Float)

fun glowFor(tone: Tone, dark: Boolean): Glow {
  val strength = if (dark) 0.62f else 0.30f
  return when (tone) {
    Tone.Owed -> if (dark) Glow(Color(40, 214, 150), Color(56, 132, 255), strength) else Glow(Color(95, 215, 164), Color(70, 150, 255), strength)
    Tone.Owe -> if (dark) Glow(Color(255, 98, 76), Color(255, 168, 40), strength) else Glow(Color(255, 120, 96), Color(255, 176, 46), strength)
    Tone.Settled -> Glow(Color(150, 150, 160), Color(150, 150, 160), strength)
  }
}

/** Material's names, all pointing at the neutral set, so its own components match without help. */
private fun scheme(c: HisaabColors, dark: Boolean) =
  (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = c.text,
    onPrimary = c.page,
    primaryContainer = if (dark) Color(0xFF26262C) else Color(0xFFE9E9E6),
    onPrimaryContainer = c.text,
    secondary = c.textDim,
    onSecondary = c.page,
    secondaryContainer = if (dark) Color(0xFF2A2A31) else Color(0xFFE6E6E3),
    onSecondaryContainer = c.text,
    tertiary = c.text,
    onTertiary = c.page,
    tertiaryContainer = if (dark) Color(0xFF26262C) else Color(0xFFE9E9E6),
    onTertiaryContainer = c.text,
    background = c.page,
    onBackground = c.text,
    surface = c.page,
    onSurface = c.text,
    surfaceVariant = if (dark) Color(0xFF25252B) else Color(0xFFECECE9),
    onSurfaceVariant = c.textDim,
    surfaceTint = Color.Transparent,
    surfaceBright = c.layerTop,
    surfaceDim = c.page,
    surfaceContainerLowest = c.layerSolid,
    surfaceContainerLow = c.layerSolid,
    surfaceContainer = if (dark) Color(0xFF1B1B20) else Color(0xFFFFFFFF),
    surfaceContainerHigh = if (dark) Color(0xFF1E1E24) else Color(0xFFFFFFFF),
    surfaceContainerHighest = if (dark) Color(0xFF2A2A31) else Color(0xFFE6E6E3),
    outline = if (dark) Color(0xFF7C7C86) else Color(0xFF8A8A92),
    outlineVariant = c.hairline,
    error = if (dark) Color(0xFFE3513F) else Color(0xFFB72315),
    onError = if (dark) Color(0xFF13100D) else Color(0xFFFFFFFF),
    errorContainer = if (dark) Color(0xFF3E1E17) else Color(0xFFFCDFD8),
    onErrorContainer = if (dark) Color(0xFFF7B8AB) else Color(0xFF7A1F10),
    inverseSurface = c.text,
    inverseOnSurface = c.page,
    inversePrimary = c.page,
    scrim = Color.Black,
  )

private val Light = scheme(LightColors, dark = false)
private val Dark = scheme(DarkColors, dark = true)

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

/**
 * The whole app is set in four sizes. Hierarchy comes from these, weight and brightness, never from
 * a fifth size. (Initials inside an avatar or a group mark are sized from the tile, not from here.)
 */
object Type {
  /** The one big number on a screen. */
  val display = text(40, 48, FontWeight.Bold, -0.035)
  /** Screen, card and sheet titles. */
  val title = text(20, 32, FontWeight.SemiBold, -0.01)
  /** Everything readable. */
  val body = text(14, 24)
  /** Row titles and anything that needs to stand out at reading size. */
  val bodyStrong = text(14, 24, FontWeight.SemiBold)
  /** Labels and meta. */
  val caption = text(12, 16)
  val captionStrong = text(12, 16, FontWeight.Medium)
  /** A section label: caption, spaced out. The caller writes it in capitals. */
  val eyebrow = text(12, 16, FontWeight.Medium, 0.08)
}

/** Every Material slot lands on one of the four, so its components cannot bring in another size. */
internal val HisaabTypography =
  Typography(
    displayLarge = Type.display,
    displayMedium = Type.display,
    displaySmall = Type.display,
    headlineLarge = Type.title,
    headlineMedium = Type.title,
    headlineSmall = Type.title,
    titleLarge = Type.title,
    titleMedium = Type.bodyStrong,
    titleSmall = Type.bodyStrong,
    bodyLarge = Type.body,
    bodyMedium = Type.body,
    bodySmall = Type.caption,
    labelLarge = Type.bodyStrong,
    labelMedium = Type.captionStrong,
    labelSmall = Type.captionStrong,
  )

/** 8 for small controls, 16 for chips, fields and marks, 24 for cards and lists, 32 for lit cards and the bar. */
internal val Corners =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

private val LocalMoney = staticCompositionLocalOf { LightMoney }
private val LocalDark = staticCompositionLocalOf { false }
private val LocalColors = staticCompositionLocalOf { LightColors }

val MaterialTheme.hisaab: HisaabColors
  @Composable get() = LocalColors.current

val MaterialTheme.money: MoneyColors
  @Composable get() = LocalMoney.current

val MaterialTheme.isDark: Boolean
  @Composable get() = LocalDark.current

/** Fast away, slow to land. The same curve the web app uses. */
val Settle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
fun ThemeChoice.isDark(): Boolean =
  when (this) {
    ThemeChoice.System -> isSystemInDarkTheme()
    ThemeChoice.Light -> false
    ThemeChoice.Dark -> true
  }

@Composable
fun HisaabTheme(dark: Boolean, content: @Composable () -> Unit) {
  CompositionLocalProvider(
    LocalMoney provides if (dark) DarkMoney else LightMoney,
    LocalColors provides if (dark) DarkColors else LightColors,
    LocalDark provides dark,
  ) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = HisaabTypography, shapes = Corners, content = content)
  }
}
