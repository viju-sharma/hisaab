package site.hisaab.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import site.hisaab.app.R
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.isDark

/** The same muted set as lib/group-colors.ts. Ink follows the theme, so it has no fixed colour. */
val GROUP_COLORS: Map<String, Pair<Color, Color>?> =
  linkedMapOf(
    "ink" to null,
    "marigold" to (Color(0xFFF3A230) to Color(0xFF2B1401)),
    "pine" to (Color(0xFF166040) to Color(0xFFECF4EF)),
    "vermillion" to (Color(0xFFA52F18) to Color(0xFFFFF1ED)),
    "indigo" to (Color(0xFF2A4072) to Color(0xFFEEF2F9)),
    "clay" to (Color(0xFFA37454) to Color(0xFF211208)),
    "slate" to (Color(0xFF50606C) to Color(0xFFEDF3F7)),
    "moss" to (Color(0xFF708250) to Color(0xFF111607)),
  )

/** The solid pair, for choosing a colour. */
@Composable
fun groupColors(key: String): Pair<Color, Color> =
  GROUP_COLORS[key] ?: (MaterialTheme.colorScheme.onBackground to MaterialTheme.colorScheme.background)

/** The same hues lifted for a dark page, where the originals would sink into it. */
private val GROUP_INKS_DARK =
  mapOf(
    "marigold" to Color(0xFFFFB648),
    "pine" to Color(0xFF63C596),
    "vermillion" to Color(0xFFF08A73),
    "indigo" to Color(0xFF93ACEC),
    "clay" to Color(0xFFD6A684),
    "slate" to Color(0xFFA5B8C6),
    "moss" to Color(0xFFAEC18A),
  )
private val GROUP_INKS_LIGHT = mapOf("marigold" to Color(0xFF9A5B00))

/** A group's mark is a tint of its colour with the initials in the colour itself: quiet in a list. */
@Composable
private fun markColors(key: String): Pair<Color, Color> {
  val dark = MaterialTheme.isDark
  val ink = (if (dark) GROUP_INKS_DARK[key] else GROUP_INKS_LIGHT[key] ?: GROUP_COLORS[key]?.first) ?: return MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.hisaab.text
  return ink.copy(alpha = if (dark) 0.18f else 0.14f) to ink
}

private fun monogram(name: String): String {
  val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
  return when (words.size) {
    0 -> "?"
    1 -> words[0].take(2)
    else -> words[0].take(1) + words[1].take(1)
  }.uppercase()
}

/** Corners follow the size: 8 for the smallest marks, 16 for a row's, 24 for a header's. */
private fun markShape(size: Dp) = RoundedCornerShape(if (size < 32.dp) 8.dp else if (size < 56.dp) 16.dp else 24.dp)

/** Decorative: the name is always written beside it, so a screen reader skips it. */
@Composable
fun GroupMark(name: String, colorKey: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
  val (background, foreground) = markColors(colorKey)
  Box(
    modifier.size(size).skeleton(radius = 16.dp, inset = 0f).clip(markShape(size)).background(background).clearAndSetSemantics {},
    contentAlignment = Alignment.Center,
  ) {
    FixedText(monogram(name), foreground, size * 0.34f)
  }
}

@Composable
fun Avatar(name: String?, imageUrl: String?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
  Box(
    modifier
      .size(size)
      .skeleton(radius = size / 2, inset = 0f)
      .clip(CircleShape)
      .background(MaterialTheme.colorScheme.secondaryContainer)
      .clearAndSetSemantics {},
    contentAlignment = Alignment.Center,
  ) {
    // Initials sit underneath, so a slow or missing picture never leaves a hole.
    FixedText(monogram(name ?: "?"), MaterialTheme.colorScheme.onSecondaryContainer, size * 0.36f)
    if (imageUrl != null) {
      AsyncImage(imageUrl, null, Modifier.size(size), contentScale = ContentScale.Crop)
    }
  }
}

/** A category's or a state's icon on a quiet tile, at the start of a row. */
@Composable
fun IconTile(@DrawableRes icon: Int) {
  Box(Modifier.size(40.dp).skeleton(radius = 16.dp, inset = 0f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
    AppIcon(icon, null, tint = MaterialTheme.hisaab.textDim)
  }
}

/**
 * Sized to its tile, not to the reader's text setting, which would push it out of the tile. The one
 * place text is not one of the four sizes.
 */
@Composable
private fun FixedText(text: String, color: Color, size: Dp) {
  val fontSize = with(LocalDensity.current) { size.toSp() }
  Text(
    text,
    color = color,
    style = Type.captionStrong.copy(fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.SemiBold),
    maxLines = 1,
  )
}

@DrawableRes
fun categoryIcon(key: String?): Int =
  when (key) {
    "food" -> R.drawable.ic_cat_food
    "groceries" -> R.drawable.ic_cat_groceries
    "transport" -> R.drawable.ic_cat_transport
    "fuel" -> R.drawable.ic_cat_fuel
    "rent" -> R.drawable.ic_house
    "utilities" -> R.drawable.ic_cat_utilities
    "internet" -> R.drawable.ic_cat_internet
    "stay" -> R.drawable.ic_cat_stay
    "travel" -> R.drawable.ic_cat_travel
    "entertainment" -> R.drawable.ic_cat_entertainment
    "shopping" -> R.drawable.ic_cat_shopping
    "health" -> R.drawable.ic_cat_health
    "education" -> R.drawable.ic_cat_education
    "household" -> R.drawable.ic_cat_household
    "gifts" -> R.drawable.ic_cat_gifts
    "subscriptions" -> R.drawable.ic_cat_subscriptions
    else -> R.drawable.ic_cat_other
  }
