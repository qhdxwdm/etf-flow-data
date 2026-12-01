package com.example.data.repository

import android.content.Context
import android.content.Intent
import com.example.data.local.EtfDao
import com.example.data.local.EtfDailyFlowEntity
import com.example.data.local.EtfMetaEntity
import com.example.data.local.SyncMetadataEntity
import com.example.data.remote.EtfApiFactory
import com.example.data.remote.EtfJsonParser
import com.example.data.seed.DemoDataGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class EtfRepository(private val dao: EtfDao) {

  private val seedMutex = Mutex()

  val allMeta: Flow<List<EtfMetaEntity>> = dao.observeAllMeta()
  val allFlows: Flow<List<EtfDailyFlowEntity>> = dao.observeAllFlows()
  val availableDates: Flow<List<String>> = dao.observeAvailableDates()
  val syncMetadata: Flow<List<SyncMetadataEntity>> = dao.observeSyncMetadata()

  fun observeFlowsByCode(code: String): Flow<List<EtfDailyFlowEntity>> =
    dao.observeFlowsByCode(code)

  suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
    seedMutex.withLock {
      if (dao.getMetaCount() == 0 || dao.getFlowCount() == 0) {
        resetToDemoDataInternal(preserveFavorites = false)
      }
    }
  }

  suspend fun toggleFavorite(code: String, isFavorite: Boolean) = withContext(Dispatchers.IO) {
    dao.updateFavorite(code, isFavorite)
  }

  suspend fun saveThemeMode(themeKey: String) = withContext(Dispatchers.IO) {
    dao.upsertMetadata(SyncMetadataEntity(SyncMetadataEntity.KEY_THEME_MODE, themeKey))
  }

  suspend fun resetToDemoData(preserveFavorites: Boolean = true): String = withContext(Dispatchers.IO) {
    seedMutex.withLock {
      resetToDemoDataInternal(preserveFavorites = preserveFavorites)
    }
  }

  private suspend fun resetToDemoDataInternal(preserveFavorites: Boolean): String {
    val favCodes = if (preserveFavorites) {
      dao.getAllMetaOnce().filter { it.isFavorite }.map { it.code }.toSet()
    } else {
      emptySet()
    }
    val (metaList, flowList) = DemoDataGenerator.generate(existingFavorites = favCodes)
    val latestDate = flowList.maxOfOrNull { it.tradeDate } ?: "2026-12-01"
    val now = formatTimestamp()
    val metadataEntries = listOf(
      SyncMetadataEntity(SyncMetadataEntity.KEY_LATEST_TRADE_DATE, latestDate),
      SyncMetadataEntity(SyncMetadataEntity.KEY_LAST_REFRESH_TIME, now),
      SyncMetadataEntity(SyncMetadataEntity.KEY_DATA_SOURCE_MODE, "demo"),
    )
    dao.replaceAllDataAtomic(
      meta = metaList,
      flows = flowList,
      metadata = metadataEntries,
    )
    return "已加载内置演示数据：${metaList.size} 只 ETF · 60 个交易日"
  }

  suspend fun saveBaseUrlAndSync(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
    val normalized = EtfApiFactory.normalizeHttpsBaseUrl(rawUrl)
      ?: return@withContext Result.failure(
        IllegalArgumentException("地址必须以 https:// 开头，例如 https://user.github.io/etf-data/"),
      )

    dao.upsertMetadata(SyncMetadataEntity(SyncMetadataEntity.KEY_BASE_URL, normalized))
    syncFromRemote(normalized)
  }

  suspend fun refreshCurrentSource(): Result<String> = withContext(Dispatchers.IO) {
    val mode = dao.getMetadataValue(SyncMetadataEntity.KEY_DATA_SOURCE_MODE) ?: "demo"
    val baseUrl = dao.getMetadataValue(SyncMetadataEntity.KEY_BASE_URL).orEmpty()
    if (mode == "remote" && baseUrl.isNotBlank()) {
      syncFromRemote(baseUrl)
    } else {
      val now = formatTimestamp()
      dao.upsertMetadata(SyncMetadataEntity(SyncMetadataEntity.KEY_LAST_REFRESH_TIME, now))
      Result.success("演示数据已是最新（如需实时数据，请在「自选设置」填入 GitHub Pages 地址）")
    }
  }

  suspend fun syncFromRemote(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val api = EtfApiFactory.create(baseUrl)
      val existingMetaByCode = dao.getAllMetaOnce().associateBy { it.code }
      val metaResp = api.getMeta()

      val mergedMeta = metaResp.etfPool.map { dto ->
        val prev = existingMetaByCode[dto.code]
        EtfMetaEntity(
          code = dto.code.trim(),
          name = dto.name.trim(),
          market = dto.market.ifBlank { if (dto.code.startsWith("15")) "SZ" else "SH" },
          category = dto.category.ifBlank { "broad" },
          trackGroup = dto.trackGroup.ifBlank { "其他" },
          isFlagship = dto.isFlagship,
          isFavorite = prev?.isFavorite ?: false,
        )
      }
      if (mergedMeta.isNotEmpty()) {
        dao.upsertAllMeta(mergedMeta)
      }

      val updatedMetaMap = dao.getAllMetaOnce().associateBy { it.code }
      val allFlowsToSave = mutableListOf<EtfDailyFlowEntity>()
      val rollingPrev = mutableMapOf<String, EtfDailyFlowEntity>()
      var splitCount = 0

      // Fetch summary/recent_60d.json first
      val recent60d = runCatching { api.getRecent60d() }.getOrNull()
      if (recent60d != null && (recent60d.days.isNotEmpty() || recent60d.records.isNotEmpty())) {
        for (day in recent60d.days.sortedBy { it.tradeDate }) {
          val parsed = EtfJsonParser.convertDailyItems(
            defaultTradeDate = day.tradeDate,
            defaultEstimated = day.isEstimated,
            items = day.items,
            existingMetaByCode = updatedMetaMap,
            previousFlowByCode = rollingPrev,
            sourceLabel = "",
          )
          parsed.flowItems.forEach { f ->
            allFlowsToSave.add(f)
            rollingPrev[f.code] = f
          }
          splitCount += parsed.splitAdjustedCount
        }
        if (recent60d.records.isNotEmpty()) {
          val grouped = recent60d.records.groupBy { it.tradeDate ?: recent60d.latestTradeDate }
          for ((d, items) in grouped.toSortedMap()) {
            val parsed = EtfJsonParser.convertDailyItems(
              defaultTradeDate = d,
              defaultEstimated = false,
              items = items,
              existingMetaByCode = updatedMetaMap,
              previousFlowByCode = rollingPrev,
              sourceLabel = "",
            )
            parsed.flowItems.forEach { f ->
              allFlowsToSave.add(f)
              rollingPrev[f.code] = f
            }
            splitCount += parsed.splitAdjustedCount
          }
        }
      }

      // Also fetch latest single-day file for freshest exact/estimated details
      val targetLatestDate = metaResp.latestTradeDate.ifBlank {
        metaResp.availableDates.maxOrNull().orEmpty()
      }
      if (targetLatestDate.isNotBlank()) {
        val daily = runCatching { api.getDailyFlow(targetLatestDate) }.getOrNull()
        if (daily != null && daily.items.isNotEmpty()) {
          val parsed = EtfJsonParser.convertDailyItems(
            defaultTradeDate = daily.tradeDate.ifBlank { targetLatestDate },
            defaultEstimated = daily.isEstimated,
            items = daily.items,
            existingMetaByCode = updatedMetaMap,
            previousFlowByCode = rollingPrev,
            sourceLabel = "",
          )
          allFlowsToSave.addAll(parsed.flowItems)
          splitCount += parsed.splitAdjustedCount
        }
      }

      if (allFlowsToSave.isNotEmpty()) {
        dao.upsertAllFlows(allFlowsToSave)
      }

      val latestDate = targetLatestDate.ifBlank {
        allFlowsToSave.maxOfOrNull { it.tradeDate } ?: ""
      }
      val now = formatTimestamp()
      dao.upsertMetadataAll(
        listOf(
          SyncMetadataEntity(SyncMetadataEntity.KEY_LATEST_TRADE_DATE, latestDate),
          SyncMetadataEntity(SyncMetadataEntity.KEY_LAST_REFRESH_TIME, now),
          SyncMetadataEntity(SyncMetadataEntity.KEY_DATA_SOURCE_MODE, "remote"),
          SyncMetadataEntity(SyncMetadataEntity.KEY_BASE_URL, baseUrl),
        ),
      )

      "云端同步成功：更新 ${mergedMeta.size} 只标的、${allFlowsToSave.size} 条记录" +
        if (splitCount > 0) "（折算校正 $splitCount 条）" else ""
    }
  }

  /**
   * Parses user-pasted JSON (meta.json, recent_60d.json, or daily/YYYY-MM-DD.json) and persists to Room.
   */
  suspend fun importRawJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val existingMeta = dao.getAllMetaOnce().associateBy { it.code }
      val latestExistingFlows = dao.getAllFlowsOnce()
        .groupBy { it.code }
        .mapValuesNotNull { (_, list) -> list.maxByOrNull { it.tradeDate } }

      val parsed = EtfJsonParser.parseAndNormalize(
        rawJson = rawJson,
        existingMetaByCode = existingMeta,
        previousFlowByCode = latestExistingFlows,
      )

      if (parsed.metaItems.isNotEmpty()) {
        dao.upsertAllMeta(parsed.metaItems)
      }
      if (parsed.flowItems.isNotEmpty()) {
        dao.upsertAllFlows(parsed.flowItems)
        val latest = parsed.flowItems.maxOf { it.tradeDate }
        dao.upsertMetadata(SyncMetadataEntity(SyncMetadataEntity.KEY_LATEST_TRADE_DATE, latest))
      }
      dao.upsertMetadata(SyncMetadataEntity(SyncMetadataEntity.KEY_LAST_REFRESH_TIME, formatTimestamp()))
      parsed.summaryMessage
    }
  }

  suspend fun exportCsvShareIntent(context: Context): Result<Intent> = withContext(Dispatchers.IO) {
    val metaMap = dao.getAllMetaOnce().associateBy { it.code }
    val flows = dao.getAllFlowsOnce()
    if (flows.isEmpty()) {
      return@withContext Result.failure(IllegalStateException("本地暂无可导出的历史资金流记录"))
    }
    CsvExporter.exportAndBuildShareIntent(context, metaMap, flows)
  }

  private fun formatTimestamp(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

  private inline fun <K, V, R : Any> Map<K, V>.mapValuesNotNull(
    transform: (Map.Entry<K, V>) -> R?,
  ): Map<K, R> {
    val destination = LinkedHashMap<K, R>()
    for (entry in this) {
      val value = transform(entry)
      if (value != null) destination[entry.key] = value
    }
    return destination
  }
}
