package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "etf_meta")
data class EtfMetaEntity(
  @PrimaryKey val code: String,
  val name: String,
  val market: String, // "SH" or "SZ"
  val category: String, // "broad" or "sector"
  @ColumnInfo(name = "track_group") val trackGroup: String,
  @ColumnInfo(name = "is_flagship") val isFlagship: Boolean = false,
  @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
)

@Entity(
  tableName = "etf_daily_flow",
  primaryKeys = ["trade_date", "code"],
  indices = [
    Index(value = ["code", "trade_date"]),
    Index(value = ["trade_date"]),
  ],
)
data class EtfDailyFlowEntity(
  @ColumnInfo(name = "trade_date") val tradeDate: String, // YYYY-MM-DD
  val code: String,
  val shares: Double, // 总份额（万份）
  @ColumnInfo(name = "share_change") val shareChange: Double, // 份额变动（万份）
  val nav: Double, // 单位净值
  @ColumnInfo(name = "pct_change") val pctChange: Double, // 日涨跌幅（%）
  @ColumnInfo(name = "net_inflow_amount") val netInflowAmount: Double, // 净流入金额（万元）
  @ColumnInfo(name = "total_scale") val totalScale: Double, // 最新规模（亿元）
  @ColumnInfo(name = "is_estimated") val isEstimated: Boolean = false,
  @ColumnInfo(name = "split_adjusted") val splitAdjusted: Boolean = false,
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
  @PrimaryKey val key: String,
  val value: String,
) {
  companion object {
    const val KEY_LATEST_TRADE_DATE = "latest_trade_date"
    const val KEY_LAST_REFRESH_TIME = "last_refresh_time"
    const val KEY_BASE_URL = "base_url"
    const val KEY_DATA_SOURCE_MODE = "data_source_mode" // "demo" or "remote"
    const val KEY_THEME_MODE = "theme_mode" // "system", "light", "dark"
  }
}
