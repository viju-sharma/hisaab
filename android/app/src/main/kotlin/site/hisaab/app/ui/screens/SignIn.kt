package site.hisaab.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.clerk.api.ui.ClerkColors
import com.clerk.api.ui.ClerkDesign
import com.clerk.api.ui.ClerkTheme
import com.clerk.api.ui.ClerkTypography
import com.clerk.ui.auth.AuthView
import site.hisaab.app.R

/**
 * Clerk's own sign-in, so every method enabled for the web works here, in this app's colours and
 * its four text sizes.
 */
@Composable
fun SignInScreen() {
  val scheme = MaterialTheme.colorScheme
  val type = MaterialTheme.typography
  val theme =
    remember(scheme) {
      val colors =
        ClerkColors(
          primary = scheme.primary,
          background = scheme.background,
          input = scheme.surfaceContainerLowest,
          danger = scheme.error,
          foreground = scheme.onBackground,
          mutedForeground = scheme.onSurfaceVariant,
          primaryForeground = scheme.onPrimary,
          inputForeground = scheme.onSurface,
          neutral = scheme.outline,
          border = scheme.outlineVariant,
          muted = scheme.surfaceVariant,
        )
      ClerkTheme(colors = colors, design = ClerkDesign(borderRadius = 16.dp), typography = clerkType(type))
    }
  AuthView(clerkTheme = theme, logo = { Wordmark() }, isDismissible = false)
}

private fun clerkType(type: Typography) =
  ClerkTypography(
    displaySmall = type.displaySmall,
    headlineLarge = type.headlineLarge,
    headlineMedium = type.headlineMedium,
    headlineSmall = type.headlineSmall,
    titleMedium = type.titleMedium,
    titleSmall = type.titleSmall,
    bodyLarge = type.bodyLarge,
    bodyMedium = type.bodyMedium,
    bodySmall = type.bodySmall,
    labelMedium = type.labelMedium,
    labelSmall = type.labelSmall,
  )

@Composable
fun Wordmark() {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Image(painterResource(R.drawable.ic_notification), null, Modifier.size(32.dp), colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground))
    Text("Hisaab", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
  }
}
