package site.hisaab.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.isDark

/*
 * Three levels and no more. The page is flat. A layer (cards, lists) is a fill with a hairline and,
 * in the dark, a lit top edge that lifts it off a nearly black page. Glass is only for what floats
 * over content: the bottom bar, sheets, dialogs and messages.
 */

/** The outline of a layer: a hairline that, in the dark, starts brighter at the top. */
@Composable
fun edge(): Brush {
  val colors = MaterialTheme.hisaab
  if (!MaterialTheme.isDark) return Brush.verticalGradient(listOf(colors.hairline, colors.hairline))
  val fade = with(LocalDensity.current) { 32.dp.toPx() }
  return Brush.verticalGradient(0f to colors.shine, 1f to colors.hairline, endY = fade)
}

/** A card or a list. No blur and no glow. */
@Composable
fun Modifier.layer(shape: Shape = MaterialTheme.shapes.large): Modifier {
  val colors = MaterialTheme.hisaab
  return clip(shape).background(Brush.verticalGradient(listOf(colors.layerTop, colors.layerBottom))).border(1.dp, edge(), shape)
}

/**
 * One row of a list whose rows are laid out one by one (so a long list stays lazy) but must look
 * like one layer: only the first row rounds its top and only the last its bottom, and each row
 * draws the line beneath it.
 */
@Composable
fun Modifier.layerRow(first: Boolean, last: Boolean, radius: Dp = 24.dp): Modifier {
  val colors = MaterialTheme.hisaab
  val top = if (first) radius else 0.dp
  val bottom = if (last) radius else 0.dp
  val shape = RoundedCornerShape(top, top, bottom, bottom)
  val line = colors.hairline
  val lit = if (first && MaterialTheme.isDark) colors.shine else line
  return clip(shape).background(colors.layerSolid).drawWithContent {
    drawContent()
    val stroke = 1.dp.toPx()
    val outline = shape.createOutline(size, layoutDirection, this)
    // The row above has already drawn the line between the two.
    clipRect(top = if (first) 0f else stroke) { drawOutline(outline, line, style = Stroke(stroke * 2)) }
    if (first && lit != line) clipRect(bottom = stroke) { drawOutline(outline, lit, style = Stroke(stroke * 2)) }
  }
}

/**
 * Something that floats over content. [fill] is one of the theme's glass fills.
 *
 * What is behind is not blurred: see "Look" in docs/android/DESIGN.md. So callers pass the nearly
 * solid fills (`barSolid`, `sheetSolid`), which keep text readable over anything.
 */
@Composable
fun Modifier.glass(shape: Shape, fill: Color, lift: Dp = 16.dp): Modifier {
  val colors = MaterialTheme.hisaab
  return shadow(lift, shape, clip = false, ambientColor = colors.shadow, spotColor = colors.shadow).clip(shape).background(fill).border(1.dp, edge(), shape)
}

/** A small pane inside a lit card, or the body of a field. */
@Composable
fun Modifier.chip(shape: Shape = MaterialTheme.shapes.medium): Modifier {
  val colors = MaterialTheme.hisaab
  return clip(shape).background(colors.chip).border(1.dp, colors.hairline, shape)
}
