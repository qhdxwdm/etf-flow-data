package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.EtfFlowSnapshot
import com.example.domain.EtfFormatters
import com.example.domain.KeyInsightSignal
import com.example.ui.DateSummaryItem
import com.example.ui.EtfAppUiState
import com.example.ui.components.ProportionalFlowBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.flowContainerColor
import com.example.ui.components.flowTextColor
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericBodyStyle
import com.example.ui.theme.NumericDisplayStyle
import com.example.ui.theme.NumericSmallStyle
import kotlin.math.abs

@Composable
fun HomeScreen(
  uiState: EtfAppUiState,
  onPrevDate: () -> Unit,
  onNextDate: () -> Unit,
  onSelectDate: (String) -> Unit,
  onRefresh: () -> Unit,
  onResetDemoData: () -> Unit,
  onOpenEtfDetail: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showDatePicker by remember { mutableStateOf(false) }
  var showInflowTab by rememberSaveable { mutableStateOf(true) }

  if (uiState.isLoading) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator()
        Text("正在加载本地资金流数据…", style = MaterialTheme.typography.bodyMedium)
      }
    }
    return
  }

  if (uiState.snapshotsOnSelectedDate.isEmpty()) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      TerminalCard(modifier = Modifier.widthIn(max = 420.dp)) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "本地暂无资金流数据",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "点击下方按钮可立即加载内置的 65 只宽基与行业龙头 ETF 近 60 个交易日演示数据，或在「自选设置」配置你的 GitHub Pages 数据源。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = onResetDemoData,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("home_load_demo_button"),
          ) {
            Text("一键加载内置演示数据")
          }
        }
      }
    }
    return
  }

  val activeBoard = if (showInflowTab) uiState.topInflowList else uiState.topOutflowList
  val maxAbsBoard = remember(activeBoard) {
    activeBoard.maxOfOrNull { abs(it.todayFlow.netInflowAmount) }?.coerceAtLeast(1.0) ?: 1.0
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 860.dp)
        .testTag("home_lazy_column"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Top Date Selector & Status Bar
      item(key = "header") {
        HomeTopControlBar(
          selectedDate = uiState.selectedDate,
          canGoPrev = uiState.canGoPrevDate,
          canGoNext = uiState.canGoNextDate,
          isSyncing = uiState.isSyncing,
          hasEstimated = uiState.hasEstimatedOnSelectedDate,
          estimatedCount = uiState.estimatedCountOnSelectedDate,
          dataSourceMode = uiState.dataSourceMode,
          onPrevDate = onPrevDate,
          onNextDate = onNextDate,
          onOpenDatePicker = { showDatePicker = true },
          onRefresh = onRefresh,
        )
      }

      // 2. Hero Summary Bento Cards (Broad vs Sector + Market Ribbon)
      item(key = "summary_bento") {
        SummaryBentoSection(
          broadTotal = uiState.broadTotalInflow,
          sectorTotal = uiState.sectorTotalInflow,
          marketTotal = uiState.marketTotalInflow,
          etfCount = uiState.snapshotsOnSelectedDate.size,
        )
      }

      // 3. Auto-Extracted Key Signals Strip
      if (uiState.keyInsights.isNotEmpty()) {
        item(key = "key_insights") {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(
              title = stringResource(R.string.home_insights_title),
              trailing = {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = "自动识别背离与连买",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              },
            )
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.testTag("home_insights_row"),
            ) {
              items(uiState.keyInsights, key = { "${it.code}_${it.badge}" }) { insight ->
                KeyInsightCard(
                  insight = insight,
                  onClick = { onOpenEtfDetail(insight.code) },
                )
              }
            }
          }
        }
      }

      // 4. Leaderboard Header & Toggle
      item(key = "leaderboard_header") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader(
            title = stringResource(R.string.home_leaderboard_title),
            trailing = {
              Text(
                text = "点击查看双轴趋势",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
          )
          LeaderboardSegmentedToggle(
            showInflow = showInflowTab,
            inflowCount = uiState.topInflowList.size,
            outflowCount = uiState.topOutflowList.size,
            onSelectInflow = { showInflowTab = true },
            onSelectOutflow = { showInflowTab = false },
          )
        }
      }

      // 5. Leaderboard List Items
      if (activeBoard.isEmpty()) {
        item(key = "leaderboard_empty") {
          TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = if (showInflowTab) "当日暂无显著净流入标的" else "当日暂无显著净流出标的",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        itemsIndexed(
          items = activeBoard,
          key = { _, item -> "lb_${showInflowTab}_${item.meta.code}" },
        ) { index, snapshot ->
          LeaderboardRowCard(
            rank = index + 1,
            snapshot = snapshot,
            barRatio = (abs(snapshot.todayFlow.netInflowAmount) / maxAbsBoard).toFloat(),
            isInflow = showInflowTab,
            onClick = { onOpenEtfDetail(snapshot.meta.code) },
          )
        }
      }

      item(key = "bottom_spacer") {
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  if (showDatePicker) {
    TradingDatePickerDialog(
      selectedDate = uiState.selectedDate,
      dateSummaries = uiState.dateSummaries,
      onSelectDate = { date ->
        onSelectDate(date)
        showDatePicker = false
      },
      onDismiss = { showDatePicker = false },
    )
  }
}

@Composable
private fun HomeTopControlBar(
  selectedDate: String,
  canGoPrev: Boolean,
  canGoNext: Boolean,
  isSyncing: Boolean,
  hasEstimated: Boolean,
  estimatedCount: Int,
  dataSourceMode: String,
  onPrevDate: () -> Unit,
  onNextDate: () -> Unit,
  onOpenDatePicker: () -> Unit,
  onRefresh: () -> Unit,
) {
  val market = LocalMarketColors.current

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text(
          text = "A股 ETF 资金流",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(top = 4.dp),
        ) {
          if (hasEstimated) {
            StatusPill(
              text = "含${estimatedCount}只估算",
              contentColor = market.estimatedBadge,
              backgroundColor = market.estimatedBadgeBg,
              showDot = true,
            )
          } else {
            StatusPill(
              text = stringResource(R.string.status_exact),
              contentColor = market.exactBadge,
              backgroundColor = market.exactBadgeBg,
              showDot = true,
            )
          }
          StatusPill(
            text = if (dataSourceMode == "remote") {
              stringResource(R.string.source_remote)
            } else {
              stringResource(R.string.source_demo)
            },
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
          )
        }
      }

      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, market.cardBorder),
      ) {
        IconButton(
          onClick = onRefresh,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("home_refresh_button"),
        ) {
          if (isSyncing) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.action_refresh),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    // Date Stepper Bar
    TerminalCard(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = onPrevDate,
          enabled = canGoPrev,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("date_prev_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.action_prev_day),
          )
        }

        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenDatePicker)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("date_picker_trigger"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.CalendarMonth,
            contentDescription = stringResource(R.string.home_pick_date_title),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = selectedDate.ifBlank { "--" },
            style = NumericBodyStyle.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "交易日",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = onNextDate,
          enabled = canGoNext,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("date_next_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = stringResource(R.string.action_next_day),
          )
        }
      }
    }
  }
}

@Composable
private fun SummaryBentoSection(
  broadTotal: Double,
  sectorTotal: Double,
  marketTotal: Double,
  etfCount: Int,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      FlowHeroCard(
        title = stringResource(R.string.home_broad_total),
        subtitle = "主流宽基 25 只",
        amountWan = broadTotal,
        modifier = Modifier
          .weight(1f)
          .testTag("broad_summary_card"),
      )
      FlowHeroCard(
        title = stringResource(R.string.home_sector_total),
        subtitle = "热门行业 40 只",
        amountWan = sectorTotal,
        modifier = Modifier
          .weight(1f)
          .testTag("sector_summary_card"),
      )
    }

    // Combined Market Net Total Ribbon
    val accent = flowTextColor(marketTotal)
    TerminalCard(
      modifier = Modifier.fillMaxWidth(),
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = if (marketTotal >= 0) {
              Icons.AutoMirrored.Filled.TrendingUp
            } else {
              Icons.AutoMirrored.Filled.TrendingDown
            },
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "${stringResource(R.string.home_market_total)}（$etfCount 只监控标的）",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = EtfFormatters.formatFlowAmount(marketTotal),
          style = NumericBodyStyle.copy(fontWeight = FontWeight.Bold),
          color = accent,
        )
      }
    }
  }
}

@Composable
private fun FlowHeroCard(
  title: String,
  subtitle: String,
  amountWan: Double,
  modifier: Modifier = Modifier,
) {
  val market = LocalMarketColors.current
  val accentColor = flowTextColor(amountWan)
  val tintBg = flowContainerColor(amountWan)

  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
    tonalElevation = 1.dp,
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(tintBg.copy(alpha = 0.72f), MaterialTheme.colorScheme.surface),
          ),
        )
        .padding(14.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(accentColor),
          )
        }

        Text(
          text = EtfFormatters.formatFlowAmount(amountWan),
          style = NumericDisplayStyle,
          color = accentColor,
          maxLines = 1,
        )

        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun KeyInsightCard(
  insight: KeyInsightSignal,
  onClick: () -> Unit,
) {
  val market = LocalMarketColors.current
  val accent = if (insight.isPositiveFlow) market.inflow else market.outflow
  val softBg = if (insight.isPositiveFlow) market.inflowSoft else market.outflowSoft

  Surface(
    modifier = Modifier
      .width(232.dp)
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick)
      .testTag("insight_card_${insight.code}"),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, market.cardBorder),
    tonalElevation = 1.dp,
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StatusPill(
          text = insight.badge,
          contentColor = accent,
          backgroundColor = softBg,
          showDot = true,
        )
        Text(
          text = insight.code,
          style = NumericSmallStyle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = insight.name,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = insight.summary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = insight.metricText,
        style = NumericBodyStyle,
        color = accent,
      )
    }
  }
}

@Composable
private fun LeaderboardSegmentedToggle(
  showInflow: Boolean,
  inflowCount: Int,
  outflowCount: Int,
  onSelectInflow: () -> Unit,
  onSelectOutflow: () -> Unit,
) {
  val market = LocalMarketColors.current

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
      Surface(
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onSelectInflow)
          .testTag("leaderboard_inflow_tab"),
        shape = RoundedCornerShape(10.dp),
        color = if (showInflow) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
        shadowElevation = if (showInflow) 1.dp else 0.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(market.inflow),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${stringResource(R.string.home_top_inflow)} ($inflowCount)",
            style = MaterialTheme.typography.labelLarge,
            color = if (showInflow) market.inflow else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Surface(
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onSelectOutflow)
          .testTag("leaderboard_outflow_tab"),
        shape = RoundedCornerShape(10.dp),
        color = if (!showInflow) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
        shadowElevation = if (!showInflow) 1.dp else 0.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(market.outflow),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${stringResource(R.string.home_top_outflow)} ($outflowCount)",
            style = MaterialTheme.typography.labelLarge,
            color = if (!showInflow) market.outflow else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun LeaderboardRowCard(
  rank: Int,
  snapshot: EtfFlowSnapshot,
  barRatio: Float,
  isInflow: Boolean,
  onClick: () -> Unit,
) {
  val market = LocalMarketColors.current
  val accent = if (isInflow) market.inflow else market.outflow
  val soft = if (isInflow) market.inflowSoft else market.outflowSoft
  val pctColor = flowTextColor(snapshot.todayFlow.pctChange)

  TerminalCard(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick)
      .testTag("leaderboard_item_${snapshot.meta.code}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Rank Badge
          Box(
            modifier = Modifier
              .size(26.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(if (rank <= 3) soft else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = rank.toString(),
              style = NumericSmallStyle.copy(fontWeight = FontWeight.Bold),
              color = if (rank <= 3) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = snapshot.meta.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (snapshot.todayFlow.isEstimated) {
                StatusPill("估", market.estimatedBadge, market.estimatedBadgeBg)
              }
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(top = 2.dp),
            ) {
              Text(
                text = snapshot.meta.code,
                style = NumericSmallStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "· ${snapshot.meta.trackGroup}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (abs(snapshot.streakDays) >= 3) {
                StatusPill(
                  text = EtfFormatters.formatStreak(snapshot.streakDays),
                  contentColor = flowTextColor(snapshot.streakDays.toDouble()),
                  backgroundColor = flowContainerColor(snapshot.streakDays.toDouble()),
                )
              }
            }
          }
        }

        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
          Text(
            text = EtfFormatters.formatFlowAmount(snapshot.todayFlow.netInflowAmount),
            style = NumericBodyStyle.copy(fontWeight = FontWeight.Bold),
            color = accent,
          )
          Text(
            text = "净值 ${EtfFormatters.formatPct(snapshot.todayFlow.pctChange)}",
            style = NumericSmallStyle,
            color = pctColor,
          )
        }
      }

      ProportionalFlowBar(
        ratio = barRatio,
        isInflow = isInflow,
      )
    }
  }
}

@Composable
private fun TradingDatePickerDialog(
  selectedDate: String,
  dateSummaries: List<DateSummaryItem>,
  onSelectDate: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.home_pick_date_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .height(360.dp)
          .testTag("date_picker_list"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(dateSummaries, key = { it.tradeDate }) { item ->
          val isSelected = item.tradeDate == selectedDate
          val accent = flowTextColor(item.marketNetInflow)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { onSelectDate(item.tradeDate) }
              .testTag("date_option_${item.tradeDate}"),
            shape = RoundedCornerShape(10.dp),
            color = if (isSelected) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              androidx.compose.ui.graphics.Color.Transparent
            },
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent),
                )
                Text(
                  text = item.tradeDate,
                  style = NumericBodyStyle,
                  color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
                )
              }
              Text(
                text = "全池 ${EtfFormatters.formatFlowAmount(item.marketNetInflow)}",
                style = NumericSmallStyle,
                color = accent,
              )
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
  )
}
