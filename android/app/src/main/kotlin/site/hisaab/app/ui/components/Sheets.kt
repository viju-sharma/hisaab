package site.hisaab.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.hisaab.app.R
import site.hisaab.app.core.CURRENCIES
import site.hisaab.app.core.Currency

/** The content is given a `close` that slides the sheet away before anything else happens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
  val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } }
  ModalBottomSheet(onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.extraLarge) {
    Column(Modifier.fillMaxWidth()) {
      Text(title, Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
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
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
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
