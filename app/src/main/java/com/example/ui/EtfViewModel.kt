package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EtfDailyFlowEntity
import com.example.data.local.EtfMetaEntity
import com.example.data.local.SyncMetadataEntity
import com.example.data.repository.EtfRepository
import com.example.domain.DetailViewData
import com.example.domain.EtfFlowSnapshot
import com.example.domain.FlowPeriod
import com.example.domain.KeyInsightSignal
import com.example.domain.SignalAnalyzer
import com.example.domain.TrackGroupAggregate
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class DateSummaryItem(
  val tradeDate: String,
  val marketNetInflow: Double, // 万元
  val hasEstimated: Boolean,
)

data class EtfAppUiState(
  val isLoading: Boolean = true,
  val isSyncing: Boolean = false,
  val availableDates: List<String> = emptyList(), // descending
  val dateSummaries: List<DateSummaryItem> = emptyList(),
  val selectedDate: String = "",
  val canGoPrevDate: Boolean = false,
  val canGoNextDate: Boolean = false,
  val hasEstimatedOnSelectedDate: Boolean = false,
  val estimatedCountOnSelectedDate: Int = 0,
  val dataSourceMode: String = "demo", // "demo" or "remote"
  val baseUrl: String = "",
  val lastRefreshTime: String = "",
  val themePreference: ThemePreference = ThemePreference.SYSTEM,

  // Home summary
  val broadTotalInflow: Double = 0.0,
  val sectorTotalInflow: Double = 0.0,
  val marketTotalInflow: Double = 0.0,
  val topInflowList: List<EtfFlowSnapshot> = emptyList(),
  val topOutflowList: List<EtfFlowSnapshot> = emptyList(),
  val keyInsights: List<KeyInsightSignal> = emptyList(),

  // Categories
  val selectedCategory: String = "broad", // "broad" or "sector"
  val selectedPeriod: FlowPeriod = FlowPeriod.DAY_1,
  val sortDescending: Boolean = true,
  val searchQuery: String = "",
  val trackAggregates: List<TrackGroupAggregate> = emptyList(),

  // Watchlist & raw lookup
  val allMeta: List<EtfMetaEntity> = emptyList(),
  val allFlows: List<EtfDailyFlowEntity> = emptyList(),
  val snapshotsOnSelectedDate: List<EtfFlowSnapshot> = emptyList(),
  val favoriteSnapshots: List<EtfFlowSnapshot> = emptyList(),
  val totalCachedRecords: Int = 0,
)

sealed interface UiEvent {
  data class ShowSnackbar(val message: String) : UiEvent
  data class ShareCsvIntent(val intent: Intent) : UiEvent
}

class EtfViewModel(private val repository: EtfRepository) : ViewModel() {

  private val selectedDateOverride = MutableStateFlow<String?>(null)
  private val selectedCategory = MutableStateFlow("broad")
  private val selectedPeriod = MutableStateFlow(FlowPeriod.DAY_1)
  private val sortDescending = MutableStateFlow(true)
  private val searchQuery = MutableStateFlow("")
  private val isSyncing = MutableStateFlow(false)
  private val isSeeding = MutableStateFlow(true)

  private val _events = MutableSharedFlow<UiEvent>()
  val events: SharedFlow<UiEvent> = _events.asSharedFlow()

  private data class FilterState(
    val dateOverride: String?,
    val category: String,
    val period: FlowPeriod,
    val sortDescending: Boolean,
    val searchQuery: String,
    val isSyncing: Boolean,
    val isSeeding: Boolean,
  )

  private val filterFlow = combine(
    selectedDateOverride,
    selectedCategory,
    selectedPeriod,
    sortDescending,
    searchQuery,
  ) { dateOverride, category, period, desc, query ->
    FilterState(
      dateOverride = dateOverride,
      category = category,
      period = period,
      sortDescending = desc,
      searchQuery = query,
      isSyncing = false,
      isSeeding = true,
    )
  }.combine(isSyncing) { f, syncing -> f.copy(isSyncing = syncing) }
    .combine(isSeeding) { f, seeding -> f.copy(isSeeding = seeding) }

  val uiState: StateFlow<EtfAppUiState> = combine(
    repository.allMeta,
    repository.allFlows,
    repository.availableDates,
    repository.syncMetadata,
    filterFlow,
  ) { allMeta, allFlows, availableDates, syncMetaList, filters ->
    val metaMap = syncMetaList.associate { it.key to it.value }
    val activeDate = filters.dateOverride
      ?.takeIf { it in availableDates }
      ?: availableDates.firstOrNull().orEmpty()

    val dateIndex = availableDates.indexOf(activeDate)
    val canPrev = dateIndex >= 0 && dateIndex < availableDates.lastIndex
    val canNext = dateIndex > 0

    val snapshots = SignalAnalyzer.buildSnapshotsForDate(activeDate, allMeta, allFlows)
    val broadTotal = snapshots.filter { it.meta.category == "broad" }.sumOf { it.todayFlow.netInflowAmount }
    val sectorTotal = snapshots.filter { it.meta.category == "sector" }.sumOf { it.todayFlow.netInflowAmount }
    val estimatedCount = snapshots.count { it.todayFlow.isEstimated }

    val topInflow = snapshots
      .filter { it.todayFlow.netInflowAmount > 0.0 }
      .sortedByDescending { it.todayFlow.netInflowAmount }
      .take(10)

    val topOutflow = snapshots
      .filter { it.todayFlow.netInflowAmount < 0.0 }
      .sortedBy { it.todayFlow.netInflowAmount }
      .take(10)

    val insights = SignalAnalyzer.extractKeyInsights(snapshots)

    val q = filters.searchQuery.trim().lowercase()
    val filteredSnapshots = if (q.isEmpty()) {
      snapshots
    } else {
      snapshots.filter { s ->
        s.meta.code.lowercase().contains(q) ||
          s.meta.name.lowercase().contains(q) ||
          s.meta.trackGroup.lowercase().contains(q)
      }
    }

    val aggregates = SignalAnalyzer.aggregateByTrack(
      snapshots = filteredSnapshots,
      category = filters.category,
      period = filters.period,
      descending = filters.sortDescending,
    )

    val favorites = snapshots
      .filter { it.meta.isFavorite }
      .sortedByDescending { it.todayFlow.netInflowAmount }

    val dateSummaries = allFlows
      .groupBy { it.tradeDate }
      .entries
      .sortedByDescending { it.key }
      .map { (date, list) ->
        DateSummaryItem(
          tradeDate = date,
          marketNetInflow = list.sumOf { it.netInflowAmount },
          hasEstimated = list.any { it.isEstimated },
        )
      }

    EtfAppUiState(
      isLoading = (allMeta.isEmpty() || allFlows.isEmpty()) && filters.isSeeding,
      isSyncing = filters.isSyncing,
      availableDates = availableDates,
      dateSummaries = dateSummaries,
      selectedDate = activeDate,
      canGoPrevDate = canPrev,
      canGoNextDate = canNext,
      hasEstimatedOnSelectedDate = estimatedCount > 0,
      estimatedCountOnSelectedDate = estimatedCount,
      dataSourceMode = metaMap[SyncMetadataEntity.KEY_DATA_SOURCE_MODE] ?: "demo",
      baseUrl = metaMap[SyncMetadataEntity.KEY_BASE_URL].orEmpty(),
      lastRefreshTime = metaMap[SyncMetadataEntity.KEY_LAST_REFRESH_TIME].orEmpty(),
      themePreference = ThemePreference.fromKey(metaMap[SyncMetadataEntity.KEY_THEME_MODE]),
      broadTotalInflow = broadTotal,
      sectorTotalInflow = sectorTotal,
      marketTotalInflow = broadTotal + sectorTotal,
      topInflowList = topInflow,
      topOutflowList = topOutflow,
      keyInsights = insights,
      selectedCategory = filters.category,
      selectedPeriod = filters.period,
      sortDescending = filters.sortDescending,
      searchQuery = filters.searchQuery,
      trackAggregates = aggregates,
      allMeta = allMeta,
      allFlows = allFlows,
      snapshotsOnSelectedDate = snapshots,
      favoriteSnapshots = favorites,
      totalCachedRecords = allFlows.size,
    )
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = EtfAppUiState(),
    )

  init {
    viewModelScope.launch {
      try {
        repository.ensureSeeded()
        withTimeoutOrNull(3_000) {
          repository.allFlows.first { it.isNotEmpty() }
        }
      } catch (e: Exception) {
        _events.emit(UiEvent.ShowSnackbar("初始化数据异常：${e.message ?: "请点击重试"}"))
      } finally {
        isSeeding.value = false
      }
    }
  }

  fun selectDate(date: String) {
    selectedDateOverride.value = date
  }

  fun goPrevDate() {
    val state = uiState.value
    val idx = state.availableDates.indexOf(state.selectedDate)
    if (idx >= 0 && idx < state.availableDates.lastIndex) {
      selectedDateOverride.value = state.availableDates[idx + 1]
    }
  }

  fun goNextDate() {
    val state = uiState.value
    val idx = state.availableDates.indexOf(state.selectedDate)
    if (idx > 0) {
      selectedDateOverride.value = state.availableDates[idx - 1]
    }
  }

  fun selectCategory(category: String) {
    selectedCategory.value = category
  }

  fun selectPeriod(period: FlowPeriod) {
    selectedPeriod.value = period
  }

  fun toggleSortDirection() {
    sortDescending.value = !sortDescending.value
  }

  fun updateSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun toggleFavorite(code: String, targetFavorite: Boolean) {
    viewModelScope.launch {
      repository.toggleFavorite(code, targetFavorite)
    }
  }

  fun setThemePreference(pref: ThemePreference) {
    viewModelScope.launch {
      repository.saveThemeMode(pref.key)
    }
  }

  fun refreshData() {
    if (isSyncing.value) return
    viewModelScope.launch {
      isSyncing.value = true
      val res = repository.refreshCurrentSource()
      isSyncing.value = false
      res.fold(
        onSuccess = { msg -> _events.emit(UiEvent.ShowSnackbar(msg)) },
        onFailure = { err -> _events.emit(UiEvent.ShowSnackbar("刷新失败：${err.message ?: "请检查网络或地址"}")) },
      )
    }
  }

  fun saveBaseUrlAndSync(rawUrl: String) {
    if (isSyncing.value) return
    viewModelScope.launch {
      isSyncing.value = true
      val res = repository.saveBaseUrlAndSync(rawUrl)
      isSyncing.value = false
      res.fold(
        onSuccess = { msg ->
          selectedDateOverride.value = null
          _events.emit(UiEvent.ShowSnackbar(msg))
        },
        onFailure = { err ->
          _events.emit(UiEvent.ShowSnackbar("同步失败：${err.message ?: "无法连接到 GitHub Pages"}"))
        },
      )
    }
  }

  fun importRawJson(rawJson: String) {
    viewModelScope.launch {
      val res = repository.importRawJson(rawJson)
      res.fold(
        onSuccess = { msg ->
          selectedDateOverride.value = null
          _events.emit(UiEvent.ShowSnackbar(msg))
        },
        onFailure = { err ->
          _events.emit(UiEvent.ShowSnackbar("解析失败：${err.message ?: "JSON 格式错误"}"))
        },
      )
    }
  }

  fun resetToDemoData() {
    viewModelScope.launch {
      isSyncing.value = true
      val msg = repository.resetToDemoData(preserveFavorites = true)
      selectedDateOverride.value = null
      isSyncing.value = false
      _events.emit(UiEvent.ShowSnackbar(msg))
    }
  }

  fun exportCsv(context: Context) {
    viewModelScope.launch {
      val res = repository.exportCsvShareIntent(context)
      res.fold(
        onSuccess = { intent -> _events.emit(UiEvent.ShareCsvIntent(intent)) },
        onFailure = { err -> _events.emit(UiEvent.ShowSnackbar("导出失败：${err.message ?: "未知错误"}")) },
      )
    }
  }

  fun buildSingleEtfDetail(code: String): DetailViewData? {
    val state = uiState.value
    val meta = state.allMeta.firstOrNull { it.code == code } ?: return null
    val flows = state.allFlows.filter { it.code == code }
    return SignalAnalyzer.buildSingleEtfDetail(meta, flows)
  }

  fun buildTrackGroupDetail(trackGroup: String, category: String): DetailViewData? {
    val state = uiState.value
    if (state.allMeta.none { it.trackGroup == trackGroup }) return null
    return SignalAnalyzer.buildTrackGroupDetail(trackGroup, category, state.allMeta, state.allFlows)
  }

  class Factory(private val repository: EtfRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return EtfViewModel(repository) as T
    }
  }
}
