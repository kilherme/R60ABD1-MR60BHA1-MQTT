package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Topic
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ActiveVitalAlert
import com.example.data.model.AlertAction
import com.example.data.model.LiveSensorSnapshot
import com.example.data.model.MqttConnectionState
import com.example.data.model.MqttProtocol
import com.example.data.model.MqttSettings
import com.example.data.model.MqttTopics
import com.example.data.model.ThemePreference
import com.example.data.model.VitalAlertSettings
import com.example.service.BackgroundStatus
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.theme.LocalVitalColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun SettingsScreen(
    settings: MqttSettings,
    connectionState: MqttConnectionState,
    liveSnapshot: LiveSensorSnapshot,
    totalSavedReadings: Int,
    backgroundStatus: BackgroundStatus,
    isServiceRunning: Boolean,
    activeAlert: ActiveVitalAlert?,
    onSaveSettings: (MqttSettings) -> Unit,
    onSaveAndConnect: (MqttSettings) -> Unit,
    onSaveAlertSettings: (VitalAlertSettings) -> Unit,
    onTriggerTestAlert: (VitalAlertSettings) -> Unit,
    onDismissAlert: () -> Unit,
    onDisconnect: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleForegroundService: () -> Unit,
    onUpdateTheme: (ThemePreference) -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    var protocol by remember { mutableStateOf(settings.protocol) }
    var host by remember { mutableStateOf(settings.host) }
    var portText by remember { mutableStateOf(settings.port.toString()) }
    var clientId by remember { mutableStateOf(settings.clientId) }
    var username by remember { mutableStateOf(settings.username) }
    var password by remember { mutableStateOf(settings.password) }
    var qos by remember { mutableIntStateOf(settings.qos) }
    var autoReconnect by remember { mutableStateOf(settings.autoReconnect) }
    var keepAliveText by remember { mutableStateOf(settings.keepAliveSeconds.toString()) }
    var saveIntervalText by remember { mutableStateOf(settings.saveIntervalSeconds.toString()) }
    var retentionDaysText by remember { mutableStateOf(settings.retentionDays.toString()) }
    var passwordVisible by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var syncedFromStore by remember { mutableStateOf(false) }

    var alertEnabled by remember { mutableStateOf(settings.alertSettings.enabled) }
    var hrMinText by remember { mutableStateOf(formatLimitInput(settings.alertSettings.hrMin)) }
    var hrMaxText by remember { mutableStateOf(formatLimitInput(settings.alertSettings.hrMax)) }
    var brMinText by remember { mutableStateOf(formatLimitInput(settings.alertSettings.brMin)) }
    var brMaxText by remember { mutableStateOf(formatLimitInput(settings.alertSettings.brMax)) }
    var consecutiveText by remember { mutableStateOf(settings.alertSettings.consecutiveThreshold.toString()) }
    var alertAction by remember { mutableStateOf(settings.alertSettings.action) }
    var alertSynced by remember { mutableStateOf(false) }

    LaunchedEffect(settings) {
        if (!syncedFromStore && (settings.host.isNotEmpty() || settings.clientId.isNotEmpty())) {
            protocol = settings.protocol
            host = settings.host
            portText = settings.port.toString()
            clientId = settings.clientId
            username = settings.username
            password = settings.password
            qos = settings.qos
            autoReconnect = settings.autoReconnect
            keepAliveText = settings.keepAliveSeconds.toString()
            saveIntervalText = settings.saveIntervalSeconds.toString()
            retentionDaysText = settings.retentionDays.toString()
            syncedFromStore = true
        }
        if (!alertSynced && settings.clientId.isNotEmpty()) {
            alertEnabled = settings.alertSettings.enabled
            hrMinText = formatLimitInput(settings.alertSettings.hrMin)
            hrMaxText = formatLimitInput(settings.alertSettings.hrMax)
            brMinText = formatLimitInput(settings.alertSettings.brMin)
            brMaxText = formatLimitInput(settings.alertSettings.brMax)
            consecutiveText = settings.alertSettings.consecutiveThreshold.toString()
            alertAction = settings.alertSettings.action
            alertSynced = true
        }
    }

    fun buildEditedAlertSettings(): VitalAlertSettings = VitalAlertSettings(
        enabled = alertEnabled,
        hrMin = hrMinText.replace(',', '.').toFloatOrNull()?.coerceIn(1f, 300f) ?: 50f,
        hrMax = hrMaxText.replace(',', '.').toFloatOrNull()?.coerceIn(1f, 300f) ?: 120f,
        brMin = brMinText.replace(',', '.').toFloatOrNull()?.coerceIn(1f, 120f) ?: 10f,
        brMax = brMaxText.replace(',', '.').toFloatOrNull()?.coerceIn(1f, 120f) ?: 24f,
        consecutiveThreshold = consecutiveText.toIntOrNull()?.coerceIn(1, 200) ?: 5,
        action = alertAction,
    )

    fun buildEditedSettings(): MqttSettings = settings.copy(
        protocol = protocol,
        host = host.trim(),
        port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: protocol.defaultPort,
        clientId = clientId.trim(),
        username = username.trim(),
        password = password,
        qos = qos,
        autoReconnect = autoReconnect,
        keepAliveSeconds = keepAliveText.toIntOrNull()?.coerceIn(10, 300) ?: 30,
        saveIntervalSeconds = saveIntervalText.toIntOrNull()?.coerceIn(0, 300) ?: 0,
        retentionDays = retentionDaysText.toIntOrNull()?.coerceIn(7, 730) ?: 365,
        alertSettings = buildEditedAlertSettings(),
    )

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Apagar todo o histórico?") },
            text = { Text("Esta ação removerá permanentemente os $totalSavedReadings registros salvos neste dispositivo.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllData()
                        showClearDialog = false
                    }
                ) {
                    Text("Apagar tudo", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    val isConnected = connectionState is MqttConnectionState.Connected

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Broker MQTT",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Conexão TCP, TLS ou WebSocket com MR60BHA1",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ConnectionStatusPill(state = connectionState, onClick = {})
            }
        }

        // Error detail card
        if (connectionState is MqttConnectionState.Error) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = connectionState.message,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        connectionState.detail?.let {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Broker Form Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Router, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Servidor e Autenticação", style = MaterialTheme.typography.titleMedium)
                    }

                    // Protocol chips
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MqttProtocol.entries.forEach { p ->
                            FilterChip(
                                selected = protocol == p,
                                onClick = {
                                    protocol = p
                                    portText = p.defaultPort.toString()
                                },
                                label = { Text(p.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text("Host ou IP") },
                            placeholder = { Text("192.168.1.100") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(2f)
                                .testTag("mqtt_host_input"),
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter { ch -> ch.isDigit() }.take(5) },
                            label = { Text("Porta") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mqtt_port_input"),
                        )
                    }

                    OutlinedTextField(
                        value = clientId,
                        onValueChange = { clientId = it },
                        label = { Text("Client ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mqtt_client_id_input"),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Usuário (opcional)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mqtt_user_input"),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Senha") },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = stringResource(R.string.cd_toggle_password),
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mqtt_password_input"),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Text("QoS", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Qualidade de entrega MQTT",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0, 1, 2).forEach { q ->
                                FilterChip(
                                    selected = qos == q,
                                    onClick = { qos = q },
                                    label = { Text("QoS $q", style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reconexão automática", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Tenta reconectar caso o broker caia",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoReconnect,
                            onCheckedChange = { autoReconnect = it },
                            modifier = Modifier.testTag("mqtt_autoreconnect_switch"),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = keepAliveText,
                            onValueChange = { keepAliveText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Keep-alive (s)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = saveIntervalText,
                            onValueChange = { saveIntervalText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Intervalo salvar (s)") },
                            supportingText = { Text("0 = salvar tudo") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onSaveAndConnect(buildEditedSettings()) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mqtt_save_connect_button"),
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.save_and_connect), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isConnected) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("mqtt_disconnect_button"),
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onSaveSettings(buildEditedSettings()) },
                                modifier = Modifier.testTag("mqtt_save_only_button"),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Exact 7 Topics List Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Topic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Tópicos assinados (MR60BHA1)", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MqttTopics.ALL.forEachIndexed { idx, topic ->
                        val st = liveSnapshot.topicStatuses[topic]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if ((st?.messageCount ?: 0L) > 0L) vitals.presence else vitals.gridLine),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = topic,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${st?.messageCount ?: 0} msgs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (idx < MqttTopics.ALL.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            )
                        }
                    }
                }
            }
        }

        // Vital Limits & Alarm Card
        item {
            val editedAlerts = buildEditedAlertSettings()
            val invalidHr = editedAlerts.hrMin >= editedAlerts.hrMax
            val invalidBr = editedAlerts.brMin >= editedAlerts.brMax

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text("Limites e alarmes", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Batimentos e respiração fora do intervalo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = alertEnabled,
                            onCheckedChange = { alertEnabled = it },
                            modifier = Modifier.testTag("alerts_enabled_switch"),
                        )
                    }

                    Text(
                        text = "Batimentos (bpm)",
                        style = MaterialTheme.typography.titleSmall,
                        color = vitals.heart,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = hrMinText,
                            onValueChange = { hrMinText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                            label = { Text("Mínimo") },
                            singleLine = true,
                            isError = invalidHr,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("alert_hr_min_input"),
                        )
                        OutlinedTextField(
                            value = hrMaxText,
                            onValueChange = { hrMaxText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                            label = { Text("Máximo") },
                            singleLine = true,
                            isError = invalidHr,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("alert_hr_max_input"),
                        )
                    }

                    Text(
                        text = "Respiração (rpm)",
                        style = MaterialTheme.typography.titleSmall,
                        color = vitals.breath,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = brMinText,
                            onValueChange = { brMinText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                            label = { Text("Mínimo") },
                            singleLine = true,
                            isError = invalidBr,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("alert_br_min_input"),
                        )
                        OutlinedTextField(
                            value = brMaxText,
                            onValueChange = { brMaxText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                            label = { Text("Máximo") },
                            singleLine = true,
                            isError = invalidBr,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("alert_br_max_input"),
                        )
                    }

                    if (invalidHr || invalidBr) {
                        Text(
                            text = "O valor mínimo deve ser menor que o máximo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    OutlinedTextField(
                        value = consecutiveText,
                        onValueChange = { consecutiveText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Leituras seguidas fora do intervalo (X)") },
                        supportingText = { Text("Ignora leituras zeradas quando não há alvo") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alert_consecutive_input"),
                    )

                    Text("Ação ao disparar", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AlertAction.entries.forEachIndexed { idx, action ->
                            SegmentedButton(
                                selected = alertAction == action,
                                onClick = { alertAction = action },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = AlertAction.entries.size),
                                modifier = Modifier.testTag("alert_action_${action.key}_btn"),
                            ) {
                                Text(
                                    text = action.labelPt,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onSaveAlertSettings(editedAlerts) },
                            enabled = !invalidHr && !invalidBr,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_alerts_button"),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salvar alertas", maxLines = 1)
                        }
                        if (activeAlert != null) {
                            OutlinedButton(
                                onClick = onDismissAlert,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("stop_alert_button"),
                            ) {
                                Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Silenciar", maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onTriggerTestAlert(editedAlerts) },
                                enabled = !invalidHr && !invalidBr,
                                modifier = Modifier.testTag("test_alert_button"),
                            ) {
                                Text("Testar", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Background Monitoring Card (Foreground Service, WakeLock, Battery Optimization)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text("Segundo plano e bateria", style = MaterialTheme.typography.titleMedium)
                    }
                    BackgroundStatusRow(
                        label = "Foreground Service",
                        detail = if (isServiceRunning) "Em execução" else if (backgroundStatus.hasForegroundServicePermission) "Pronto" else "Pendente",
                        ok = isServiceRunning || backgroundStatus.hasForegroundServicePermission,
                    )
                    BackgroundStatusRow(
                        label = "WakeLock (CPU ativa)",
                        detail = if (isServiceRunning) "Ativo" else if (backgroundStatus.hasWakeLockPermission) "Liberado" else "Pendente",
                        ok = backgroundStatus.hasWakeLockPermission,
                    )
                    BackgroundStatusRow(
                        label = "Otimização de bateria",
                        detail = if (backgroundStatus.isIgnoringBatteryOptimizations) "Desativada" else "Ativa",
                        ok = backgroundStatus.isIgnoringBatteryOptimizations,
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        BackgroundStatusRow(
                            label = "Notificações",
                            detail = if (backgroundStatus.hasNotificationPermission) "Permitida" else "Pendente",
                            ok = backgroundStatus.hasNotificationPermission,
                        )
                    }
                    val needsNotificationAction = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !backgroundStatus.hasNotificationPermission
                    if (!backgroundStatus.isIgnoringBatteryOptimizations || needsNotificationAction) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!backgroundStatus.isIgnoringBatteryOptimizations) {
                                Button(
                                    onClick = onRequestBatteryExemption,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_disable_battery_opt_button"),
                                ) {
                                    Text("Desativar otimização", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (needsNotificationAction) {
                                OutlinedButton(
                                    onClick = onRequestNotificationPermission,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_notifications_button"),
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Notificações", maxLines = 1)
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onToggleForegroundService,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_toggle_fgs_button"),
                    ) {
                        Text(
                            text = if (isServiceRunning) "Parar serviço em segundo plano" else "Iniciar serviço em segundo plano",
                        )
                    }
                }
            }
        }

        // Theme & Storage Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Aparência", style = MaterialTheme.typography.titleMedium)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemePreference.entries.forEachIndexed { idx, pref ->
                            SegmentedButton(
                                selected = settings.themePreference == pref,
                                onClick = { onUpdateTheme(pref) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemePreference.entries.size),
                                modifier = Modifier.testTag("theme_${pref.key}_btn"),
                            ) {
                                Text(pref.labelPt)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Armazenamento local", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = retentionDaysText,
                            onValueChange = { retentionDaysText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Retenção (dias)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$totalSavedReadings registros",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Salvos por dia do ano",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        enabled = totalSavedReadings > 0,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_all_data_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.clear_all))
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundStatusRow(
    label: String,
    detail: String,
    ok: Boolean,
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
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelMedium,
            color = if (ok) vitals.presence else vitals.warning,
        )
    }
}

private fun formatLimitInput(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString()
    else value.toString()
