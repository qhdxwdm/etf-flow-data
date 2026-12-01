package com.example.domain

import com.example.data.local.EtfDailyFlowEntity
import com.example.data.local.EtfMetaEntity
import kotlin.math.abs

/**
 * Automatic analytical engine that extracts key signals from raw ETF daily flows:
 * - Multi-window cumulative flows (1d/5d/10d/20d/60d)
 * - Continuous inflow/outflow streaks
 * - Divergence detection ("越跌越买" vs "越涨越赎")
 * - Track-group aggregation
 */
object SignalAnalyzer {

  fun buildSnapshotsForDate(
    selectedDate: String,
    allMeta: List<EtfMetaEntity>,
    allFlows: List<EtfDailyFlowEntity>,
  ): List<EtfFlowSnapshot> {
    if (selectedDate.isBlank() || allMeta.isEmpty() || allFlows.isEmpty()) return emptyList()

    val flowsUpToDateByCode = allFlows
      .filter { it.tradeDate <= selectedDate }
      .groupBy { it.code }
      .mapValues { (_, list) -> list.sortedByDescending { it.tradeDate } }

    return allMeta.mapNotNull { meta ->
      val descSeries = flowsUpToDateByCode[meta.code].orEmpty()
      val today = descSeries.firstOrNull { it.tradeDate == selectedDate } ?: return@mapNotNull null

      val cum5 = descSeries.take(5).sumOf { it.netInflowAmount }
      val cum10 = descSeries.take(10).sumOf { it.netInflowAmount }
      val cum20 = descSeries.take(20).sumOf { it.netInflowAmount }
      val cum60 = descSeries.take(60).sumOf { it.netInflowAmount }

      val streak = computeStreak(descSeries.map { it.netInflowAmount })
      val navChange5dPct = computeWindowNavChangePct(descSeries, 5)
      val divergence = detectDivergence(
        navChange5dPct = navChange5dPct,
        cum5Wan = cum5,
        latestScaleYi = today.totalScale,
      )

      EtfFlowSnapshot(
        meta = meta,
        todayFlow = today,
        cumulative5d = cum5,
        cumulative10d = cum10,
        cumulative20d = cum20,
        cumulative60d = cum60,
        streakDays = streak,
        navChange5dPct = navChange5dPct,
        divergence = divergence,
      )
    }
  }

  fun extractKeyInsights(snapshots: List<EtfFlowSnapshot>): List<KeyInsightSignal> {
    if (snapshots.isEmpty()) return emptyList()
    val result = mutableListOf<KeyInsightSignal>()

    // 1. Top "越跌越买" contrarian accumulation
    snapshots
      .filter { it.divergence == DivergenceType.BUY_THE_DIP }
      .maxByOrNull { it.cumulative5d }
      ?.let { s ->
        result.add(
          KeyInsightSignal(
            code = s.meta.code,
            name = s.meta.name,
            trackGroup = s.meta.trackGroup,
            category = s.meta.category,
            badge = DivergenceType.BUY_THE_DIP.badge,
            summary = "近5日净值 ${EtfFormatters.formatPct(s.navChange5dPct)}，资金逆势扫货",
            metricText = "5日 ${EtfFormatters.formatFlowAmount(s.cumulative5d)}",
            isPositiveFlow = true,
            divergenceType = DivergenceType.BUY_THE_DIP,
          ),
        )
      }

    // 2. Top "越涨越赎" profit-taking
    snapshots
      .filter { it.divergence == DivergenceType.SELL_THE_RALLY }
      .minByOrNull { it.cumulative5d }
      ?.let { s ->
        result.add(
          KeyInsightSignal(
            code = s.meta.code,
            name = s.meta.name,
            trackGroup = s.meta.trackGroup,
            category = s.meta.category,
            badge = DivergenceType.SELL_THE_RALLY.badge,
            summary = "近5日净值 ${EtfFormatters.formatPct(s.navChange5dPct)}，资金逢高兑现",
            metricText = "5日 ${EtfFormatters.formatFlowAmount(s.cumulative5d)}",
            isPositiveFlow = false,
            divergenceType = DivergenceType.SELL_THE_RALLY,
          ),
        )
      }

    // 3. Longest continuous inflow streak
    snapshots
      .filter { it.streakDays >= 3 && it.meta.code !in result.map { r -> r.code } }
      .sortedWith(compareByDescending<EtfFlowSnapshot> { it.streakDays }.thenByDescending { it.cumulative5d })
      .firstOrNull()
      ?.let { s ->
        result.add(
          KeyInsightSignal(
            code = s.meta.code,
            name = s.meta.name,
            trackGroup = s.meta.trackGroup,
            category = s.meta.category,
            badge = "连流入 ${s.streakDays}日",
            summary = "${s.meta.trackGroup} 持续获增量资金配置",
            metricText = "当日 ${EtfFormatters.formatFlowAmount(s.todayFlow.netInflowAmount)}",
            isPositiveFlow = true,
            divergenceType = DivergenceType.INFLOW_RESONANCE,
          ),
        )
      }

    // 4. Secondary contrarian buy from sector if available
    snapshots
      .filter {
        it.meta.category == "sector" &&
          it.divergence == DivergenceType.BUY_THE_DIP &&
          it.meta.code !in result.map { r -> r.code }
      }
      .maxByOrNull { it.cumulative5d }
      ?.let { s ->
        result.add(
          KeyInsightSignal(
            code = s.meta.code,
            name = s.meta.name,
            trackGroup = s.meta.trackGroup,
            category = s.meta.category,
            badge = "行业抄底",
            summary = "${s.meta.trackGroup} 回调 ${EtfFormatters.formatPct(s.navChange5dPct)} 获抄底",
            metricText = "5日 ${EtfFormatters.formatFlowAmount(s.cumulative5d)}",
            isPositiveFlow = true,
            divergenceType = DivergenceType.BUY_THE_DIP,
          ),
        )
      }

    return result
  }

  fun aggregateByTrack(
    snapshots: List<EtfFlowSnapshot>,
    category: String,
    period: FlowPeriod,
    descending: Boolean = true,
  ): List<TrackGroupAggregate> {
    val filtered = snapshots.filter { it.meta.category == category }
    val groups = filtered.groupBy { it.meta.trackGroup }.map { (track, members) ->
      val sortedMembers = if (descending) {
        members.sortedByDescending { it.flowForPeriod(period) }
      } else {
        members.sortedBy { it.flowForPeriod(period) }
      }
      val flagship = members.firstOrNull { it.meta.isFlagship }
        ?: members.maxByOrNull { it.todayFlow.totalScale }
      TrackGroupAggregate(
        trackGroup = track,
        category = category,
        etfCount = members.size,
        totalScale = members.sumOf { it.todayFlow.totalScale },
        periodFlow = members.sumOf { it.flowForPeriod(period) },
        todayFlow = members.sumOf { it.todayFlow.netInflowAmount },
        flagshipPctChange = flagship?.todayFlow?.pctChange ?: 0.0,
        members = sortedMembers,
      )
    }
    return if (descending) {
      groups.sortedByDescending { it.periodFlow }
    } else {
      groups.sortedBy { it.periodFlow }
    }
  }

  fun buildSingleEtfDetail(
    meta: EtfMetaEntity,
    allFlowsForCode: List<EtfDailyFlowEntity>,
  ): DetailViewData {
    val asc = allFlowsForCode.sortedBy { it.tradeDate }
    val desc = asc.reversed()
    val latest = desc.firstOrNull()

    val cum5 = desc.take(5).sumOf { it.netInflowAmount }
    val cum20 = desc.take(20).sumOf { it.netInflowAmount }
    val streak = computeStreak(desc.map { it.netInflowAmount })
    val navChange5d = computeWindowNavChangePct(desc, 5)
    val divergence = detectDivergence(navChange5d, cum5, latest?.totalScale ?: 0.0)

    return DetailViewData(
      title = meta.name,
      subtitle = "${meta.code} · ${if (meta.category == "broad") "宽基" else "行业"} · ${meta.trackGroup}",
      isTrackGroup = false,
      code = meta.code,
      category = meta.category,
      trackGroup = meta.trackGroup,
      isFavorite = meta.isFavorite,
      latestScale = latest?.totalScale ?: 0.0,
      todayNetInflow = latest?.netInflowAmount ?: 0.0,
      streakDays = streak,
      cumulative5d = cum5,
      cumulative20d = cum20,
      navChange5dPct = navChange5d,
      divergence = divergence,
      divergenceDescription = buildDivergenceDescription(divergence, navChange5d, cum5),
      series = asc.map {
        DetailPoint(
          tradeDate = it.tradeDate,
          netInflowAmount = it.netInflowAmount,
          shareChange = it.shareChange,
          shares = it.shares,
          nav = it.nav,
          pctChange = it.pctChange,
          totalScale = it.totalScale,
          isEstimated = it.isEstimated,
          splitAdjusted = it.splitAdjusted,
        )
      },
    )
  }

  fun buildTrackGroupDetail(
    trackGroup: String,
    category: String,
    allMeta: List<EtfMetaEntity>,
    allFlows: List<EtfDailyFlowEntity>,
  ): DetailViewData {
    val groupMeta = allMeta.filter { it.trackGroup == trackGroup }
    val codes = groupMeta.map { it.code }.toSet()
    val flagshipCode = groupMeta.firstOrNull { it.isFlagship }?.code ?: groupMeta.firstOrNull()?.code

    val byDate = allFlows
      .filter { it.code in codes }
      .groupBy { it.tradeDate }
      .toSortedMap()

    val asc = byDate.map { (date, rows) ->
      val flagshipRow = rows.firstOrNull { it.code == flagshipCode } ?: rows.maxByOrNull { it.totalScale }
      DetailPoint(
        tradeDate = date,
        netInflowAmount = rows.sumOf { it.netInflowAmount },
        shareChange = rows.sumOf { it.shareChange },
        shares = rows.sumOf { it.shares },
        nav = flagshipRow?.nav ?: 1.0,
        pctChange = flagshipRow?.pctChange ?: 0.0,
        totalScale = rows.sumOf { it.totalScale },
        isEstimated = rows.any { it.isEstimated },
        splitAdjusted = rows.any { it.splitAdjusted },
      )
    }

    val desc = asc.reversed()
    val latest = desc.firstOrNull()
    val cum5 = desc.take(5).sumOf { it.netInflowAmount }
    val cum20 = desc.take(20).sumOf { it.netInflowAmount }
    val streak = computeStreak(desc.map { it.netInflowAmount })

    val navChange5d = if (desc.size >= 5 && desc[4].nav > 0.0) {
      ((desc[0].nav - desc[4].nav) / desc[4].nav) * 100.0
    } else if (desc.size >= 2 && desc.last().nav > 0.0) {
      ((desc.first().nav - desc.last().nav) / desc.last().nav) * 100.0
    } else {
      0.0
    }

    val divergence = detectDivergence(navChange5d, cum5, latest?.totalScale ?: 0.0)

    return DetailViewData(
      title = "${trackGroup}（赛道聚合）",
      subtitle = "覆盖 ${groupMeta.size} 只代表性 ETF · ${if (category == "broad") "宽基汇总" else "行业汇总"}",
      isTrackGroup = true,
      code = null,
      category = category,
      trackGroup = trackGroup,
      isFavorite = false,
      latestScale = latest?.totalScale ?: 0.0,
      todayNetInflow = latest?.netInflowAmount ?: 0.0,
      streakDays = streak,
      cumulative5d = cum5,
      cumulative20d = cum20,
      navChange5dPct = navChange5d,
      divergence = divergence,
      divergenceDescription = buildDivergenceDescription(divergence, navChange5d, cum5),
      series = asc,
    )
  }

  private fun computeStreak(descInflows: List<Double>): Int {
    if (descInflows.isEmpty()) return 0
    val first = descInflows.first()
    if (abs(first) < 0.01) return 0
    val positive = first > 0
    var count = 0
    for (v in descInflows) {
      if ((positive && v > 0.01) || (!positive && v < -0.01)) {
        count++
      } else {
        break
      }
    }
    return if (positive) count else -count
  }

  private fun computeWindowNavChangePct(descFlows: List<EtfDailyFlowEntity>, window: Int): Double {
    if (descFlows.size < 2) return descFlows.firstOrNull()?.pctChange ?: 0.0
    val latest = descFlows.first()
    val earlier = descFlows.getOrNull(window - 1) ?: descFlows.last()
    if (earlier.nav <= 0.0) return 0.0
    return ((latest.nav - earlier.nav) / earlier.nav) * 100.0
  }

  private fun detectDivergence(
    navChange5dPct: Double,
    cum5Wan: Double,
    latestScaleYi: Double,
  ): DivergenceType {
    // Threshold scales smoothly with fund size (minimum 2000万 or 0.4% of scale)
    val minSignificantWan = maxOf(2000.0, latestScaleYi * 40.0)
    return when {
      navChange5dPct <= -1.2 && cum5Wan >= minSignificantWan -> DivergenceType.BUY_THE_DIP
      navChange5dPct >= 1.5 && cum5Wan <= -minSignificantWan -> DivergenceType.SELL_THE_RALLY
      navChange5dPct >= 1.0 && cum5Wan >= minSignificantWan * 1.2 -> DivergenceType.INFLOW_RESONANCE
      else -> DivergenceType.NONE
    }
  }

  private fun buildDivergenceDescription(
    type: DivergenceType,
    navChange5dPct: Double,
    cum5Wan: Double,
  ): String = when (type) {
    DivergenceType.BUY_THE_DIP ->
      "近 5 个交易日单位净值累计变化 ${EtfFormatters.formatPct(navChange5dPct)}，但一级市场累计净申购 ${EtfFormatters.formatFlowAmount(cum5Wan)}，呈现典型「越跌越买」左侧吸筹背离信号。"
    DivergenceType.SELL_THE_RALLY ->
      "近 5 个交易日单位净值累计变化 ${EtfFormatters.formatPct(navChange5dPct)}，但一级市场累计净赎回 ${EtfFormatters.formatFlowAmount(cum5Wan)}，呈现典型「越涨越赎」逢高派发背离信号。"
    DivergenceType.INFLOW_RESONANCE ->
      "近 5 个交易日单位净值上涨 ${EtfFormatters.formatPct(navChange5dPct)} 且资金净流入 ${EtfFormatters.formatFlowAmount(cum5Wan)}，净值与增量资金同向共振。"
    DivergenceType.NONE -> ""
  }
}
