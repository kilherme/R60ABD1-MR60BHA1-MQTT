package com.example.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ActiveVitalAlert
import com.example.data.model.DayOfYearKey
import com.example.data.model.MqttConnectionState
import com.example.service.BackgroundPermissionsHelper
import com.example.service.BackgroundStatus
import com.example.service.MqttMonitorService
import com.example.ui.screens.ChartsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.MainViewModel
import com.example.ui.theme.LocalVitalColors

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
    val lifecycleOwner = LocalLifecycleOwner.current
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
    val activeAlert by viewModel.activeAlert.collectAsStateWithLifecycle()
    val isServiceRunning by MqttMonitorService.isRunning.collectAsStateWithLifecycle()

    var backgroundStatus by remember { mutableStateOf(BackgroundPermissionsHelper.checkStatus(context)) }
    var alertDismissed by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        backgroundStatus = BackgroundPermissionsHelper.checkStatus(context)
    }

    // Re-check permissions & battery optimization whenever app returns to foreground
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                backgroundStatus = BackgroundPermissionsHelper.checkStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatically start Foreground Service when connected while app is visible
    LaunchedEffect(connectionState) {
        val isActive = connectionState is MqttConnectionState.Connected ||
            connectionState is MqttConnectionState.Connecting ||
            connectionState is MqttConnectionState.Reconnecting
        if (isActive && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            MqttMonitorService.start(context)
        }
    }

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

    // Startup AlertDialog when battery optimization is still enabled or notifications are denied
    if (backgroundStatus.needsAttention && !alertDismissed) {
        BackgroundAlertDialog(
            status = backgroundStatus,
            onRequestBatteryExemption = {
                BackgroundPermissionsHelper.requestIgnoreBatteryOptimizations(context)
            },
            onRequestNotification = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { alertDismissed = true },
        )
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

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val contentModifier = Modifier.widthIn(max = 780.dp)
                    activeAlert?.let { alert ->
                        ActiveVitalAlertBanner(
                            alert = alert,
                            onDismiss = viewModel::dismissAlert,
                            modifier = contentModifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
                        )
                    }
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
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
                                        MqttMonitorService.stop(context)
                                        viewModel.disconnect()
                                    } else {
                                        if (settings.isConfigured) {
                                            MqttMonitorService.start(context)
                                        }
                                        viewModel.connectCurrent()
                                    }
                                },
                                modifier = contentModifier,
                            )

                            AppDestination.CHARTS -> ChartsScreen(
                                state = chartsUiState,
                                alertSettings = settings.alertSettings,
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
                                backgroundStatus = backgroundStatus,
                                isServiceRunning = isServiceRunning,
                                activeAlert = activeAlert,
                                onSaveSettings = viewModel::saveSettings,
                                onSaveAndConnect = { updated ->
                                    if (updated.isConfigured) {
                                        MqttMonitorService.start(context)
                                    }
                                    viewModel.saveAndConnect(updated)
                                },
                                onSaveAlertSettings = viewModel::saveAlertSettings,
                                onTriggerTestAlert = viewModel::triggerTestAlert,
                                onDismissAlert = viewModel::dismissAlert,
                                onDisconnect = {
                                    MqttMonitorService.stop(context)
                                    viewModel.disconnect()
                                },
                                onRequestBatteryExemption = {
                                    BackgroundPermissionsHelper.requestIgnoreBatteryOptimizations(context)
                                },
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onToggleForegroundService = {
                                    if (isServiceRunning) MqttMonitorService.stop(context)
                                    else MqttMonitorService.start(context)
                                },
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
}

@Composable
private fun BackgroundAlertDialog(
    status: BackgroundStatus,
    onRequestBatteryExemption: () -> Unit,
    onRequestNotification: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.BatteryAlert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Text(text = "Manter monitoramento ativo")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Para que o RadarVital continue recebendo e salvando dados do MR60BHA1 mesmo com a tela apagada, desative a otimização de bateria e permita notificações do serviço.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                PermissionStatusLine(
                    label = "Foreground Service",
                    ok = status.hasForegroundServicePermission,
                    detail = if (status.hasForegroundServicePermission) "Liberado" else "Pendente",
                )
                PermissionStatusLine(
                    label = "WakeLock (CPU ativa)",
                    ok = status.hasWakeLockPermission,
                    detail = if (status.hasWakeLockPermission) "Liberado" else "Pendente",
                )
                PermissionStatusLine(
                    label = "Otimização de bateria",
                    ok = status.isIgnoringBatteryOptimizations,
                    detail = if (status.isIgnoringBatteryOptimizations) "Desativada" else "Ativa",
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionStatusLine(
                        label = "Notificações do serviço",
                        ok = status.hasNotificationPermission,
                        detail = if (status.hasNotificationPermission) "Permitida" else "Pendente",
                    )
                }
            }
        },
        confirmButton = {
            if (!status.isIgnoringBatteryOptimizations) {
                Button(
                    onClick = onRequestBatteryExemption,
                    modifier = Modifier.testTag("battery_alert_confirm_button"),
                ) {
                    Text("Desativar otimização")
                }
            } else {
                Button(
                    onClick = onRequestNotification,
                    modifier = Modifier.testTag("notification_alert_confirm_button"),
                ) {
                    Text("Permitir notificações")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("battery_alert_dismiss_button"),
            ) {
                Text("Agora não")
            }
        },
    )
}

@Composable
private fun PermissionStatusLine(
    label: String,
    ok: Boolean,
    detail: String,
) {
    val vitals = LocalVitalColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (ok) vitals.presence else vitals.warning,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall,
            color = if (ok) vitals.presence else vitals.warning,
        )
    }
}

@Composable
private fun ActiveVitalAlertBanner(
    alert: ActiveVitalAlert,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = alert.titlePt,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = alert.messagePt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_active_alert_button"),
            ) {
                Text(
                    text = if (alert.isAlarmPlaying) "Silenciar" else "OK",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
