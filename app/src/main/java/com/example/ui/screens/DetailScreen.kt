package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DetailPoint
import com.example.domain.DetailViewData
import com.example.domain.DivergenceType
import com.example.domain.EtfFormatters
import com.example.ui.components.DualAxisFlowChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.flowContainerColor
import com.example.ui.components.flowTextColor
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericBodyStyle
import com.example.ui.theme.NumericSmallStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
  detail: DetailViewData?,
  onBack: () -> Unit,
  onToggleFavorite: (String, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var chartDays by rememberSaveable { mutableIntStateOf(20) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("detail_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
            )
          }
        },
        title = {
          Column {
            Text(
              text = detail?.title ?: "标的详情",
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
              Text(
                text = detail.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        },
        actions = {
          if (detail != null && !detail.isTrackGroup && detail.code != null) {
            IconButton(
              onClick = { onToggleFavorite(detail.code, !detail.isFavorite) },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("detail_star_button"),
            ) {
              Icon(
                imageVector = if (detail.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = if (detail.isFavorite) {
                  stringResource(R.string.action_unstar)
                } else {
                  stringResource(R.string.action_star)
                },
                tint = if (detail.isFavorite) {
                  MaterialTheme.colorScheme.tertiary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    if (detail == null) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "未找到该标的的历史资金流数据",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      return@Scaffold
    }

    val chartPoints = remember(detail.series, chartDays) {
      detail.series.takeLast(chartDays)
    }
    val tableRowsDesc = remember(detail.series) {
      detail.series.asReversed()
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 860.dp)
          .testTag("detail_lazy_column"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // 1. Auto-Extracted Divergence Signal Callout
        if (detail.divergence != DivergenceType.NONE) {
          item(key = "divergence_banner") {
            DivergenceSignalCard(detail = detail)
          }
        }

        // 2. Core Metrics 2x2 Grid
        item(key = "metrics_grid") {
          CoreMetricsGrid(detail = detail)
        }

        // 3. Dual-Axis Trend Chart Card
        item(key = "dual_axis_chart") {
          TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.detail_chart_title),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                listOf(20, 40, 60).forEach { window ->
                  FilterChip(
                    selected = chartDays == window,
                    onClick = { chartDays = window },
                    label = { Text("近${window}日") },
                    modifier = Modifier.testTag("chart_window_${window}d"),
                  )
                }
              }

              DualAxisFlowChart(points = chartPoints)
            }
          }
        }

        // 4. Daily History Table Section Header
        item(key = "history_header") {
          SectionHeader(
            title = stringResource(R.string.detail_history_title),
            trailing = {
              Text(
                text = "共 ${tableRowsDesc.size} 个交易日（倒序）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
          )
        }

        // Table Header Bar
        item(key = "table_column_header") {
          Surface(
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.detail_col_date),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.1f),
              )
              Text(
                text = stringResource(R.string.detail_col_flow),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.1f),
              )
              Text(
                text = stringResource(R.string.detail_col_share_chg),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.05f),
              )
              Text(
                text = stringResource(R.string.detail_col_nav),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.05f),
              )
            }
          }
        }

        // Daily Rows
        items(tableRowsDesc, key = { it.tradeDate }) { row ->
          DailyHistoryTableRow(row = row)
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        }

        item(key = "detail_bottom_spacer") {
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }
}

@Composable
private fun DivergenceSignalCard(detail: DetailViewData) {
  val accent = flowTextColor(detail.cumulative5d)
  val bg = flowContainerColor(detail.cumulative5d)

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("detail_divergence_card"),
    shape = MaterialTheme.shapes.medium,
    color = bg,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.AutoAwesome,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "${detail.divergence.badge} · ${detail.divergence.headline}",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = accent,
        )
      }
      Text(
        text = detail.divergenceDescription,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun CoreMetricsGrid(detail: DetailViewData) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      MetricTile(
        label = stringResource(R.string.detail_scale),
        value = EtfFormatters.formatScaleYi(detail.latestScale),
        valueColor = MaterialTheme.colorScheme.onSurface,
        subLabel = if (detail.isTrackGroup) "赛道总规模" else "最新基金规模",
        modifier = Modifier.weight(1f),
      )
      MetricTile(
        label = stringResource(R.string.detail_today_flow),
        value = EtfFormatters.formatFlowAmount(detail.todayNetInflow),
        valueColor = flowTextColor(detail.todayNetInflow),
        subLabel = "最新交易日净申赎",
        modifier = Modifier.weight(1f),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      MetricTile(
        label = stringResource(R.string.detail_streak),
        value = EtfFormatters.formatStreak(detail.streakDays),
        valueColor = flowTextColor(detail.streakDays.toDouble()),
        subLabel = "近5日净值 ${EtfFormatters.formatPct(detail.navChange5dPct)}",
        modifier = Modifier.weight(1f),
      )
      MetricTile(
        label = stringResource(R.string.detail_cum_5d_20d),
        value = EtfFormatters.formatFlowAmount(detail.cumulative5d),
        valueColor = flowTextColor(detail.cumulative5d),
        subLabel = "20日 ${EtfFormatters.formatFlowAmount(detail.cumulative20d)}",
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun MetricTile(
  label: String,
  value: String,
  valueColor: androidx.compose.ui.graphics.Color,
  subLabel: String,
  modifier: Modifier = Modifier,
) {
  TerminalCard(modifier = modifier) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = NumericBodyStyle.copy(fontWeight = FontWeight.Bold),
        color = valueColor,
        maxLines = 1,
      )
      Text(
        text = subLabel,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun DailyHistoryTableRow(row: DetailPoint) {
  val market = LocalMarketColors.current
  val flowColor = flowTextColor(row.netInflowAmount)
  val pctColor = flowTextColor(row.pctChange)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.surface)
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = row.tradeDate,
        style = NumericSmallStyle,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (row.isEstimated || row.splitAdjusted) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (row.isEstimated) {
            StatusPill("估", market.estimatedBadge, market.estimatedBadgeBg)
          }
          if (row.splitAdjusted) {
            StatusPill("折算", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
          }
        }
      }
    }

    Text(
      text = EtfFormatters.formatFlowAmount(row.netInflowAmount),
      style = NumericSmallStyle.copy(fontWeight = FontWeight.SemiBold),
      color = flowColor,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(1.1f),
    )

    Text(
      text = EtfFormatters.formatShareChange(row.shareChange),
      style = NumericSmallStyle,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(1.05f),
    )

    Column(
      modifier = Modifier.weight(1.05f),
      horizontalAlignment = Alignment.End,
    ) {
      Text(
        text = EtfFormatters.formatNav(row.nav),
        style = NumericSmallStyle,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = EtfFormatters.formatPct(row.pctChange),
        style = MaterialTheme.typography.labelSmall,
        color = pctColor,
      )
    }
  }
}
