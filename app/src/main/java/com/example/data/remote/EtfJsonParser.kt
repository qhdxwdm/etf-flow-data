package com.example.data.remote

import com.example.data.local.EtfDailyFlowEntity
import com.example.data.local.EtfMetaEntity
import kotlin.math.abs
import kotlin.math.roundToInt

data class ParsedImportResult(
  val metaItems: List<EtfMetaEntity>,
  val flowItems: List<EtfDailyFlowEntity>,
  val splitAdjustedCount: Int,
  val summaryMessage: String,
)

/**
 * Automatically parses meta.json, summary/recent_60d.json, or daily/YYYY-MM-DD.json payloads,
 * fills missing derived metrics (net_inflow_amount = share_change * nav), and runs Section 3.3
 * share-split anomaly guard (±30% share jump + inverse NAV ratio check).
 */
object EtfJsonParser {

  fun parseAndNormalize(
    rawJson: String,
    existingMetaByCode: Map<String, EtfMetaEntity>,
    previousFlowByCode: Map<String, EtfDailyFlowEntity>,
  ): ParsedImportResult {
    val trimmed = rawJson.trim()
    require(trimmed.isNotEmpty()) { "请输入要解析的 JSON 内容" }

    val moshi = EtfApiFactory.moshi

    // 1. Try DailyFlowResponse
    if (trimmed.contains("\"trade_date\"") && trimmed.contains("\"items\"") && !trimmed.contains("\"days\"")) {
      val daily = moshi.adapter(DailyFlowResponse::class.java).fromJson(trimmed)
      if (daily != null && daily.items.isNotEmpty()) {
        return convertDailyItems(
          defaultTradeDate = daily.tradeDate,
          defaultEstimated = daily.isEstimated,
          items = daily.items,
          existingMetaByCode = existingMetaByCode,
          previousFlowByCode = previousFlowByCode,
          sourceLabel = "单日明细 JSON (${daily.tradeDate})",
        )
      }
    }

    // 2. Try Recent60dResponse
    if (trimmed.contains("\"days\"") || trimmed.contains("\"records\"")) {
      val recent = moshi.adapter(Recent60dResponse::class.java).fromJson(trimmed)
      if (recent != null && (recent.days.isNotEmpty() || recent.records.isNotEmpty())) {
        val allFlows = mutableListOf<EtfDailyFlowEntity>()
        val discoveredMeta = mutableMapOf<String, EtfMetaEntity>()
        val rollingPrev = previousFlowByCode.toMutableMap()
        var splitCount = 0

        val sortedDays = recent.days.sortedBy { it.tradeDate }
        for (day in sortedDays) {
          val converted = convertDailyItems(
            defaultTradeDate = day.tradeDate,
            defaultEstimated = day.isEstimated,
            items = day.items,
            existingMetaByCode = existingMetaByCode + discoveredMeta,
            previousFlowByCode = rollingPrev,
            sourceLabel = "",
          )
          converted.metaItems.forEach { discoveredMeta[it.code] = it }
          converted.flowItems.forEach { flow ->
            allFlows.add(flow)
            rollingPrev[flow.code] = flow
          }
          splitCount += converted.splitAdjustedCount
        }

        if (recent.records.isNotEmpty()) {
          val grouped = recent.records.groupBy { it.tradeDate ?: recent.latestTradeDate }
          for ((date, items) in grouped.toSortedMap()) {
            val converted = convertDailyItems(
              defaultTradeDate = date,
              defaultEstimated = false,
              items = items,
              existingMetaByCode = existingMetaByCode + discoveredMeta,
              previousFlowByCode = rollingPrev,
              sourceLabel = "",
            )
            converted.metaItems.forEach { discoveredMeta[it.code] = it }
            converted.flowItems.forEach { flow ->
              allFlows.add(flow)
              rollingPrev[flow.code] = flow
            }
            splitCount += converted.splitAdjustedCount
          }
        }

        return ParsedImportResult(
          metaItems = discoveredMeta.values.toList(),
          flowItems = allFlows,
          splitAdjustedCount = splitCount,
          summaryMessage = "已自动解析 60日汇总包：${allFlows.size} 条记录" +
            if (splitCount > 0) "（含 $splitCount 条折算还原）" else "",
        )
      }
    }

    // 3. Try MetaResponse
    if (trimmed.contains("\"etf_pool\"")) {
      val meta = moshi.adapter(MetaResponse::class.java).fromJson(trimmed)
      if (meta != null && meta.etfPool.isNotEmpty()) {
        val entities = meta.etfPool.map { dto ->
          val existing = existingMetaByCode[dto.code]
          EtfMetaEntity(
            code = dto.code.trim(),
            name = dto.name.trim(),
            market = dto.market.ifBlank { inferMarket(dto.code) },
            category = dto.category.ifBlank { "broad" },
            trackGroup = dto.trackGroup.ifBlank { "其他" },
            isFlagship = dto.isFlagship,
            isFavorite = existing?.isFavorite ?: false,
          )
        }
        return ParsedImportResult(
          metaItems = entities,
          flowItems = emptyList(),
          splitAdjustedCount = 0,
          summaryMessage = "已解析元数据索引：更新 ${entities.size} 只监控池 ETF",
        )
      }
    }

    throw IllegalArgumentException(
      "无法识别 JSON 结构，请确认符合 meta.json / summary/recent_60d.json / daily/YYYY-MM-DD.json 规范",
    )
  }

  fun convertDailyItems(
    defaultTradeDate: String,
    defaultEstimated: Boolean,
    items: List<DailyFlowItemDto>,
    existingMetaByCode: Map<String, EtfMetaEntity>,
    previousFlowByCode: Map<String, EtfDailyFlowEntity>,
    sourceLabel: String,
  ): ParsedImportResult {
    val metaList = mutableListOf<EtfMetaEntity>()
    val flowList = mutableListOf<EtfDailyFlowEntity>()
    var splitCount = 0

    for (dto in items) {
      val code = dto.code.trim()
      if (code.isEmpty()) continue
      val tradeDate = (dto.tradeDate ?: defaultTradeDate).trim()
      if (tradeDate.isEmpty()) continue

      val existingMeta = existingMetaByCode[code]
      if (existingMeta == null && !dto.name.isNullOrBlank()) {
        metaList.add(
          EtfMetaEntity(
            code = code,
            name = dto.name.trim(),
            market = dto.market?.ifBlank { inferMarket(code) } ?: inferMarket(code),
            category = dto.category?.ifBlank { "sector" } ?: "sector",
            trackGroup = dto.trackGroup?.ifBlank { "自定义导入" } ?: "自定义导入",
            isFlagship = false,
            isFavorite = false,
          ),
        )
      }

      val prev = previousFlowByCode[code]
      var effectiveShareChange = dto.shareChange
      var effectiveNetInflow = dto.netInflowAmount
      var splitAdjusted = dto.splitAdjusted

      // Section 3.3 Split-adjustment anomaly detection (±30% share jump with inverse NAV scaling)
      if (!splitAdjusted && prev != null && prev.shares > 0.0 && prev.nav > 0.0 && dto.shares > 0.0 && dto.nav > 0.0) {
        val shareRatio = dto.shares / prev.shares
        val rawJumpPct = abs(shareRatio - 1.0)
        if (rawJumpPct > 0.30) {
          val navRatio = dto.nav / prev.nav
          val product = shareRatio * navRatio
          // If shares doubled and NAV halved (product ≈ 1.0), it's a split/merge!
          if (product in 0.85..1.15) {
            val splitFactor = (shareRatio * 2.0).roundToInt() / 2.0
            val comparablePrevShares = prev.shares * (if (splitFactor > 0.0) splitFactor else shareRatio)
            effectiveShareChange = dto.shares - comparablePrevShares
            effectiveNetInflow = effectiveShareChange * dto.nav
            splitAdjusted = true
          }
        }
      }

      if (splitAdjusted) splitCount++

      val computedNetInflow = effectiveNetInflow ?: (effectiveShareChange * dto.nav)
      val computedScale = dto.totalScale ?: ((dto.shares * dto.nav) / 10000.0)

      flowList.add(
        EtfDailyFlowEntity(
          tradeDate = tradeDate,
          code = code,
          shares = dto.shares,
          shareChange = effectiveShareChange,
          nav = dto.nav,
          pctChange = dto.pctChange,
          netInflowAmount = computedNetInflow,
          totalScale = computedScale,
          isEstimated = dto.isEstimated || defaultEstimated,
          splitAdjusted = splitAdjusted,
        ),
      )
    }

    val msg = if (sourceLabel.isNotBlank()) {
      "已解析 $sourceLabel：${flowList.size} 只 ETF" +
        if (splitCount > 0) "（触发 $splitCount 处份额折算校正）" else ""
    } else {
      ""
    }
    return ParsedImportResult(
      metaItems = metaList,
      flowItems = flowList,
      splitAdjustedCount = splitCount,
      summaryMessage = msg,
    )
  }

  private fun inferMarket(code: String): String =
    if (code.startsWith("15") || code.startsWith("16")) "SZ" else "SH"

  /** Built-in valid sample daily JSON for one-tap parser demo/verification */
  const val SAMPLE_DAILY_JSON = """{
  "trade_date": "2026-12-01",
  "updated_at": "2026-12-01 21:35:00",
  "is_estimated": false,
  "items": [
    {
      "code": "510300",
      "name": "沪深300ETF华泰柏瑞",
      "category": "broad",
      "track_group": "沪深300",
      "shares": 8725400.0,
      "share_change": 68420.0,
      "nav": 4.185,
      "pct_change": -0.62,
      "net_inflow_amount": 286337.7,
      "total_scale": 3651.58,
      "is_estimated": false
    },
    {
      "code": "159915",
      "name": "创业板ETF易方达",
      "category": "broad",
      "track_group": "创业板指",
      "shares": 3912000.0,
      "share_change": 31500.0,
      "nav": 2.248,
      "pct_change": -0.84,
      "net_inflow_amount": 70812.0,
      "total_scale": 879.42,
      "is_estimated": false
    },
    {
      "code": "512480",
      "name": "半导体ETF国联安",
      "category": "sector",
      "track_group": "半导体/芯片",
      "shares": 2485000.0,
      "share_change": -42600.0,
      "nav": 1.132,
      "pct_change": 2.35,
      "net_inflow_amount": -48223.2,
      "total_scale": 281.30,
      "is_estimated": false
    }
  ]
}"""
}
