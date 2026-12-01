package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.DetailPoint
import com.example.domain.EtfFormatters
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericBodyStyle
import com.example.ui.theme.NumericSmallStyle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Custom Compose Canvas Dual-Axis Financial Chart (Section 6.3.3):
 * - Lower/Full region: Red (inflow) / Green (outflow) vertical bars anchored on zero baseline
 * - Overlay: Smooth Amber-Gold line tracking Unit NAV to expose "越跌越买" / "越涨越赎" divergence
 * - Interactive tap & horizontal drag scrubbing for exact daily readout
 */
@Composable
fun DualAxisFlowChart(
  points: List<DetailPoint>,
  modifier: Modifier = Modifier,
) {
  if (points.isEmpty()) {
    Box(
      modifier = modifier
        .fillMaxWidth()
        .height(220.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "暂无可绘制的趋势数据",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    return
  }

  val market = LocalMarketColors.current
  val gridColor = MaterialTheme.colorScheme.outlineVariant
  val crosshairColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
  val surfaceColor = MaterialTheme.colorScheme.surface

  var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
  val activePoint = selectedIndex?.let { points.getOrNull(it) } ?: points.last()

  val maxAbsFlow = remember(points) {
    max(100.0, points.maxOf { abs(it.netInflowAmount) }) * 1.12
  }
  val minNav = remember(points) { points.minOf { it.nav } }
  val maxNav = remember(points) { points.maxOf { it.nav } }
  val navSpan = remember(minNav, maxNav) { max(0.001, (maxNav - minNav) * 1.15) }
  val navPadMin = remember(minNav, maxNav, navSpan) {
    ((minNav + maxNav) / 2.0) - navSpan / 2.0
  }

  Column(modifier = modifier.fillMaxWidth()) {
    // Interactive Scrubbing HUD Readout
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("chart_scrub_hud"),
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = activePoint.tradeDate,
              style = NumericSmallStyle.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (selectedIndex == null) {
              Text(
                text = "最新 · 按住图表滑动查看每日",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              if (activePoint.isEstimated) {
                StatusPill("估算", market.estimatedBadge, market.estimatedBadgeBg)
              }
              if (activePoint.splitAdjusted) {
                StatusPill("折算还原", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
              }
            }
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "净值 ${EtfFormatters.formatNav(activePoint.nav)} (${EtfFormatters.formatPct(activePoint.pctChange)})",
            style = NumericSmallStyle,
            color = market.navLine,
          )
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = EtfFormatters.formatFlowAmount(activePoint.netInflowAmount),
            style = NumericBodyStyle,
            color = flowTextColor(activePoint.netInflowAmount),
          )
          Text(
            text = EtfFormatters.formatShareChange(activePoint.shareChange),
            style = NumericSmallStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Legend Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendDot(color = market.inflowBar, label = "净流入")
        LegendDot(color = market.outflowBar, label = "净流出")
        LegendDot(color = market.navLine, label = "单位净值", isLine = true)
      }
      Text(
        text = "左轴:资金流 / 右轴:净值",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Top axis scale labels
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = EtfFormatters.formatAxisFlow(maxAbsFlow),
        style = MaterialTheme.typography.labelSmall,
        color = market.inflow,
      )
      Text(
        text = EtfFormatters.formatNav(navPadMin + navSpan),
        style = MaterialTheme.typography.labelSmall,
        color = market.navLine,
      )
    }

    // Main Canvas
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(210.dp)
        .testTag("dual_axis_flow_canvas"),
    ) {
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(points) {
            detectTapGestures { offset ->
              val idx = ((offset.x / size.width.coerceAtLeast(1)) * (points.size - 1))
                .roundToInt()
                .coerceIn(0, points.lastIndex)
              selectedIndex = idx
            }
          }
          .pointerInput(points) {
            detectHorizontalDragGestures(
              onDragEnd = { },
              onHorizontalDrag = { change, _ ->
                change.consume()
                val idx = ((change.position.x / size.width.coerceAtLeast(1)) * (points.size - 1))
                  .roundToInt()
                  .coerceIn(0, points.lastIndex)
                selectedIndex = idx
              },
            )
          },
      ) {
        val w = size.width
        val h = size.height
        val topPad = 10.dp.toPx()
        val bottomPad = 10.dp.toPx()
        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

        // Upper 55% for NAV trend curve, lower 52% centered around zero baseline for Flow Bars (gentle visual overlap)
        val navTop = topPad
        val navHeight = usableH * 0.46f

        val barTop = topPad + usableH * 0.42f
        val barBottom = h - bottomPad
        val barZeroY = (barTop + barBottom) / 2f
        val halfBarMaxH = (barBottom - barTop) / 2f

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        // Subtle horizontal reference grid
        drawLine(
          color = gridColor.copy(alpha = 0.55f),
          start = Offset(0f, navTop),
          end = Offset(w, navTop),
          strokeWidth = 1.dp.toPx(),
        )
        drawLine(
          color = gridColor.copy(alpha = 0.9f),
          start = Offset(0f, barZeroY),
          end = Offset(w, barZeroY),
          strokeWidth = 1.dp.toPx(),
          pathEffect = dashEffect,
        )
        drawLine(
          color = gridColor.copy(alpha = 0.55f),
          start = Offset(0f, barBottom),
          end = Offset(w, barBottom),
          strokeWidth = 1.dp.toPx(),
        )

        val count = points.size
        val slotW = w / count.coerceAtLeast(1)
        val barW = (slotW * 0.62f).coerceIn(3.dp.toPx(), 16.dp.toPx())

        val navPath = Path()
        val navFillPath = Path()
        val navCenters = ArrayList<Offset>(count)

        for (i in points.indices) {
          val p = points[i]
          val centerX = (i + 0.5f) * slotW

          // 1. Capital Flow Bar
          val barRatio = (abs(p.netInflowAmount) / maxAbsFlow).toFloat().coerceIn(0f, 1f)
          val barH = max(2.dp.toPx(), barRatio * halfBarMaxH)
          val isPositive = p.netInflowAmount >= 0.0
          val barY = if (isPositive) barZeroY - barH else barZeroY
          val isHighlighted = selectedIndex == null || selectedIndex == i
          val baseBarColor = if (isPositive) market.inflowBar else market.outflowBar
          val barColor = if (isHighlighted) baseBarColor else baseBarColor.copy(alpha = 0.35f)

          drawRoundRect(
            color = barColor,
            topLeft = Offset(centerX - barW / 2f, barY),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
          )

          // 2. NAV Line Coordinate
          val navNorm = ((p.nav - navPadMin) / navSpan).toFloat().coerceIn(0f, 1f)
          val navY = navTop + (1f - navNorm) * navHeight
          val navOffset = Offset(centerX, navY)
          navCenters.add(navOffset)

          if (i == 0) {
            navPath.moveTo(centerX, navY)
            navFillPath.moveTo(centerX, navTop + navHeight)
            navFillPath.lineTo(centerX, navY)
          } else {
            navPath.lineTo(centerX, navY)
            navFillPath.lineTo(centerX, navY)
          }
          if (i == points.lastIndex) {
            navFillPath.lineTo(centerX, navTop + navHeight)
            navFillPath.close()
          }
        }

        // Soft gradient area under NAV line
        drawPath(
          path = navFillPath,
          brush = Brush.verticalGradient(
            colors = listOf(market.navLineGlow, market.navLineGlow.copy(alpha = 0f)),
            startY = navTop,
            endY = navTop + navHeight,
          ),
        )

        // NAV Curve
        drawPath(
          path = navPath,
          color = market.navLine,
          style = Stroke(
            width = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
        )

        // Active scrubbing crosshair & highlight dot
        val focusIdx = selectedIndex ?: points.lastIndex
        val focusPoint = navCenters.getOrNull(focusIdx)
        if (focusPoint != null) {
          if (selectedIndex != null) {
            drawLine(
              color = crosshairColor,
              start = Offset(focusPoint.x, topPad),
              end = Offset(focusPoint.x, barBottom),
              strokeWidth = 1.2.dp.toPx(),
              pathEffect = dashEffect,
            )
          }
          drawCircle(
            color = surfaceColor,
            radius = 5.5.dp.toPx(),
            center = focusPoint,
          )
          drawCircle(
            color = market.navLine,
            radius = 3.6.dp.toPx(),
            center = focusPoint,
          )
        }
      }
    }

    // Bottom axis scale + date ticks
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = EtfFormatters.formatAxisFlow(-maxAbsFlow),
        style = MaterialTheme.typography.labelSmall,
        color = market.outflow,
      )
      Text(
        text = EtfFormatters.formatNav(navPadMin),
        style = MaterialTheme.typography.labelSmall,
        color = market.navLine,
      )
    }

    Spacer(modifier = Modifier.height(4.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val firstDate = points.first().tradeDate
      val midDate = points[points.size / 2].tradeDate
      val lastDate = points.last().tradeDate
      Text(
        text = EtfFormatters.shortDate(firstDate),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = EtfFormatters.shortDate(midDate),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = EtfFormatters.shortDate(lastDate),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun LegendDot(
  color: androidx.compose.ui.graphics.Color,
  label: String,
  isLine: Boolean = false,
) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    if (isLine) {
      Box(
        modifier = Modifier
          .width(12.dp)
          .height(2.5.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(color),
      )
    } else {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(color),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
