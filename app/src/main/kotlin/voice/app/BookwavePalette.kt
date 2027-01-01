package voice.app

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.ui.graphics.toArgb
import voice.core.common.rootGraphAs
import voice.core.ui.ThemeColorScheme
import voice.core.ui.ThemeMode
import voice.core.ui.themeColorScheme

/** Resolve the same Material colors as the Compose player for Android Views. */
data class BookwavePalette(
  val dark: Boolean,
  val surface: Int,
  val container: Int,
  val card: Int,
  val ink: Int,
  val dim: Int,
  val primary: Int,
  val onPrimary: Int,
  val accent: Int,
  val onAccent: Int,
  val error: Int,
) {
  companion object {
    @JvmStatic
    fun current(activity: Activity): BookwavePalette {
      val stores = if (activity.application is voice.app.di.App) rootGraphAs<BookwaveGraph>() else null
      return resolve(
        activity,
        stores?.downloadMode?.value ?: ThemeMode.FollowSystem,
        stores?.downloadScheme?.value ?: ThemeColorScheme.VoiceBlue,
        stores?.downloadBlack?.value ?: false,
      )
    }

    @JvmStatic
    fun resolve(activity: Activity, mode: ThemeMode, scheme: ThemeColorScheme, black: Boolean): BookwavePalette {
      val dark = when (mode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.FollowSystem ->
          (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
      }
      val c = themeColorScheme(activity, scheme, dark, black)
      return BookwavePalette(
        dark, c.surface.toArgb(), c.surfaceContainerHigh.toArgb(), c.surfaceContainerLow.toArgb(),
        c.onSurface.toArgb(), c.onSurfaceVariant.toArgb(), c.primary.toArgb(), c.onPrimary.toArgb(),
        c.primaryContainer.toArgb(), c.onPrimaryContainer.toArgb(), c.error.toArgb(),
      )
    }
  }
}
