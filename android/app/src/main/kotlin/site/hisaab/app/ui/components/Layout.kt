package site.hisaab.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import site.hisaab.app.R
import site.hisaab.app.core.Money
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.money

val ScreenPadding = 16.dp

/** Lists scroll beneath the gesture bar and end clear of it. */
@Composable fun bottomInset(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/**
 * How much of the bottom of a screen the floating bar covers, gesture bar included. Nought on
 * screens that have no bar. Lists add it to their bottom padding so their last row clears the bar.
 */
val LocalBarInset = compositionLocalOf { 0.dp }

@Composable
fun AppIcon(@DrawableRes id: Int, label: String?, modifier: Modifier = Modifier, size: Dp = 20.dp, tint: Color = LocalContentColor.current) {
  Icon(painterResource(id), label, modifier.size(size), tint)
}

/** [eyebrow] is a small line above the title, for the greeting on Home. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, eyebrow: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
  val colors = MaterialTheme.hisaab
  Row(
    Modifier.fillMaxWidth()
      .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
      .heightIn(min = 64.dp)
      .padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CompositionLocalProvider(LocalContentColor provides colors.text) {
      if (onBack != null) {
        IconButton(onBack) {
          Box(Modifier.size(40.dp).clip(CircleShape).background(colors.layerSolid).border(1.dp, colors.hairline, CircleShape), contentAlignment = Alignment.Center) {
            AppIcon(R.drawable.ic_arrow_left, "Back")
          }
        }
      }
      Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
        if (eyebrow != null) Text(eyebrow, style = Type.caption, color = colors.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (title.isNotEmpty()) Text(title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = Type.title)
      }
      actions()
    }
  }
}

/** A section label: small capitals, dim. Read aloud as written, not letter by letter. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
  Row(modifier.fillMaxWidth().heightIn(min = 32.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    // The box takes the room; the text keeps its own width, so its skeleton is as long as the word.
    Box(Modifier.weight(1f)) {
      Text(
        text.uppercase(),
        Modifier.semantics {
          heading()
          contentDescription = text
        }.skeleton(),
        style = Type.eyebrow,
        color = MaterialTheme.hisaab.textDim,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    action()
  }
}

/** A card: a layer with a hairline round it. Flat; only the three lit cards carry any light. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(modifier.fillMaxWidth().layer(), content = content)
}

/** The line between two rows of a list. It stops short of the edges, as the rows' text does. */
@Composable
fun RowDivider() {
  HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.hisaab.hairline)
}

@Composable
fun <T> PanelList(items: List<T>, modifier: Modifier = Modifier, row: @Composable (T) -> Unit) {
  val skeleton = LocalSkeleton.current
  Panel(modifier) {
    items.forEachIndexed { index, item ->
      if (index > 0) RowDivider()
      // Each row hands over from its placeholder a beat after the one above.
      Skeletons(skeleton.on, skeleton.order + index + 1) { row(item) }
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
  subtitleColor: Color = MaterialTheme.hisaab.textDim,
  /** For a title that travels to the next screen: see [shared]. */
  titleModifier: Modifier = Modifier,
  trailing: @Composable () -> Unit = {},
) {
  Row(
    modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .heightIn(min = 56.dp)
      .padding(16.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    leading()
    Column(Modifier.weight(1f)) {
      Text(title, titleModifier.skeleton(), style = Type.bodyStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
      if (!subtitle.isNullOrEmpty()) {
        Text(subtitle, Modifier.skeleton(), style = Type.caption, color = subtitleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
      Text("settled", Modifier.skeleton(), style = Type.caption, color = color)
    } else {
      Text(Money.format(kotlin.math.abs(minor), currency), Modifier.skeleton(), style = Type.bodyStrong, color = color)
      Text(if (minor > 0) positive else negative, Modifier.skeleton(), style = Type.caption, color = MaterialTheme.hisaab.textDim)
    }
  }
}

/** The one filled button on a screen: the text colour, with the page colour written on it. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false) {
  Button(
    onClick,
    modifier.heightIn(min = 48.dp),
    enabled = enabled && !busy,
    shape = CircleShape,
    contentPadding = PaddingValues(horizontal = 24.dp),
    colors =
      if (busy) ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.primary, disabledContentColor = MaterialTheme.colorScheme.onPrimary)
      else ButtonDefaults.buttonColors(),
  ) {
    if (busy) {
      CircularProgressIndicator(Modifier.size(24.dp).semantics { contentDescription = "Working" }, color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
    } else {
      Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

/** Every other button: a quiet pill with the chip fill. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, @DrawableRes icon: Int? = null, danger: Boolean = false) {
  val colors = MaterialTheme.hisaab
  OutlinedButton(
    onClick,
    modifier.heightIn(min = 48.dp),
    enabled = enabled,
    shape = CircleShape,
    contentPadding = PaddingValues(horizontal = 16.dp),
    border = BorderStroke(1.dp, if (danger) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else colors.hairline),
    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.chip, contentColor = if (danger) MaterialTheme.colorScheme.error else colors.text),
  ) {
    if (icon != null) AppIcon(icon, null, Modifier.padding(end = 8.dp), size = 16.dp)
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
      AppIcon(icon, null, size = 24.dp, tint = MaterialTheme.hisaab.textDim)
    }
    Spacer(Modifier.height(8.dp))
    Text(title, style = Type.title, textAlign = TextAlign.Center)
    Text(body, Modifier.widthIn(max = 320.dp), style = Type.body, color = MaterialTheme.hisaab.textDim, textAlign = TextAlign.Center)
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
        .padding(start = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AppIcon(icon, null, size = 16.dp, tint = MaterialTheme.hisaab.textDim)
      Text(text.orEmpty(), Modifier.weight(1f).padding(vertical = 16.dp), style = Type.caption)
      if (action != null) {
        androidx.compose.material3.TextButton(onAction) { Text(action) }
      } else {
        Spacer(Modifier.size(16.dp))
      }
    }
  }
}

/**
 * Placeholder rows for screens with no layout of their own to stand in for. Home, a group and the
 * activity feed draw their real layout as a skeleton instead: see [Skeletons].
 */
@Composable
fun LoadingRows(count: Int = 6, modifier: Modifier = Modifier) {
  Skeletons(true) {
    Panel(modifier.semantics { contentDescription = "Loading" }) {
      repeat(count) { index ->
        if (index > 0) RowDivider()
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(40.dp).skeleton(radius = 16.dp, inset = 0f))
          Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(if (index % 2 == 0) 0.6f else 0.45f).height(24.dp).skeleton())
            Box(Modifier.fillMaxWidth(0.3f).height(16.dp).skeleton())
          }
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

/** Lets a sideways row run to the edges of the screen from inside a padded column. */
fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
  val extra = by.roundToPx() * 2
  val placeable = measurable.measure(constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra))
  layout(constraints.maxWidth, placeable.height) { placeable.place(-by.roundToPx(), 0) }
}
