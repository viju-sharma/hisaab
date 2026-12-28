package site.hisaab.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import site.hisaab.app.R
import site.hisaab.app.core.Money
import site.hisaab.app.ui.theme.money

val ScreenPadding = 16.dp

/** Lists scroll beneath the gesture bar and end clear of it. */
@Composable fun bottomInset(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

@Composable
fun AppIcon(@DrawableRes id: Int, label: String?, modifier: Modifier = Modifier, size: Dp = 20.dp, tint: Color = androidx.compose.material3.LocalContentColor.current) {
  Icon(painterResource(id), label, modifier.size(size), tint)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
  TopAppBar(
    title = {
      Text(title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = if (onBack == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge)
    },
    navigationIcon = {
      if (onBack != null) IconButton(onBack) { AppIcon(R.drawable.ic_arrow_left, "Back", size = 22.dp) }
    },
    actions = actions,
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        scrolledContainerColor = MaterialTheme.colorScheme.background,
      ),
  )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
  Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(
      text,
      Modifier.weight(1f).semantics { heading() },
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    action()
  }
}

/** A ruled box. The app is drawn with hairlines rather than shadows. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Surface(
    modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(content = content)
  }
}

@Composable
fun <T> PanelList(items: List<T>, modifier: Modifier = Modifier, row: @Composable (T) -> Unit) {
  Panel(modifier) {
    items.forEachIndexed { index, item ->
      if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      row(item)
    }
  }
}

/** One row of a list, at least as tall as a comfortable touch. */
@Composable
fun ListRow(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  leading: @Composable () -> Unit = {},
  title: String,
  subtitle: String? = null,
  subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  trailing: @Composable () -> Unit = {},
) {
  Row(
    modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .heightIn(min = 60.dp)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    leading()
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
      if (!subtitle.isNullOrEmpty()) {
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subtitleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
    }
    trailing()
  }
}

/** A signed balance with the words that make the sign unnecessary to understand. */
@Composable
fun BalanceText(minor: Long, currency: String, modifier: Modifier = Modifier, positive: String = "you are owed", negative: String = "you owe") {
  val colors = MaterialTheme.money
  val color = if (minor > 0) colors.positive else if (minor < 0) colors.negative else colors.settled
  Column(modifier, horizontalAlignment = Alignment.End) {
    if (minor == 0L) {
      Text("settled", style = MaterialTheme.typography.bodySmall, color = color)
    } else {
      Text(if (minor > 0) positive else negative, style = MaterialTheme.typography.labelSmall, color = color)
      Text(Money.format(kotlin.math.abs(minor), currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
  }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false) {
  Button(
    onClick,
    modifier.heightIn(min = 52.dp),
    enabled = enabled && !busy,
    shape = MaterialTheme.shapes.medium,
    colors =
      if (busy) ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.primary, disabledContentColor = MaterialTheme.colorScheme.onPrimary)
      else ButtonDefaults.buttonColors(),
  ) {
    if (busy) {
      CircularProgressIndicator(Modifier.size(20.dp).semantics { contentDescription = "Working" }, color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
    } else {
      Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, @DrawableRes icon: Int? = null, danger: Boolean = false) {
  OutlinedButton(
    onClick,
    modifier.heightIn(min = 48.dp),
    enabled = enabled,
    shape = MaterialTheme.shapes.medium,
    contentPadding = PaddingValues(horizontal = 16.dp),
    border = BorderStroke(1.dp, if (danger) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface),
  ) {
    if (icon != null) AppIcon(icon, null, Modifier.padding(end = 8.dp), size = 18.dp)
    Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, body: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
  Column(
    modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      Modifier.size(56.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant),
      contentAlignment = Alignment.Center,
    ) {
      AppIcon(icon, null, size = 24.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(4.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Text(body, Modifier.widthIn(max = 320.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    action()
  }
}

/** Shown above content that is still readable: the copy on the phone, and why it may be old. */
@Composable
fun Notice(text: String?, modifier: Modifier = Modifier, @DrawableRes icon: Int = R.drawable.ic_cloud_off, action: String? = null, onAction: () -> Unit = {}) {
  AnimatedVisibility(text != null, modifier, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
    Row(
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .semantics { liveRegion = LiveRegionMode.Polite }
        .padding(start = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      AppIcon(icon, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(text.orEmpty(), Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.typography.bodySmall)
      if (action != null) {
        androidx.compose.material3.TextButton(onAction) { Text(action) }
      } else {
        Spacer(Modifier.size(12.dp))
      }
    }
  }
}

/** Placeholder rows, only ever seen before the very first answer arrives. */
@Composable
fun LoadingRows(count: Int = 6, modifier: Modifier = Modifier) {
  val pulse by
    rememberInfiniteTransition(label = "loading")
      .animateFloat(0.35f, 0.8f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "loading")
  val color = MaterialTheme.colorScheme.surfaceVariant
  Panel(modifier.semantics { contentDescription = "Loading" }) {
    repeat(count) { index ->
      if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        // Drawn, not recomposed: only the draw phase reads the animated value.
        fun Modifier.shimmer() = drawBehind { drawRect(color, alpha = pulse) }
        Box(Modifier.size(40.dp).clip(MaterialTheme.shapes.small).shimmer())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(Modifier.fillMaxWidth(if (index % 2 == 0) 0.6f else 0.45f).height(14.dp).clip(MaterialTheme.shapes.small).shimmer())
          Box(Modifier.fillMaxWidth(0.3f).height(11.dp).clip(MaterialTheme.shapes.small).shimmer())
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Refreshable(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  PullToRefreshBox(refreshing, onRefresh, modifier.fillMaxSize()) { content() }
}
