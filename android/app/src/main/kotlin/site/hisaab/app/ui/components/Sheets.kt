package site.hisaab.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.hisaab.app.R
import site.hisaab.app.core.CURRENCIES
import site.hisaab.app.core.Currency
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab

/** How many sheets are open. While any is, the root draws the screen behind stepped back. */
@Stable
class SheetDepth {
  var count by mutableIntStateOf(0)
}

val LocalSheetDepth = staticCompositionLocalOf<SheetDepth?> { null }

/**
 * Stack recede: as a sheet opens, the screen behind shrinks to 92%, drops 16 dp, rounds its corners
 * to 32 dp and dims. [amount] runs from 0 (at rest) to 1 (fully back) and is read only when drawing.
 */
fun Modifier.recede(amount: () -> Float): Modifier =
  graphicsLayer {
    val by = amount()
    val scale = 1f - 0.08f * by
    scaleX = scale
    scaleY = scale
    translationY = 16.dp.toPx() * by
    transformOrigin = TransformOrigin(0.5f, 0f)
    clip = by > 0f
    shape = RoundedCornerShape(32.dp * by)
  }.drawWithContent {
    drawContent()
    val by = amount()
    if (by > 0f) drawRect(Color.Black, alpha = 0.45f * by)
  }

/** The content is given a `close` that slides the sheet away before anything else happens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
  val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } }
  val colors = MaterialTheme.hisaab
  val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

  // Counted by where the sheet is heading, so the screen behind comes forward as it leaves.
  val depth = LocalSheetDepth.current
  val open = state.targetValue != SheetValue.Hidden
  DisposableEffect(depth, open) {
    if (open) depth?.let { it.count++ }
    onDispose { if (open) depth?.let { it.count-- } }
  }

  ModalBottomSheet(
    onDismiss,
    sheetState = state,
    shape = shape,
    containerColor = colors.sheetSolid,
    contentColor = colors.text,
    tonalElevation = 0.dp,
    // The root dims the screen behind as it steps back; a second dim on top would be too dark.
    scrimColor = if (depth != null) Color.Transparent else Color.Black.copy(alpha = 0.45f),
    dragHandle = {
      // The same lit edge as a layer's, drawn here because it has to travel with the sheet: a
      // border on the sheet's own modifier stays where the sheet is laid out, not where it is.
      val line = edge()
      Box(
        Modifier.fillMaxWidth().drawBehind {
          val width = 1.dp.toPx()
          drawRoundRect(
            line,
            topLeft = Offset(width / 2, width / 2),
            // Far taller than any sheet, so only the top and the sides are ever seen.
            size = Size(size.width - width, size.height + 8000.dp.toPx()),
            cornerRadius = CornerRadius(32.dp.toPx() - width / 2),
            style = Stroke(width),
          )
        },
        contentAlignment = Alignment.Center,
      ) {
        Box(Modifier.padding(top = 16.dp, bottom = 24.dp).size(40.dp, 4.dp).clip(CircleShape).background(colors.textDim.copy(alpha = 0.5f)))
      }
    },
  ) {
    Column(Modifier.fillMaxWidth()) {
      Text(title, Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp).semantics { heading() }, style = Type.title)
      content(close)
    }
  }
}

@Composable
fun <T> PickSheet(
  title: String,
  options: List<T>,
  selected: (T) -> Boolean,
  onDismiss: () -> Unit,
  onPick: (T) -> Unit,
  label: (T) -> String,
  detail: (T) -> String? = { null },
  leading: @Composable (T) -> Unit = {},
) {
  Sheet(title, onDismiss) { close ->
    LazyColumn(contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
      items(options) { option ->
        val on = selected(option)
        ListRow(
          Modifier.semantics { this.selected = on },
          onClick = { onPick(option); close() },
          leading = { leading(option) },
          title = label(option),
          subtitle = detail(option),
          trailing = { if (on) AppIcon(R.drawable.ic_check, null) },
        )
      }
    }
  }
}

@Composable
fun CurrencySheet(selected: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
  PickSheet<Currency>("Currency", CURRENCIES, { it.code == selected }, onDismiss, { onPick(it.code) }, { it.name }, { it.code })
}
