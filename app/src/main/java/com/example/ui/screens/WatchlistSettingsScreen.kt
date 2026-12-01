package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EtfMetaEntity
import com.example.data.remote.EtfJsonParser
import com.example.domain.EtfFlowSnapshot
import com.example.domain.EtfFormatters
import com.example.ui.EtfAppUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.flowTextColor
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericBodyStyle
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.theme.ThemePreference

@Composable
fun WatchlistSettingsScreen(
  uiState: EtfAppUiState,
  onOpenEtfDetail: (String) -> Unit,
  onToggleFavorite: (String, Boolean) -> Unit,
  onSaveAndSyncUrl: (String) -> Unit,
  onImportRawJson: (String) -> Unit,
  onResetDemoData: () -> Unit,
  onExportCsv: () -> Unit,
  onSelectTheme: (ThemePreference) -> Unit,
  modifier: Modifier = Modifier,
) {
  var urlInput by rememberSaveable { mutableStateOf(uiState.baseUrl) }
  LaunchedEffect(uiState.baseUrl) {
    if (uiState.baseUrl.isNotBlank() && urlInput.isBlank()) {
      urlInput = uiState.baseUrl
    }
  }

  var showManageWatchlist by remember { mutableStateOf(false) }
  var showJsonParserDialog by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 860.dp)
        .testTag("watchlist_settings_column"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Header
      item(key = "ws_header") {
        Column {
          Text(
            text = "自选与设置",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "星标置顶复盘 · 云端静态 JSON 同步 · 本地 CSV 导出",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 1. Watchlist Section
      item(key = "watchlist_header") {
        SectionHeader(
          title = "${stringResource(R.string.watchlist_section_title)} (${uiState.favoriteSnapshots.size})",
          trailing = {
            FilledTonalButton(
              onClick = { showManageWatchlist = true },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("manage_watchlist_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.watchlist_add), style = MaterialTheme.typography.labelLarge)
            }
          },
        )
      }

      if (uiState.favoriteSnapshots.isEmpty()) {
        item(key = "watchlist_empty") {
          TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.StarBorder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = stringResource(R.string.watchlist_empty_tip),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(uiState.favoriteSnapshots, key = { "fav_${it.meta.code}" }) { snapshot ->
          WatchlistItemCard(
            snapshot = snapshot,
            onClick = { onOpenEtfDetail(snapshot.meta.code) },
            onUnstar = { onToggleFavorite(snapshot.meta.code, false) },
          )
        }
      }

      // 2. Cloud Data Source & Auto-Parser Section
      item(key = "datasource_section") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader(title = stringResource(R.string.settings_datasource_title))
          TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = if (uiState.dataSourceMode == "remote") "当前模式：GitHub Pages 云端" else "当前模式：内置本地演示数据",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "最新交易日 ${uiState.selectedDate} · 上次刷新 ${uiState.lastRefreshTime.ifBlank { "--" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusPill(
                  text = "${uiState.allMeta.size}只标的",
                  contentColor = MaterialTheme.colorScheme.primary,
                  backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                )
              }

              OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("github_pages_url_input"),
                label = { Text(stringResource(R.string.settings_url_label)) },
                placeholder = { Text(stringResource(R.string.settings_url_hint)) },
                supportingText = {
                  Text("自动请求 meta.json、summary/recent_60d.json 及 daily/YYYY-MM-DD.json")
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
              )

              Button(
                onClick = { onSaveAndSyncUrl(urlInput) },
                enabled = !uiState.isSyncing && urlInput.isNotBlank(),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("sync_remote_button"),
              ) {
                if (uiState.isSyncing) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("正在拉取并解析云端 JSON…")
                } else {
                  Icon(imageVector = Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.settings_sync_remote))
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = { showJsonParserDialog = true },
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("open_json_parser_button"),
                ) {
                  Icon(imageVector = Icons.Filled.DataObject, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.settings_import_json), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                FilledTonalButton(
                  onClick = onResetDemoData,
                  enabled = !uiState.isSyncing,
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("reset_demo_data_button"),
                ) {
                  Icon(imageVector = Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.settings_reset_demo), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }

      // 3. Offline Cache & CSV Export Section
      item(key = "export_section") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader(title = stringResource(R.string.settings_export_title))
          TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = "本地 Room 离线数据库",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "已缓存 ${uiState.availableDates.size} 个交易日 · 共 ${uiState.totalCachedRecords} 条日度明细",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              FilledTonalButton(
                onClick = onExportCsv,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("export_csv_button"),
              ) {
                Icon(imageVector = Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.settings_export_csv))
              }
            }
          }
        }
      }

      // 4. Appearance Theme Switcher
      item(key = "theme_section") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader(title = stringResource(R.string.settings_theme_title))
          TerminalCard(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              val options = listOf(
                ThemePreference.SYSTEM to stringResource(R.string.theme_system),
                ThemePreference.LIGHT to stringResource(R.string.theme_light),
                ThemePreference.DARK to stringResource(R.string.theme_dark),
              )
              for ((pref, label) in options) {
                val active = uiState.themePreference == pref
                Surface(
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectTheme(pref) }
                    .testTag("theme_option_${pref.key}"),
                  shape = RoundedCornerShape(10.dp),
                  color = if (active) {
                    MaterialTheme.colorScheme.primaryContainer
                  } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                  },
                  border = BorderStroke(
                    1.dp,
                    if (active) MaterialTheme.colorScheme.primary else LocalMarketColors.current.cardBorder,
                  ),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = label,
                      style = MaterialTheme.typography.labelLarge,
                      color = if (active) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                      } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                      },
                    )
                  }
                }
              }
            }
          }
        }
      }

      item(key = "ws_bottom_spacer") {
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  if (showManageWatchlist) {
    ManageWatchlistDialog(
      allMeta = uiState.allMeta,
      onToggleFavorite = onToggleFavorite,
      onDismiss = { showManageWatchlist = false },
    )
  }

  if (showJsonParserDialog) {
    JsonAutoParserDialog(
      onParseAndImport = { raw ->
        onImportRawJson(raw)
        showJsonParserDialog = false
      },
      onDismiss = { showJsonParserDialog = false },
    )
  }
}

@Composable
private fun WatchlistItemCard(
  snapshot: EtfFlowSnapshot,
  onClick: () -> Unit,
  onUnstar: () -> Unit,
) {
  val todayColor = flowTextColor(snapshot.todayFlow.netInflowAmount)
  val cum5Color = flowTextColor(snapshot.cumulative5d)
  val pctColor = flowTextColor(snapshot.todayFlow.pctChange)

  TerminalCard(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick)
      .testTag("watchlist_card_${snapshot.meta.code}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = snapshot.meta.name,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = snapshot.meta.code,
            style = NumericSmallStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = snapshot.meta.trackGroup,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = EtfFormatters.formatPct(snapshot.todayFlow.pctChange),
            style = NumericSmallStyle,
            color = pctColor,
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "当日 ${EtfFormatters.formatFlowAmount(snapshot.todayFlow.netInflowAmount)}",
            style = NumericSmallStyle.copy(fontWeight = FontWeight.Bold),
            color = todayColor,
          )
          Text(
            text = "5日 ${EtfFormatters.formatFlowAmount(snapshot.cumulative5d)}",
            style = NumericSmallStyle,
            color = cum5Color,
          )
        }
        IconButton(
          onClick = onUnstar,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("unstar_button_${snapshot.meta.code}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = stringResource(R.string.action_unstar),
            tint = MaterialTheme.colorScheme.tertiary,
          )
        }
      }
    }
  }
}

@Composable
private fun ManageWatchlistDialog(
  allMeta: List<EtfMetaEntity>,
  onToggleFavorite: (String, Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  val filtered = remember(allMeta, query) {
    val q = query.trim().lowercase()
    if (q.isEmpty()) {
      allMeta
    } else {
      allMeta.filter {
        it.code.lowercase().contains(q) ||
          it.name.lowercase().contains(q) ||
          it.trackGroup.lowercase().contains(q)
      }
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("管理自选 ETF 池 (${allMeta.count { it.isFavorite }}/${allMeta.size})") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("搜索代码或名称…") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .height(340.dp),
        ) {
          items(filtered, key = { it.code }) { meta ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleFavorite(meta.code, !meta.isFavorite) }
                .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = meta.name,
                  style = MaterialTheme.typography.bodyLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${meta.code} · ${meta.trackGroup}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = { onToggleFavorite(meta.code, !meta.isFavorite) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = if (meta.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                  contentDescription = null,
                  tint = if (meta.isFavorite) {
                    MaterialTheme.colorScheme.tertiary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("完成")
      }
    },
  )
}

@Composable
private fun JsonAutoParserDialog(
  onParseAndImport: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var jsonText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("自动解析导入静态 JSON") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "支持粘贴 meta.json、summary/recent_60d.json 或 daily/YYYY-MM-DD.json。解析器将自动推导净流入公式并执行 ±30% 份额折算异常防护。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
          onClick = { jsonText = EtfJsonParser.SAMPLE_DAILY_JSON },
          modifier = Modifier.testTag("fill_sample_json_button"),
        ) {
          Text("一键填入示例 daily.json")
        }
        OutlinedTextField(
          value = jsonText,
          onValueChange = { jsonText = it },
          placeholder = { Text("{ \"trade_date\": \"2026-12-01\", \"items\": [...] }") },
          modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .testTag("json_parser_input"),
          textStyle = NumericSmallStyle,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onParseAndImport(jsonText) },
        enabled = jsonText.isNotBlank(),
        modifier = Modifier.testTag("confirm_json_parse_button"),
      ) {
        Text("解析并写入本地库")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}
