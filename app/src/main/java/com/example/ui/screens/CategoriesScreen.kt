package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.EtfFlowSnapshot
import com.example.domain.EtfFormatters
import com.example.domain.FlowPeriod
import com.example.domain.TrackGroupAggregate
import com.example.ui.EtfAppUiState
import com.example.ui.components.ProportionalFlowBar
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.flowContainerColor
import com.example.ui.components.flowTextColor
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericBodyStyle
import com.example.ui.theme.NumericSmallStyle
import kotlin.math.abs

@Composable
fun CategoriesScreen(
  uiState: EtfAppUiState,
  onSelectCategory: (String) -> Unit,
  onSelectPeriod: (FlowPeriod) -> Unit,
  onToggleSortDirection: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onToggleFavorite: (String, Boolean) -> Unit,
  onOpenEtfDetail: (String) -> Unit,
  onOpenTrackDetail: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val expandedTracks = remember { mutableStateMapOf<String, Boolean>() }
  val maxAbsTrackFlow = remember(uiState.trackAggregates) {
    uiState.trackAggregates.maxOfOrNull { abs(it.periodFlow) }?.coerceAtLeast(1.0) ?: 1.0
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 860.dp)
        .testTag("categories_lazy_column"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header + Category Switcher
      item(key = "cat_header") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "分类看板",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "截至 ${uiState.selectedDate} · 按跟踪指数/赛道聚合统计",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, LocalMarketColors.current.cardBorder),
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleSortDirection)
                .testTag("category_sort_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.SwapVert,
                  contentDescription = "切换排序方向",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = if (uiState.sortDescending) "净流入优先" else "净流出优先",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }

          // Broad vs Sector Segmented Switch
          CategorySegmentedTabs(
            selectedCategory = uiState.selectedCategory,
            onSelectCategory = onSelectCategory,
          )

          // Search Box
          OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("category_search_input"),
            placeholder = { Text(stringResource(R.string.search_etf_hint)) },
            leadingIcon = {
              Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
              if (uiState.searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(imageVector = Icons.Filled.Close, contentDescription = "清除搜索")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
          )

          // Period Chips Row
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag("period_chips_row"),
          ) {
            items(FlowPeriod.entries, key = { it.name }) { period ->
              val selected = period == uiState.selectedPeriod
              FilterChip(
                selected = selected,
                onClick = { onSelectPeriod(period) },
                label = {
                  Text(
                    text = period.label,
                    style = MaterialTheme.typography.labelLarge,
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.testTag("period_chip_${period.name.lowercase()}"),
              )
            }
          }
        }
      }

      if (uiState.trackAggregates.isEmpty()) {
        item(key = "cat_empty") {
          TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "未匹配到相关 ETF 或跟踪赛道",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(uiState.trackAggregates, key = { "${it.category}_${it.trackGroup}" }) { aggregate ->
          val trackKey = "${aggregate.category}_${aggregate.trackGroup}"
          val isExpanded = expandedTracks[trackKey] ?: (uiState.searchQuery.isNotBlank())
          TrackAggregateCard(
            aggregate = aggregate,
            period = uiState.selectedPeriod,
            barRatio = (abs(aggregate.periodFlow) / maxAbsTrackFlow).toFloat(),
            isExpanded = isExpanded,
            onToggleExpand = { expandedTracks[trackKey] = !isExpanded },
            onOpenTrackDetail = { onOpenTrackDetail(aggregate.trackGroup, aggregate.category) },
            onOpenEtfDetail = onOpenEtfDetail,
            onToggleFavorite = onToggleFavorite,
          )
        }
      }

      item(key = "cat_bottom_space") {
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

@Composable
private fun CategorySegmentedTabs(
  selectedCategory: String,
  onSelectCategory: (String) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      val tabs = listOf(
        "broad" to stringResource(R.string.category_broad),
        "sector" to stringResource(R.string.category_sector),
      )
      for ((key, label) in tabs) {
        val active = selectedCategory == key
        Surface(
          modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onSelectCategory(key) }
            .testTag("category_tab_$key"),
          shape = RoundedCornerShape(10.dp),
          color = if (active) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
          shadowElevation = if (active) 1.dp else 0.dp,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelLarge,
              color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TrackAggregateCard(
  aggregate: TrackGroupAggregate,
  period: FlowPeriod,
  barRatio: Float,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
  onOpenTrackDetail: () -> Unit,
  onOpenEtfDetail: (String) -> Unit,
  onToggleFavorite: (String, Boolean) -> Unit,
) {
  val flowColor = flowTextColor(aggregate.periodFlow)
  val pctColor = flowTextColor(aggregate.flagshipPctChange)

  TerminalCard(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("track_card_${aggregate.trackGroup}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Main Expandable Header
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onToggleExpand)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = aggregate.trackGroup,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              StatusPill(
                text = "${aggregate.etfCount}只",
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(top = 3.dp),
            ) {
              Text(
                text = "规模 ${EtfFormatters.formatScaleYi(aggregate.totalScale)}",
                style = NumericSmallStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "龙头 ${EtfFormatters.formatPct(aggregate.flagshipPctChange)}",
                style = NumericSmallStyle,
                color = pctColor,
              )
            }
          }

          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = EtfFormatters.formatFlowAmount(aggregate.periodFlow),
              style = NumericBodyStyle.copy(fontWeight = FontWeight.Bold),
              color = flowColor,
            )
            Text(
              text = "${period.label}合计",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        ProportionalFlowBar(
          ratio = barRatio,
          isInflow = aggregate.periodFlow >= 0.0,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
              contentDescription = if (isExpanded) {
                stringResource(R.string.action_collapse)
              } else {
                stringResource(R.string.action_expand)
              },
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = if (isExpanded) "收起单只明细" else "展开 ${aggregate.etfCount} 只明细",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onOpenTrackDetail)
              .testTag("track_detail_button_${aggregate.trackGroup}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.ShowChart,
                contentDescription = stringResource(R.string.view_track_detail),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = stringResource(R.string.view_track_detail),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      // Expanded Constituent ETFs
      AnimatedVisibility(
        visible = isExpanded,
        enter = expandVertically(),
        exit = shrinkVertically(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          aggregate.members.forEachIndexed { idx, member ->
            ConstituentEtfRow(
              snapshot = member,
              period = period,
              onClick = { onOpenEtfDetail(member.meta.code) },
              onToggleFavorite = { onToggleFavorite(member.meta.code, !member.meta.isFavorite) },
            )
            if (idx < aggregate.members.lastIndex) {
              HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ConstituentEtfRow(
  snapshot: EtfFlowSnapshot,
  period: FlowPeriod,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val flowVal = snapshot.flowForPeriod(period)
  val flowColor = flowTextColor(flowVal)
  val pctColor = flowTextColor(snapshot.todayFlow.pctChange)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
      .testTag("category_etf_row_${snapshot.meta.code}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = snapshot.meta.name,
          style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (snapshot.meta.isFlagship) {
          StatusPill(
            text = "龙头",
            contentColor = MaterialTheme.colorScheme.primary,
            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 2.dp),
      ) {
        Text(
          text = snapshot.meta.code,
          style = NumericSmallStyle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "规模 ${EtfFormatters.formatScaleYi(snapshot.todayFlow.totalScale)}",
          style = NumericSmallStyle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (snapshot.divergence.badge.isNotEmpty()) {
          StatusPill(
            text = snapshot.divergence.badge,
            contentColor = flowTextColor(snapshot.cumulative5d),
            backgroundColor = flowContainerColor(snapshot.cumulative5d),
          )
        }
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = EtfFormatters.formatFlowAmount(flowVal),
          style = NumericBodyStyle,
          color = flowColor,
        )
        Text(
          text = EtfFormatters.formatPct(snapshot.todayFlow.pctChange),
          style = NumericSmallStyle,
          color = pctColor,
        )
      }
      Spacer(modifier = Modifier.width(4.dp))
      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("star_toggle_${snapshot.meta.code}"),
      ) {
        Icon(
          imageVector = if (snapshot.meta.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
          contentDescription = if (snapshot.meta.isFavorite) {
            stringResource(R.string.action_unstar)
          } else {
            stringResource(R.string.action_star)
          },
          tint = if (snapshot.meta.isFavorite) {
            MaterialTheme.colorScheme.tertiary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        )
      }
    }
  }
}
