package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.DayOfYearKey
import com.example.data.model.MqttConnectionState
import com.example.ui.screens.ChartsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.MainViewModel

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navItems = listOf(
    NavItem(AppDestination.LIVE, R.string.nav_live, Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_live"),
    NavItem(AppDestination.CHARTS, R.string.nav_charts, Icons.Rounded.ShowChart, Icons.Outlined.ShowChart, "nav_charts"),
    NavItem(AppDestination.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    NavItem(AppDestination.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
)

@Composable
fun RadarVitalRoot(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val liveSnapshot by viewModel.liveSnapshot.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val totalReadingsCount by viewModel.totalReadingsCount.collectAsStateWithLifecycle()
    val chartsUiState by viewModel.chartsUiState.collectAsStateWithLifecycle()
    val daySummaries by viewModel.daySummaries.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val logTopicFilter by viewModel.logTopicFilter.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.csvToShare.collect { (fileName, csv) ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_TEXT, csv)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Exportar $fileName"))
        }
    }

    BackHandler(enabled = selectedTab != AppDestination.LIVE) {
        viewModel.selectTab(AppDestination.LIVE)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        navItems.forEach { item ->
                            val isSelected = selectedTab == item.destination
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag),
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        navItems.forEach { item ->
                            val isSelected = selectedTab == item.destination
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val contentModifier = Modifier.widthIn(max = 780.dp)
                    when (selectedTab) {
                        AppDestination.LIVE -> LiveScreen(
                            snapshot = liveSnapshot,
                            connectionState = connectionState,
                            settings = settings,
                            totalSavedReadings = totalReadingsCount,
                            onOpenSettings = { viewModel.selectTab(AppDestination.SETTINGS) },
                            onOpenChartsToday = { viewModel.openChartsFor(DayOfYearKey.today()) },
                            onToggleConnection = {
                                if (connectionState is MqttConnectionState.Connected) {
                                    viewModel.disconnect()
                                } else {
                                    viewModel.connectCurrent()
                                }
                            },
                            modifier = contentModifier,
                        )

                        AppDestination.CHARTS -> ChartsScreen(
                            state = chartsUiState,
                            onShiftDay = viewModel::shiftChartDay,
                            onSelectDay = viewModel::selectChartDay,
                            onSetStartHour = viewModel::setStartHour,
                            onSetEndHour = viewModel::setEndHour,
                            onSetHourRange = viewModel::setHourRange,
                            onSelectWindowDuration = viewModel::selectWindowDuration,
                            onExportCsv = viewModel::exportCsv,
                            onOpenSettings = { viewModel.selectTab(AppDestination.SETTINGS) },
                            modifier = contentModifier,
                        )

                        AppDestination.HISTORY -> HistoryScreen(
                            daySummaries = daySummaries,
                            recentLogs = recentLogs,
                            selectedTopicFilter = logTopicFilter,
                            onSelectTopicFilter = viewModel::setLogTopicFilter,
                            onOpenPeriodCharts = { day, block ->
                                if (block == 0) viewModel.openChartsFor(day, 0, 12)
                                else viewModel.openChartsFor(day, 12, 24)
                            },
                            onExportDay = viewModel::exportCsv,
                            onDeleteDay = viewModel::deleteDay,
                            onOpenSettings = { viewModel.selectTab(AppDestination.SETTINGS) },
                            modifier = contentModifier,
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            settings = settings,
                            connectionState = connectionState,
                            liveSnapshot = liveSnapshot,
                            totalSavedReadings = totalReadingsCount,
                            onSaveSettings = viewModel::saveSettings,
                            onSaveAndConnect = viewModel::saveAndConnect,
                            onDisconnect = viewModel::disconnect,
                            onUpdateTheme = viewModel::updateTheme,
                            onClearAllData = viewModel::deleteAllData,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }
}
