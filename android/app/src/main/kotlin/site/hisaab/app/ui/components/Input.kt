package site.hisaab.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import site.hisaab.app.ui.theme.Settle
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab

/**
 * A text field: the chip fill, a hairline, 16 dp corners, 48 dp tall. The [label] sits inside until
 * something is typed, and is always what a screen reader calls the field.
 */
@Composable
fun Field(
  value: String,
  onChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  placeholder: String? = null,
  error: String? = null,
  singleLine: Boolean = true,
  maxLength: Int = 120,
  capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
  imeAction: ImeAction = ImeAction.Default,
  onDone: () -> Unit = {},
) {
  val colors = MaterialTheme.hisaab
  val interaction = remember { MutableInteractionSource() }
  val focused by interaction.collectIsFocusedAsState()
  val outline by animateColorAsState(if (error != null) MaterialTheme.colorScheme.error else if (focused) colors.textDim else colors.hairline, label = "field")
  val shape = MaterialTheme.shapes.medium
  BasicTextField(
    value,
    { onChange(it.take(maxLength)) },
    modifier.fillMaxWidth().semantics {
      contentDescription = label
      if (error != null) error(error)
    },
    textStyle = Type.body.copy(color = colors.text),
    cursorBrush = SolidColor(colors.text),
    singleLine = singleLine,
    minLines = if (singleLine) 1 else 2,
    maxLines = if (singleLine) 1 else 5,
    keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = imeAction),
    keyboardActions = KeyboardActions(onDone = { onDone() }, onSend = { onDone() }, onGo = { onDone() }),
    interactionSource = interaction,
    decorationBox = { inner ->
      Column {
        Box(
          Modifier.fillMaxWidth().clip(shape).background(colors.chip).border(1.dp, outline, shape).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
          contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
        ) {
          // Already the field's name for a screen reader; said twice it would only be noise.
          if (value.isEmpty()) Text(placeholder ?: label, Modifier.clearAndSetSemantics {}, style = Type.body, color = colors.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
          inner()
        }
        if (error != null) Text(error, Modifier.padding(start = 16.dp, top = 8.dp), style = Type.caption, color = MaterialTheme.colorScheme.error)
      }
    },
  )
}

/** Keeps what is typed to digits and one decimal point, whichever separator the keyboard has. */
fun cleanAmount(text: String, previous: String): String {
  val cleaned = text.replace(',', '.').filter { it.isDigit() || it == '.' }
  return if (cleaned.count { it == '.' } > 1 || cleaned.length > 13) previous else cleaned
}

@Composable
fun AmountField(
  value: String,
  onChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  style: TextStyle = Type.bodyStrong,
  align: TextAlign = TextAlign.End,
  suffix: String? = null,
  imeAction: ImeAction = ImeAction.Next,
) {
  BasicTextField(
    value,
    { onChange(cleanAmount(it, value)) },
    modifier.semantics { contentDescription = label },
    textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = align),
    cursorBrush = SolidColor(MaterialTheme.hisaab.text),
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
    decorationBox = { field ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = if (align == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart) {
          if (value.isEmpty()) Text("0", style = style, color = MaterialTheme.colorScheme.outline)
          field()
        }
        if (suffix != null) Text(suffix, Modifier.padding(start = 4.dp), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    },
  )
}

/** A small amount field drawn as a box, for the rows of a split. */
@Composable
fun BoxedAmount(value: String, onChange: (String) -> Unit, label: String, suffix: String? = null) {
  AmountField(value, onChange, label, Modifier.widthIn(min = 80.dp, max = 112.dp).chip().heightIn(min = 48.dp).padding(horizontal = 8.dp), suffix = suffix)
}

/** A chip that is either one of a set of choices, or a button that opens a picker. */
@Composable
fun Choice(
  text: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  @DrawableRes icon: Int? = null,
  leading: (@Composable () -> Unit)? = null,
) {
  val colors = MaterialTheme.hisaab
  val shape = MaterialTheme.shapes.medium
  val fill by animateColorAsState(if (selected) colors.text else colors.chip, label = "choice")
  val content = if (selected) colors.page else colors.text
  Row(
    modifier
      .clip(shape)
      .background(fill)
      .border(1.dp, if (selected) fill else colors.hairline, shape)
      .selectable(selected, role = Role.RadioButton, onClick = onClick)
      .heightIn(min = 48.dp)
      .padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    leading?.invoke()
    if (icon != null) AppIcon(icon, null, size = 16.dp, tint = content)
    Text(text, style = Type.bodyStrong, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

/** A row of choices where exactly one is on. The pill slides to the one picked. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
  val colors = MaterialTheme.hisaab
  val shape = MaterialTheme.shapes.medium
  val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
  val at by animateFloatAsState(index.toFloat(), tween(500, easing = Settle), label = "segment")
  val way = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
  Box(modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
    Box(Modifier.matchParentSize()) {
      Box(
        Modifier.fillMaxHeight()
          .fillMaxWidth(1f / options.size)
          // Drawn, not laid out: sliding costs nothing but a repaint.
          .graphicsLayer { translationX = at * size.width * way }
          .clip(MaterialTheme.shapes.small)
          .background(colors.layerSolid)
          .border(1.dp, colors.hairline, MaterialTheme.shapes.small)
      )
    }
    Row(Modifier.selectableGroup()) {
      options.forEach { (value, label) ->
        val on = value == selected
        val ink by animateColorAsState(if (on) colors.text else colors.textDim, tween(300), label = "segment")
        Box(
          Modifier.weight(1f).clip(MaterialTheme.shapes.small).selectable(on, role = Role.Tab) { onSelect(value) }.heightIn(min = 48.dp).padding(horizontal = 4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(label, style = Type.captionStrong, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
  }
}

@Composable
fun Confirm(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = true) {
  val colors = MaterialTheme.hisaab
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.border(1.dp, edge(), MaterialTheme.shapes.extraLarge),
    title = { Text(title, style = Type.title) },
    text = { Text(body, style = Type.body, color = colors.textDim) },
    confirmButton = {
      TextButton({ onDismiss(); onConfirm() }) {
        Text(confirm, color = if (danger) MaterialTheme.colorScheme.error else colors.text)
      }
    },
    dismissButton = { TextButton(onDismiss) { Text("Cancel", color = colors.text) } },
    shape = MaterialTheme.shapes.extraLarge,
    containerColor = colors.sheetSolid,
    titleContentColor = colors.text,
    tonalElevation = 0.dp,
  )
}

/**
 * The same question as [Confirm], for what cannot be taken back: the answer has to be held, not
 * tapped. The dialog is the explanation; [hold] is the button's words, such as "Hold to delete".
 * A screen reader or a keyboard gets an ordinary press, since the dialog has already asked.
 */
@Composable
fun HoldConfirm(title: String, body: String, hold: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
  val colors = MaterialTheme.hisaab
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.border(1.dp, edge(), MaterialTheme.shapes.extraLarge),
    title = { Text(title, style = Type.title) },
    text = { Text(body, style = Type.body, color = colors.textDim) },
    confirmButton = { HoldButton(hold, { onDismiss(); onConfirm() }, danger = true) },
    dismissButton = { TextButton(onDismiss, Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = colors.text) } },
    shape = MaterialTheme.shapes.extraLarge,
    containerColor = colors.sheetSolid,
    titleContentColor = colors.text,
    tonalElevation = 0.dp,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(date: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
  val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton({
        state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
        onDismiss()
      }) {
        Text("Done")
      }
    },
    dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
  ) {
    DatePicker(state, showModeToggle = false)
  }
}
