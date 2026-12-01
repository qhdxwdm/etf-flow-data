package com.example

import com.example.data.local.EtfDao
import com.example.data.local.EtfDailyFlowEntity
import com.example.data.local.EtfMetaEntity
import com.example.data.local.SyncMetadataEntity
import com.example.data.remote.EtfJsonParser
import com.example.data.repository.EtfRepository
import com.example.data.seed.DemoDataGenerator
import com.example.domain.FlowPeriod
import com.example.domain.SignalAnalyzer
import com.example.ui.EtfViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  private class FakeEtfDao : EtfDao {
    private val metas = MutableStateFlow<List<EtfMetaEntity>>(emptyList())
    private val flows = MutableStateFlow<List<EtfDailyFlowEntity>>(emptyList())
    private val metadata = MutableStateFlow<List<SyncMetadataEntity>>(emptyList())

    override fun observeAllMeta(): Flow<List<EtfMetaEntity>> = metas
    override suspend fun getAllMetaOnce(): List<EtfMetaEntity> = metas.value
    override suspend fun getMetaCount(): Int = metas.value.size
    override suspend fun getFlowCount(): Int = flows.value.size
    override suspend fun upsertAllMeta(items: List<EtfMetaEntity>) {
      val map = metas.value.associateBy { it.code }.toMutableMap()
      items.forEach { map[it.code] = it }
      metas.value = map.values.toList()
    }

    override suspend fun updateFavorite(code: String, isFavorite: Boolean) {
      metas.value = metas.value.map { if (it.code == code) it.copy(isFavorite = isFavorite) else it }
    }

    override fun observeAvailableDates(): Flow<List<String>> =
      flows.map { list -> list.map { it.tradeDate }.distinct().sortedDescending() }

    override fun observeAllFlows(): Flow<List<EtfDailyFlowEntity>> = flows
    override suspend fun getAllFlowsOnce(): List<EtfDailyFlowEntity> = flows.value
    override fun observeFlowsByCode(code: String): Flow<List<EtfDailyFlowEntity>> =
      flows.map { list -> list.filter { it.code == code }.sortedBy { it.tradeDate } }

    override suspend fun getFlowsForDateOnce(tradeDate: String): List<EtfDailyFlowEntity> =
      flows.value.filter { it.tradeDate == tradeDate }

    override suspend fun upsertAllFlows(items: List<EtfDailyFlowEntity>) {
      val map = flows.value.associateBy { it.tradeDate to it.code }.toMutableMap()
      items.forEach { map[it.tradeDate to it.code] = it }
      flows.value = map.values.toList()
    }

    override suspend fun clearAllFlows() { flows.value = emptyList() }
    override suspend fun clearAllMeta() { metas.value = emptyList() }
    override fun observeSyncMetadata(): Flow<List<SyncMetadataEntity>> = metadata
    override suspend fun getMetadataValue(key: String): String? =
      metadata.value.firstOrNull { it.key == key }?.value

    override suspend fun upsertMetadata(entry: SyncMetadataEntity) {
      val map = metadata.value.associateBy { it.key }.toMutableMap()
      map[entry.key] = entry
      metadata.value = map.values.toList()
    }

    override suspend fun upsertMetadataAll(entries: List<SyncMetadataEntity>) {
      val map = metadata.value.associateBy { it.key }.toMutableMap()
      entries.forEach { map[it.key] = it }
      metadata.value = map.values.toList()
    }
  }

  @Test
  fun demoDataGeneratorProducesComplete65EtfsOver60Days() {
    val (metas, flows) = DemoDataGenerator.generate()
    assertEquals(65, metas.size)
    assertEquals(65 * 60, flows.size)
    assertTrue(flows.none { it.netInflowAmount.isNaN() || it.nav.isNaN() || it.totalScale.isNaN() })

    val latestDate = flows.maxOf { it.tradeDate }
    assertEquals("2026-12-01", latestDate)

    val snapshots = SignalAnalyzer.buildSnapshotsForDate(latestDate, metas, flows)
    assertEquals(65, snapshots.size)

    val insights = SignalAnalyzer.extractKeyInsights(snapshots)
    assertTrue("Expected auto-extracted divergence/streak insights", insights.isNotEmpty())

    val broadAggs = SignalAnalyzer.aggregateByTrack(snapshots, "broad", FlowPeriod.DAY_1)
    val sectorAggs = SignalAnalyzer.aggregateByTrack(snapshots, "sector", FlowPeriod.DAY_5)
    assertEquals(9, broadAggs.size)
    assertEquals(13, sectorAggs.size)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun viewModelSeedsAndEmitsPopulatedState() = runBlocking {
    val testDispatcher = StandardTestDispatcher()
    Dispatchers.setMain(testDispatcher)
    try {
      val fakeDao = FakeEtfDao()
      val repo = EtfRepository(fakeDao)
      val vm = EtfViewModel(repo)

      testDispatcher.scheduler.advanceUntilIdle()

      val state = vm.uiState.first { !it.isLoading && it.snapshotsOnSelectedDate.isNotEmpty() }
      assertFalse(state.isLoading)
      assertEquals("2026-12-01", state.selectedDate)
      assertEquals(65, state.snapshotsOnSelectedDate.size)
      assertTrue(state.topInflowList.isNotEmpty())
      assertTrue(state.topOutflowList.isNotEmpty())
      assertTrue(state.favoriteSnapshots.isNotEmpty())
      assertEquals(65 * 60, state.totalCachedRecords)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun jsonParserExtractsDailyPayload() {
    val result = EtfJsonParser.parseAndNormalize(
      rawJson = EtfJsonParser.SAMPLE_DAILY_JSON,
      existingMetaByCode = emptyMap(),
      previousFlowByCode = emptyMap(),
    )
    assertEquals(3, result.flowItems.size)
    assertEquals("2026-12-01", result.flowItems.first().tradeDate)
  }
}
