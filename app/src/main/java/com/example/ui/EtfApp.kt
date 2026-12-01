package com.example.ui

import android.content.Intent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.WatchlistSettingsScreen
import com.example.ui.theme.EtfFlowTheme
import java.net.URLDecoder
import java.net.URLEncoder

object AppRoutes {
  const val HOME = "home"
  const val CATEGORIES = "categories"
  const val WATCHLIST = "watchlist"
  const val DETAIL_ETF = "detail_etf/{code}"
  const val DETAIL_TRACK = "detail_track/{category}/{trackGroup}"

  fun etfDetail(code: String): String = "detail_etf/$code"

  fun trackDetail(category: String, trackGroup: String): String {
    val encoded = URLEncoder.encode(trackGroup, "UTF-8")
    return "detail_track/$category/$encoded"
  }
}

private data class TopLevelTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val topLevelTabs = listOf(
  TopLevelTab(
    route = AppRoutes.HOME,
    labelRes = R.string.nav_home,
    selectedIcon = Icons.Filled.Dashboard,
    unselectedIcon = Icons.Outlined.Dashboard,
    testTag = "nav_tab_home",
  ),
  TopLevelTab(
    route = AppRoutes.CATEGORIES,
    labelRes = R.string.nav_categories,
    selectedIcon = Icons.Filled.PieChart,
    unselectedIcon = Icons.Outlined.PieChartOutline,
    testTag = "nav_tab_categories",
  ),
  TopLevelTab(
    route = AppRoutes.WATCHLIST,
    labelRes = R.string.nav_watchlist,
    selectedIcon = Icons.Filled.Tune,
    unselectedIcon = Icons.Outlined.Tune,
    testTag = "nav_tab_watchlist",
  ),
)

@Composable
fun EtfApp(viewModel: EtfViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        is UiEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
        is UiEvent.ShareCsvIntent -> {
          val chooser = Intent.createChooser(event.intent, "导出并分享 ETF 资金流 CSV")
          context.startActivity(chooser)
        }
      }
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val isTopLevel = currentRoute in topLevelTabs.map { it.route }

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  EtfFlowTheme(themePreference = uiState.themePreference) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useNavRail = maxWidth >= 680.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (isTopLevel && !useNavRail) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 2.dp,
            ) {
              topLevelTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val label = stringResource(tab.labelRes)
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTopLevel(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = label,
                    )
                  },
                  label = { Text(label) },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          if (isTopLevel && useNavRail) {
            NavigationRail(
              modifier = Modifier.fillMaxHeight(),
              containerColor = MaterialTheme.colorScheme.surface,
            ) {
              topLevelTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val label = stringResource(tab.labelRes)
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateTopLevel(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = label,
                    )
                  },
                  label = { Text(label) },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }

          NavHost(
            navController = navController,
            startDestination = AppRoutes.HOME,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          ) {
            composable(AppRoutes.HOME) {
              HomeScreen(
                uiState = uiState,
                onPrevDate = viewModel::goPrevDate,
                onNextDate = viewModel::goNextDate,
                onSelectDate = viewModel::selectDate,
                onRefresh = viewModel::refreshData,
                onResetDemoData = viewModel::resetToDemoData,
                onOpenEtfDetail = { code ->
                  navController.navigate(AppRoutes.etfDetail(code))
                },
              )
            }

            composable(AppRoutes.CATEGORIES) {
              CategoriesScreen(
                uiState = uiState,
                onSelectCategory = viewModel::selectCategory,
                onSelectPeriod = viewModel::selectPeriod,
                onToggleSortDirection = viewModel::toggleSortDirection,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenEtfDetail = { code ->
                  navController.navigate(AppRoutes.etfDetail(code))
                },
                onOpenTrackDetail = { trackGroup, category ->
                  navController.navigate(AppRoutes.trackDetail(category, trackGroup))
                },
              )
            }

            composable(AppRoutes.WATCHLIST) {
              WatchlistSettingsScreen(
                uiState = uiState,
                onOpenEtfDetail = { code ->
                  navController.navigate(AppRoutes.etfDetail(code))
                },
                onToggleFavorite = viewModel::toggleFavorite,
                onSaveAndSyncUrl = viewModel::saveBaseUrlAndSync,
                onImportRawJson = viewModel::importRawJson,
                onResetDemoData = viewModel::resetToDemoData,
                onExportCsv = { viewModel.exportCsv(context) },
                onSelectTheme = viewModel::setThemePreference,
              )
            }

            composable(
              route = AppRoutes.DETAIL_ETF,
              arguments = listOf(navArgument("code") { type = NavType.StringType }),
            ) { backStackEntry ->
              val code = backStackEntry.arguments?.getString("code").orEmpty()
              val detail = remember(code, uiState.allMeta, uiState.allFlows) {
                viewModel.buildSingleEtfDetail(code)
              }
              DetailScreen(
                detail = detail,
                onBack = { navController.popBackStack() },
                onToggleFavorite = viewModel::toggleFavorite,
              )
            }

            composable(
              route = AppRoutes.DETAIL_TRACK,
              arguments = listOf(
                navArgument("category") { type = NavType.StringType },
                navArgument("trackGroup") { type = NavType.StringType },
              ),
            ) { backStackEntry ->
              val category = backStackEntry.arguments?.getString("category").orEmpty()
              val rawTrack = backStackEntry.arguments?.getString("trackGroup").orEmpty()
              val trackGroup = remember(rawTrack) {
                runCatching { URLDecoder.decode(rawTrack, "UTF-8") }.getOrDefault(rawTrack)
              }
              val detail = remember(trackGroup, category, uiState.allMeta, uiState.allFlows) {
                viewModel.buildTrackGroupDetail(trackGroup, category)
              }
              DetailScreen(
                detail = detail,
                onBack = { navController.popBackStack() },
                onToggleFavorite = viewModel::toggleFavorite,
              )
            }
          }
        }
      }
    }
  }
}
