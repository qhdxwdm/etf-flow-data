package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericSmallStyle

@Composable
fun flowTextColor(value: Double): Color {
  val market = LocalMarketColors.current
  return when {
    value > 0.005 -> market.inflow
    value < -0.005 -> market.outflow
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
}

@Composable
fun flowContainerColor(value: Double): Color {
  val market = LocalMarketColors.current
  return when {
    value > 0.005 -> market.inflowSoft
    value < -0.005 -> market.outflowSoft
    else -> MaterialTheme.colorScheme.surfaceVariant
  }
}

@Composable
fun StatusPill(
  text: String,
  contentColor: Color,
  backgroundColor: Color,
  modifier: Modifier = Modifier,
  showDot: Boolean = false,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = backgroundColor,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (showDot) {
        Box(
          modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(contentColor),
        )
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  trailing: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .width(3.5.dp)
          .height(16.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(MaterialTheme.colorScheme.primary),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }
    if (trailing != null) {
      trailing()
    }
  }
}

@Composable
fun TerminalCard(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  borderColor: Color = LocalMarketColors.current.cardBorder,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    tonalElevation = 1.dp,
    content = content,
  )
}

@Composable
fun ProportionalFlowBar(
  ratio: Float,
  isInflow: Boolean,
  modifier: Modifier = Modifier,
) {
  val market = LocalMarketColors.current
  val barColor = if (isInflow) market.inflowBar else market.outflowBar
  val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
  val clamped = ratio.coerceIn(0.04f, 1f)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(6.dp)
      .clip(RoundedCornerShape(999.dp))
      .background(trackColor),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth(clamped)
        .height(6.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(barColor),
    )
  }
}

@Composable
fun CodeBadge(
  code: String,
  market: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Text(
      text = "$market·$code",
      style = NumericSmallStyle,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      maxLines = 1,
    )
  }
}
