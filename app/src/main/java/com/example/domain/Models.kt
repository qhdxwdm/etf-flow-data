package com.example.domain

import com.example.data.local.EtfDailyFlowEntity
import com.example.data.local.EtfMetaEntity

enum class FlowPeriod(val days: Int, val label: String) {
  DAY_1(1, "单日"),
  DAY_5(5, "近5日"),
  DAY_10(10, "近10日"),
  DAY_20(20, "近20日"),
  DAY_60(60, "近60日"),
}

enum class DivergenceType(val badge: String, val headline: String) {
  BUY_THE_DIP("越跌越买", "净值回落 · 资金逆势吸筹"),
  SELL_THE_RALLY("越涨越赎", "净值走强 · 资金逢高派发"),
  INFLOW_RESONANCE("量价共振", "净值上行 · 增量资金同向流入"),
  NONE("", ""),
}

data class KeyInsightSignal(
  val code: String,
  val name: String,
  val trackGroup: String,
  val category: String,
  val badge: String,
  val summary: String,
  val metricText: String,
  val isPositiveFlow: Boolean,
  val divergenceType: DivergenceType,
)

data class EtfFlowSnapshot(
  val meta: EtfMetaEntity,
  val todayFlow: EtfDailyFlowEntity,
  val cumulative5d: Double, // 万元
  val cumulative10d: Double, // 万元
  val cumulative20d: Double, // 万元
  val cumulative60d: Double, // 万元
  val streakDays: Int, // >0 continuous inflow days, <0 continuous outflow days
  val navChange5dPct: Double,
  val divergence: DivergenceType,
) {
  fun flowForPeriod(period: FlowPeriod): Double = when (period) {
    FlowPeriod.DAY_1 -> todayFlow.netInflowAmount
    FlowPeriod.DAY_5 -> cumulative5d
    FlowPeriod.DAY_10 -> cumulative10d
    FlowPeriod.DAY_20 -> cumulative20d
    FlowPeriod.DAY_60 -> cumulative60d
  }
}

data class TrackGroupAggregate(
  val trackGroup: String,
  val category: String,
  val etfCount: Int,
  val totalScale: Double, // 亿元
  val periodFlow: Double, // 万元 (selected period)
  val todayFlow: Double, // 万元
  val flagshipPctChange: Double,
  val members: List<EtfFlowSnapshot>,
)

data class DetailPoint(
  val tradeDate: String,
  val netInflowAmount: Double, // 万元
  val shareChange: Double, // 万份
  val shares: Double, // 万份
  val nav: Double,
  val pctChange: Double,
  val totalScale: Double, // 亿元
  val isEstimated: Boolean,
  val splitAdjusted: Boolean,
)

data class DetailViewData(
  val title: String,
  val subtitle: String,
  val isTrackGroup: Boolean,
  val code: String?, // null if track group
  val category: String,
  val trackGroup: String,
  val isFavorite: Boolean,
  val latestScale: Double, // 亿元
  val todayNetInflow: Double, // 万元
  val streakDays: Int,
  val cumulative5d: Double, // 万元
  val cumulative20d: Double, // 万元
  val navChange5dPct: Double,
  val divergence: DivergenceType,
  val divergenceDescription: String,
  val series: List<DetailPoint>, // ascending by tradeDate
)
