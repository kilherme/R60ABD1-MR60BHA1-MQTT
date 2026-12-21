package com.example.data.mqtt

import com.example.data.model.MqttConnectionState
import com.example.data.model.MqttSettings
import com.example.data.model.MqttTopics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

data class IncomingMqttMessage(
    val topic: String,
    val payload: ByteArray,
    val timestampMs: Long,
)

class MqttClientManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private var mqttClient: MqttClient? = null
    private var currentSettings: MqttSettings? = null
    private var reconnectJob: Job? = null
    private var manuallyDisconnected = false

    private val _connectionState = MutableStateFlow<MqttConnectionState>(MqttConnectionState.Disconnected)
    val connectionState: StateFlow<MqttConnectionState> = _connectionState.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<IncomingMqttMessage>(
        replay = 0,
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val incomingMessages: SharedFlow<IncomingMqttMessage> = _incomingMessages.asSharedFlow()

    fun connect(settings: MqttSettings) {
        if (!settings.isConfigured) {
            _connectionState.value = MqttConnectionState.Error(
                message = "Configure o host e a porta do broker MQTT",
            )
            return
        }
        manuallyDisconnected = false
        currentSettings = settings
        reconnectJob?.cancel()
        scope.launch {
            performConnect(settings)
        }
    }

    fun disconnect() {
        manuallyDisconnected = true
        reconnectJob?.cancel()
        scope.launch {
            mutex.withLock {
                closeClientLocked()
                _connectionState.value = MqttConnectionState.Disconnected
            }
        }
    }

    private suspend fun performConnect(settings: MqttSettings) {
        val uri = settings.serverUri
        mutex.withLock {
            closeClientLocked()
            _connectionState.value = MqttConnectionState.Connecting(uri)
            try {
                val clientId = settings.clientId.ifBlank { "RadarVital-${System.currentTimeMillis() % 100000}" }
                val client = MqttClient(uri, clientId, MemoryPersistence())
                client.setCallback(object : MqttCallbackExtended {
                    override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                        val activeUri = serverURI ?: uri
                        _connectionState.value = MqttConnectionState.Connected(
                            brokerUri = activeUri,
                            connectedAtMs = System.currentTimeMillis(),
                        )
                        subscribeAllTopics(client, settings.qos)
                    }

                    override fun connectionLost(cause: Throwable?) {
                        if (manuallyDisconnected) {
                            _connectionState.value = MqttConnectionState.Disconnected
                        } else if (settings.autoReconnect) {
                            _connectionState.value = MqttConnectionState.Reconnecting(uri, 1)
                            scheduleReconnectIfNeeded(settings)
                        } else {
                            _connectionState.value = MqttConnectionState.Error(
                                message = "Conexão perdida com o broker",
                                detail = cause?.localizedMessage,
                            )
                        }
                    }

                    override fun messageArrived(topic: String?, message: MqttMessage?) {
                        if (topic == null || message == null) return
                        _incomingMessages.tryEmit(
                            IncomingMqttMessage(
                                topic = topic,
                                payload = message.payload,
                                timestampMs = System.currentTimeMillis(),
                            )
                        )
                    }

                    override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
                })

                val options = MqttConnectOptions().apply {
                    isCleanSession = true
                    isAutomaticReconnect = settings.autoReconnect
                    connectionTimeout = 12
                    keepAliveInterval = settings.keepAliveSeconds.coerceIn(10, 300)
                    mqttVersion = MqttConnectOptions.MQTT_VERSION_3_1_1
                    if (settings.username.isNotBlank()) {
                        userName = settings.username.trim()
                        password = settings.password.toCharArray()
                    }
                }

                withContext(Dispatchers.IO) {
                    client.connect(options)
                    subscribeAllTopics(client, settings.qos)
                }

                mqttClient = client
                _connectionState.value = MqttConnectionState.Connected(
                    brokerUri = uri,
                    connectedAtMs = System.currentTimeMillis(),
                )
            } catch (e: Exception) {
                closeClientLocked()
                _connectionState.value = MqttConnectionState.Error(
                    message = mapErrorMessage(e),
                    detail = e.localizedMessage ?: e::class.java.simpleName,
                )
                if (!manuallyDisconnected && settings.autoReconnect) {
                    scheduleReconnectIfNeeded(settings)
                }
            }
        }
    }

    private fun subscribeAllTopics(client: MqttClient, qos: Int) {
        if (!client.isConnected) return
        val topics = MqttTopics.ALL.toTypedArray()
        val qosArray = IntArray(topics.size) { qos.coerceIn(0, 2) }
        try {
            client.subscribe(topics, qosArray)
        } catch (e: MqttException) {
            _connectionState.value = MqttConnectionState.Error(
                message = "Conectado, mas falhou ao assinar os tópicos MR60BHA1",
                detail = e.localizedMessage,
            )
        }
    }

    private fun scheduleReconnectIfNeeded(settings: MqttSettings) {
        if (reconnectJob?.isActive == true || manuallyDisconnected) return
        reconnectJob = scope.launch {
            var attempt = 1
            while (isActive && !manuallyDisconnected) {
                val delayMs = (minOf(attempt * 5, 30) * 1000L)
                _connectionState.value = MqttConnectionState.Reconnecting(settings.serverUri, attempt)
                delay(delayMs)
                if (manuallyDisconnected) break
                val connected = mutex.withLock { mqttClient?.isConnected == true }
                if (connected) break
                performConnect(settings)
                val nowConnected = mutex.withLock { mqttClient?.isConnected == true }
                if (nowConnected) break
                attempt++
            }
        }
    }

    private fun closeClientLocked() {
        val existing = mqttClient
        mqttClient = null
        if (existing != null) {
            runCatching {
                if (existing.isConnected) {
                    existing.disconnectForcibly(500, 500)
                }
            }
            runCatching { existing.close() }
        }
    }

    private fun mapErrorMessage(e: Throwable): String {
        val cause = e.cause ?: e
        return when {
            cause is UnknownHostException -> "Host não encontrado. Verifique o endereço IP ou domínio."
            cause is ConnectException -> "Conexão recusada pelo broker MQTT. Confira a porta e o servidor."
            cause is SocketTimeoutException -> "Tempo esgotado ao conectar ao broker MQTT."
            cause is SSLException -> "Falha TLS/SSL ao conectar. Verifique protocolo e certificado."
            e is MqttException && e.reasonCode == MqttException.REASON_CODE_FAILED_AUTHENTICATION.toInt() ->
                "Usuário ou senha MQTT inválidos."
            e is MqttException && e.reasonCode == MqttException.REASON_CODE_NOT_AUTHORIZED.toInt() ->
                "Acesso não autorizado pelo broker MQTT."
            else -> "Não foi possível conectar ao broker MQTT."
        }
    }
}
