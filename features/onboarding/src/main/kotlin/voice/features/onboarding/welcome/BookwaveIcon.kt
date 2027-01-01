package voice.features.onboarding.welcome

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.sin

@Composable
internal fun BookwaveIcon(clock: () -> Float, modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  Canvas(modifier) {
    val unit = size.minDimension / 24f
    val time = clock()
    drawCircle(colors.primaryContainer, 11.5f * unit)
    for (i in -2..2) {
      val x = center.x + i * 3.6f * unit
      val amplitude = (7.5f - 2.5f * kotlin.math.abs(i)) * unit
      val height = amplitude * (0.8f + 0.2f * sin(time * 4f - i * 1.2f))
      drawLine(
        colors.onPrimaryContainer,
        Offset(x, center.y - height),
        Offset(x, center.y + height),
        strokeWidth = 2f * unit,
        cap = StrokeCap.Round,
      )
    }
  }
}
