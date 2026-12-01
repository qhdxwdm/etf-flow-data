package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class EtfPoolItemDto(
  val code: String,
  val name: String,
  val market: String = "SH",
  val category: String = "broad",
  @Json(name = "track_group") val trackGroup: String = "",
  @Json(name = "is_flagship") val isFlagship: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class MetaResponse(
  @Json(name = "updated_at") val updatedAt: String = "",
  @Json(name = "latest_trade_date") val latestTradeDate: String = "",
  @Json(name = "available_dates") val availableDates: List<String> = emptyList(),
  @Json(name = "etf_pool") val etfPool: List<EtfPoolItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DailyFlowItemDto(
  val code: String,
  val name: String? = null,
  val market: String? = null,
  val category: String? = null,
  @Json(name = "track_group") val trackGroup: String? = null,
  @Json(name = "trade_date") val tradeDate: String? = null,
  val shares: Double = 0.0, // 万份
  @Json(name = "share_change") val shareChange: Double = 0.0, // 万份
  val nav: Double = 1.0, // 单位净值
  @Json(name = "pct_change") val pctChange: Double = 0.0, // %
  @Json(name = "net_inflow_amount") val netInflowAmount: Double? = null, // 万元
  @Json(name = "total_scale") val totalScale: Double? = null, // 亿元
  @Json(name = "is_estimated") val isEstimated: Boolean = false,
  @Json(name = "split_adjusted") val splitAdjusted: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class DailyFlowResponse(
  @Json(name = "trade_date") val tradeDate: String = "",
  @Json(name = "updated_at") val updatedAt: String = "",
  @Json(name = "is_estimated") val isEstimated: Boolean = false,
  val items: List<DailyFlowItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class Recent60dDayDto(
  @Json(name = "trade_date") val tradeDate: String,
  @Json(name = "is_estimated") val isEstimated: Boolean = false,
  val items: List<DailyFlowItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class Recent60dResponse(
  @Json(name = "updated_at") val updatedAt: String = "",
  @Json(name = "latest_trade_date") val latestTradeDate: String = "",
  val days: List<Recent60dDayDto> = emptyList(),
  val records: List<DailyFlowItemDto> = emptyList(),
)
