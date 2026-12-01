package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface EtfDao {
  @Query("SELECT * FROM etf_meta ORDER BY category ASC, track_group ASC, is_flagship DESC, code ASC")
  fun observeAllMeta(): Flow<List<EtfMetaEntity>>

  @Query("SELECT * FROM etf_meta")
  suspend fun getAllMetaOnce(): List<EtfMetaEntity>

  @Query("SELECT COUNT(*) FROM etf_meta")
  suspend fun getMetaCount(): Int

  @Query("SELECT COUNT(*) FROM etf_daily_flow")
  suspend fun getFlowCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAllMeta(items: List<EtfMetaEntity>)

  @Query("UPDATE etf_meta SET is_favorite = :isFavorite WHERE code = :code")
  suspend fun updateFavorite(code: String, isFavorite: Boolean)

  @Query("SELECT DISTINCT trade_date FROM etf_daily_flow ORDER BY trade_date DESC")
  fun observeAvailableDates(): Flow<List<String>>

  @Query("SELECT * FROM etf_daily_flow ORDER BY trade_date DESC")
  fun observeAllFlows(): Flow<List<EtfDailyFlowEntity>>

  @Query("SELECT * FROM etf_daily_flow ORDER BY trade_date DESC, net_inflow_amount DESC")
  suspend fun getAllFlowsOnce(): List<EtfDailyFlowEntity>

  @Query("SELECT * FROM etf_daily_flow WHERE code = :code ORDER BY trade_date ASC")
  fun observeFlowsByCode(code: String): Flow<List<EtfDailyFlowEntity>>

  @Query("SELECT * FROM etf_daily_flow WHERE trade_date = :tradeDate")
  suspend fun getFlowsForDateOnce(tradeDate: String): List<EtfDailyFlowEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAllFlows(items: List<EtfDailyFlowEntity>)

  @Query("DELETE FROM etf_daily_flow")
  suspend fun clearAllFlows()

  @Query("DELETE FROM etf_meta")
  suspend fun clearAllMeta()

  @Query("SELECT * FROM sync_metadata")
  fun observeSyncMetadata(): Flow<List<SyncMetadataEntity>>

  @Query("SELECT value FROM sync_metadata WHERE `key` = :key LIMIT 1")
  suspend fun getMetadataValue(key: String): String?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMetadata(entry: SyncMetadataEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMetadataAll(entries: List<SyncMetadataEntity>)

  @Transaction
  suspend fun replaceAllDataAtomic(
    meta: List<EtfMetaEntity>,
    flows: List<EtfDailyFlowEntity>,
    metadata: List<SyncMetadataEntity>,
  ) {
    clearAllFlows()
    clearAllMeta()
    upsertAllMeta(meta)
    upsertAllFlows(flows)
    upsertMetadataAll(metadata)
  }
}
