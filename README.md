# RadarVital

Aplicativo Android desenvolvido em **Kotlin** e **Jetpack Compose (Material 3)** para monitoramento em tempo real e análise histórica do sensor radar mmWave **MR60BHA1** via **MQTT**.

As leituras recebidas do broker são salvas localmente no dispositivo (Room), organizadas por **dia do ano** e exibidas em gráficos interativos de até **12 horas** com seleção flexível de hora de início e fim.

<p align="center">
  <img src="radarvital-ao-vivo.png" alt="Tela Ao Vivo do RadarVital" width="45%">
  <img src="radarvital-graficos.png" alt="Tela de gráficos do RadarVital" width="45%">
</p>

*À esquerda, a tela **Ao Vivo**; à direita, os **Gráficos** por intervalo de horário.*

## Funcionalidades

- **Ao Vivo**
  - Visualização gráfica tipo radar com posição em tempo real (`pos_x`, `pos_y`) e rastro recente do alvo.
  - Status de presença (**Presente** / **Ausente**).
  - Cards com mini gráficos (*sparklines*) para **Batimentos**, **Respiração**, **Distância do Sensor** e **Movimentação**.
  - Monitor individual dos 7 tópicos MQTT assinados com última leitura recebida.

- **Gráficos (até 12h)**
  - Navegação por **dia do ano** (`Dia X de 365/366`), setas de dia anterior/próximo, chips rápidos dos dias com dados e seletor de calendário.
  - Escolha livre da hora de **Início** e **Fim** (botões `+`/`-`, menu de horas ou controle deslizante de `00h` a `24h`).
  - Atalhos rápidos para janelas de **1h, 2h, 4h, 8h e 12h** (limite máximo de 12h por visualização).
  - Gráficos interativos em Canvas com leitura por toque/arraste (*crosshair*):
    - **Presença** (linha do tempo com status **Presente** / **Ausente**)
    - **Batimentos** (`bpm`, faixa de referência 60–100)
    - **Respiração** (`rpm`, faixa de referência 12–20)
    - **Movimentação** (gráfico de barras de intensidade)
    - **Distância do Sensor** (`m`)
    - **Posição X/Y** (mapa de dispersão no radar)
  - Exportação diária em **CSV** via menu de compartilhamento do Android.

- **Histórico**
  - Resumo por **dia do ano** com médias diárias e atalhos para blocos de 12h (`00h–12h` e `12h–24h`).
  - Aba **Log MQTT** com payloads brutos recebidos e filtro por tópico.
  - Exclusão individual por dia ou limpeza completa do histórico local.

- **MQTT e Configurações**
  - Suporte aos protocolos **TCP** (`1883`), **TLS/SSL** (`8883`), **WebSocket** (`8083`) e **WSS** (`8084`).
  - Configuração de host/IP, porta, Client ID, usuário/senha, QoS (`0`, `1` ou `2`), *keep-alive* e reconexão automática.
  - Controle de intervalo mínimo de gravação (`0s` = salvar todas as mensagens) e retenção local em dias.
  - Tema **Escuro**, **Claro** ou **Sistema**.

## Tópicos MQTT assinados

| Tópico | Métrica | Unidade / Formato |
| --- | --- | --- |
| `MR60BHA1/batimentos` | Batimentos | `bpm` (numérico ou JSON) |
| `MR60BHA1/respiracao` | Respiração | `rpm` (numérico ou JSON) |
| `MR60BHA1/distancia` | Distância do Sensor | `m` (numérico ou JSON) |
| `MR60BHA1/movimento` | Movimentação | numérico ou texto (`parado`, `leve`, `ativo`, etc.) |
| `MR60BHA1/pos_x` | Posição X | `m` (numérico ou JSON) |
| `MR60BHA1/pos_y` | Posição Y | `m` (numérico ou JSON) |
| `MR60BHA1/presenca` | Presença | `1`/`0`, `true`/`false`, `on`/`off`, `presente`/`ausente` |

> O parser também aceita vírgula como separador decimal e objetos JSON simples contendo as chaves comuns de cada métrica (`value`, `state`, nome do tópico, etc.).

## Tecnologias utilizadas

- **Linguagem:** Kotlin
- **UI:** Jetpack Compose, Material Design 3, layout adaptativo (`NavigationBar` / `NavigationRail`)
- **Arquitetura:** MVVM com `ViewModel`, `StateFlow` e `Repository`
- **MQTT:** [Eclipse Paho MQTTv3](https://eclipse.dev/paho/) (`1.2.5`)
- **Banco local:** Room (`KSP`) para séries temporais indexadas por ano, dia do ano e horário
- **Preferências:** Jetpack DataStore Preferences
- **Tipografia:** Space Grotesk, Plus Jakarta Sans e JetBrains Mono (empacotadas em `res/font/`)

## Requisitos e compilação

- **Android:** 7.0+ (`minSdk 24`)
- **JDK:** 11 ou superior
- **IDE:** Android Studio (compatível com AGP 9.1.1 / Gradle)

Para gerar o APK de debug pela linha de comando:

```bash
./gradlew assembleDebug
```

O APK será gerado em `app/build/outputs/apk/debug/`.

## Estrutura principal

```text
app/src/main/java/com/example/
├── MainActivity.kt
├── RadarVitalApp.kt
├── data/
│   ├── local/        # Room (Entity, DAO, Database) e DataStore
│   ├── model/        # Tópicos MR60BHA1, DayOfYearKey e estados de UI
│   ├── mqtt/         # MqttClientManager (Paho) e PayloadParser
│   └── repository/   # TelemetryRepository (estado ao vivo, persistência e CSV)
└── ui/
    ├── components/   # RadarCanvas, gráficos interativos e cards reutilizáveis
    ├── screens/      # LiveScreen, ChartsScreen, HistoryScreen e SettingsScreen
    ├── state/        # MainViewModel
    ├── theme/        # Paleta escura/clara, tipografia e formas
    └── RadarVitalRoot.kt
```

## Permissões

O app declara no `AndroidManifest.xml` apenas as permissões necessárias para manter a coleta MQTT ativa e contínua:

- `android.permission.INTERNET` e `android.permission.ACCESS_NETWORK_STATE` — conexão com o broker MQTT.
- `android.permission.FOREGROUND_SERVICE` e `android.permission.FOREGROUND_SERVICE_DATA_SYNC` — serviço em primeiro plano (`MqttMonitorService`) com notificação contínua.
- `android.permission.WAKE_LOCK` — mantém a CPU ativa (*Partial WakeLock*) durante o monitoramento em segundo plano.
- `android.permission.POST_NOTIFICATIONS` — exibe o status do serviço no Android 13+.
- `android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` — permite solicitar a desativação da otimização de bateria com alerta ao abrir o app.

Nenhuma permissão de armazenamento amplo é solicitada; a exportação CSV utiliza o compartilhamento nativo (`ACTION_SEND`).
