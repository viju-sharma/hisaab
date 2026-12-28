package site.hisaab.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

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
  OutlinedTextField(
    value,
    { onChange(it.take(maxLength)) },
    modifier.fillMaxWidth(),
    label = { Text(label) },
    placeholder = placeholder?.let { { Text(it, color = MaterialTheme.colorScheme.outline) } },
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    singleLine = singleLine,
    minLines = if (singleLine) 1 else 2,
    maxLines = if (singleLine) 1 else 5,
    shape = MaterialTheme.shapes.medium,
    keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = imeAction),
    keyboardActions = KeyboardActions(onDone = { onDone() }, onSend = { onDone() }, onGo = { onDone() }),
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
  style: TextStyle = MaterialTheme.typography.titleMedium,
  align: TextAlign = TextAlign.End,
  suffix: String? = null,
  imeAction: ImeAction = ImeAction.Next,
) {
  BasicTextField(
    value,
    { onChange(cleanAmount(it, value)) },
    modifier.semantics { contentDescription = label },
    textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = align),
    cursorBrush = SolidColor(MaterialTheme.colorScheme.tertiary),
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
    decorationBox = { field ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = if (align == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart) {
          if (value.isEmpty()) Text("0", style = style, color = MaterialTheme.colorScheme.outline)
          field()
        }
        if (suffix != null) Text(suffix, Modifier.padding(start = 2.dp), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    },
  )
}

/** A small amount field drawn as a box, for the rows of a split. */
@Composable
fun BoxedAmount(value: String, onChange: (String) -> Unit, label: String, suffix: String? = null) {
  AmountField(
    value,
    onChange,
    label,
    Modifier.widthIn(min = 76.dp, max = 112.dp)
      .clip(MaterialTheme.shapes.small)
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .heightIn(min = 48.dp)
      .padding(horizontal = 10.dp),
    suffix = suffix,
  )
}

@Composable
fun Choice(
  text: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  @DrawableRes icon: Int? = null,
  leading: (@Composable () -> Unit)? = null,
) {
  val background by
    animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest, label = "choice")
  val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
  Surface(
    modifier.clip(MaterialTheme.shapes.medium).selectable(selected, role = Role.RadioButton, onClick = onClick),
    shape = MaterialTheme.shapes.medium,
    color = background,
    contentColor = content,
    border = BorderStroke(1.dp, if (selected) background else MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      leading?.invoke()
      if (icon != null) AppIcon(icon, null, size = 16.dp)
      Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp).selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    options.forEach { (value, label) ->
      val on = value == selected
      val background by animateColorAsState(if (on) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceVariant, label = "segment")
      Box(
        Modifier.weight(1f)
          .clip(MaterialTheme.shapes.small)
          .background(background)
          .selectable(on, role = Role.Tab) { onSelect(value) }
          .heightIn(min = 44.dp)
          .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          label,
          style = MaterialTheme.typography.labelMedium,
          color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun Confirm(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = true) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
      TextButton({ onDismiss(); onConfirm() }) {
        Text(confirm, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
      }
    },
    dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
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
