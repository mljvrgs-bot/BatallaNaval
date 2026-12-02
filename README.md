# Naval Protocol — Batalla Naval Táctica Roguelike (Android)

Aplicación móvil nativa para Android desarrollada en **Kotlin** y **Jetpack Compose**, estructurada bajo **Clean Architecture + MVVM** y respaldada por **Firebase Authentication** y **Firebase Realtime Database**.

El juego combina las reglas tácticas clásicas de Batalla Naval en cuadrícula de $10 \times 10$ con mecánicas progresivas tipo *roguelike* (como **Nueva Vida** y selección de habilidades especiales compartidas), permitiendo partidas locales contra inteligencia artificial (`CpuOpponent`) y duelos multijugador en tiempo real entre dos dispositivos móviles con privacidad estricta de flotas.

---

## Tabla de Contenidos

1. [Arquitectura y Stack Tecnológico](#1-arquitectura-y-stack-tecnológico)
2. [Estructura Completa del Código](#2-estructura-completa-del-código)
3. [Reglas del Motor Naval y Mecánicas](#3-reglas-del-motor-naval-y-mecánicas)
4. [Protocolo Multijugador Online y Concurrencia](#4-protocolo-multijugador-online-y-concurrencia)
5. [Esquema de Base de Datos y Reglas de Seguridad (Firebase)](#5-esquema-de-base-de-datos-y-reglas-de-seguridad-firebase)
6. [Módulos Sociales, Perfil, Rankings y Desafíos](#6-módulos-sociales-perfil-rankings-y-desafíos)
7. [Internacionalización y Persistencia Local](#7-internacionalización-y-persistencia-local)
8. [Pruebas Unitarias](#8-pruebas-unitarias)
9. [Requisitos, Configuración y Generación de APK](#9-requisitos-configuración-y-generación-de-apk)

---

## 1. Arquitectura y Stack Tecnológico

El proyecto separa la lógica de dominio pura de la capa de presentación reactiva y de los servicios remotos de Firebase:

| Capa | Responsabilidad | Tecnologías / Clases Clave |
| :--- | :--- | :--- |
| **Presentación (`ui`)** | Renderizado declarativo, navegación entre pantallas y observación de estados inmutables. | Jetpack Compose, Material 3, Navigation Compose (`NavGraph`, `Routes`). |
| **Estado (`viewmodel`)** | Orquestación de casos de uso, manejo de corrutinas y exposición de estado reactivo. | `ViewModel`, `StateFlow`, `viewModelScope` (`AuthViewModel`, `LobbyViewModel`, `ShipPlacementViewModel`, `BattleViewModel`, `SocialViewModel`, `SettingsViewModel`). |
| **Dominio (`domain`)** | Reglas deterministas de combate, validación de tableros, IA local y modelos de negocio sin dependencias de Android/Firebase. | `NavalEngine`, `CpuOpponent`, `Board`, `Ship`, `Coordinate`, `UserProfile`, `DailyChallenge`. |
| **Datos (`data`)** | Comunicación en tiempo real con Firebase, serialización de tableros y almacenamiento local de preferencias. | Firebase Auth, Firebase Realtime Database (`FirebaseGameSyncService`, `FirebaseLobbyService`, `FirebaseSocialService`, `FirebaseAuthService`), Jetpack DataStore. |

---

## 2. Estructura Completa del Código

```text
app/src/
├── main/
│   ├── java/com/caos/batallanaval/
│   │   ├── MainActivity.kt                         # Punto de entrada, configuración de tema y NavHost
│   │   ├── data/
│   │   │   ├── local/                              # Persistencia local con Jetpack DataStore (idioma, sonido, alertas)
│   │   │   ├── remote/
│   │   │   │   ├── FirebaseAuthService.kt          # Registro, login, sesión anónima/invitado y logout
│   │   │   │   ├── FirebaseLobbyService.kt         # Creación de salas (código 6 dígitos), unión y estado de sala
│   │   │   │   ├── FirebaseGameSyncService.kt      # Flotas privadas, publicación de acciones y escucha en tiempo real
│   │   │   │   └── FirebaseSocialService.kt        # Perfil, historial, rankings global/diario, desafíos y notificaciones
│   │   │   └── repository/
│   │   │       └── OnlineLobbyRepositoryImpl.kt    # Implementación concreta del repositorio de salas online
│   │   ├── domain/
│   │   │   ├── engine/
│   │   │   │   ├── NavalEngine.kt                  # Cálculo de coordenadas, validación de flota y resolución de ataques
│   │   │   │   └── CpuOpponent.kt                  # Generación aleatoria de flota enemiga y selección de disparos IA
│   │   │   ├── model/
│   │   │   │   ├── DomainModels.kt                 # Board, Cell, CellState, Coordinate, Orientation, Ship, ShipType
│   │   │   │   └── SocialModels.kt                 # UserProfile, MatchRecord, AppNotification, DailyChallenge
│   │   │   └── repository/
│   │   │       └── OnlineLobbyRepository.kt        # Interfaz de contrato para gestión de salas
│   │   ├── ui/
│   │   │   ├── components/
│   │   │   │   ├── BoardView.kt                    # Cuadrícula interactiva 10x10 con ocultamiento de barcos enemigos
│   │   │   │   ├── ShipSelector.kt                 # Selector de los 5 navíos y botón de rotación Horizontal/Vertical
│   │   │   │   ├── PlayerInfoBar.kt                # Barra superior con identificadores de jugadores
│   │   │   │   └── TurnIndicator.kt                # Indicador visual de turno activo
│   │   │   ├── navigation/
│   │   │   │   ├── Routes.kt                       # Constantes de rutas de navegación
│   │   │   │   └── NavGraph.kt                     # Grafo completo con ViewModels compartidos (Auth, Battle, Lobby)
│   │   │   ├── screens/
│   │   │   │   ├── AuthScreens.kt                  # LoginScreen y RegisterScreen con validación de campos
│   │   │   │   ├── HomeScreen.kt                   # Menú principal y accesos rápidos a módulos sociales
│   │   │   │   ├── HowToPlayScreen.kt              # Guía táctico-reglamentaria del juego
│   │   │   │   ├── GameModeScreen.kt               # Selección entre Modo Local (vs CPU) y Modo Online
│   │   │   │   ├── InviteCodeScreen.kt             # Creación de sala con código de 6 dígitos o unión a sala existente
│   │   │   │   ├── ShipPlacementScreen.kt          # Despliegue de los 5 barcos antes de iniciar combate
│   │   │   │   ├── BattleScreen.kt                 # Tablero de ataque rival + tablero propio + abandono de partida
│   │   │   │   ├── NewLifeScreen.kt                # Pantalla de activación de mecánica roguelike Nueva Vida
│   │   │   │   ├── ResultScreen.kt                 # Pantalla de resultado final (Victoria/Derrota)
│   │   │   │   ├── SocialScreens.kt                # ProfileScreen, LeaderboardScreen (Global/Diario/Desafíos) y NotificationsScreen
│   │   │   │   └── SettingsScreen.kt               # Cambio de idioma ES/EN, preferencias y cierre de sesión
│   │   │   └── theme/                              # Paleta oscura naval (DarkBg #090D16, GoldAccent #F59E0B, Cyan #38BDF8)
│   │   └── viewmodel/
│   │       ├── AuthViewModel.kt                    # Estado de autenticación y validación de formularios
│   │       ├── LobbyViewModel.kt                   # Gestión asíncrona de creación/unión de sala y espera de rival
│   │       ├── ShipPlacementViewModel.kt           # Colocación secuencial de navíos y generación de tablero CPU
│   │       ├── BattleViewModel.kt                  # Motor de partida unificado (Local vs CPU y Online en tiempo real)
│   │       └── SettingsViewModel.kt                # Control de configuración e idioma de la aplicación
│   └── res/
│       ├── values/strings.xml                      # Recursos de texto en Español (idioma base)
│       └── values-en/strings.xml                   # Traducción completa al Inglés
└── test/java/com/caos/batallanaval/
    └── NavalProtocolUnitTest.kt                    # Suite de pruebas unitarias JUnit4 (motor, perfil y desafíos)
```

---

## 3. Reglas del Motor Naval y Mecánicas

### Composición de la Flota
Cada jugador despliega **5 embarcaciones** en un tablero de $10 \times 10$ (`Board.size = 10`) antes de iniciar el combate:
1. **Portaviones (`CARRIER`)** — 5 casillas
2. **Acorazado (`BATTLESHIP`)** — 4 casillas
3. **Crucero (`CRUISER`)** — 3 casillas
4. **Submarino (`SUBMARINE`)** — 3 casillas
5. **Destructor (`DESTROYER`)** — 2 casillas

### Validación y Resolución (`NavalEngine`)
- **Posicionamiento (`validateShipPlacement`):** Verifica que todas las coordenadas calculadas según orientación (`HORIZONTAL` o `VERTICAL`) permanezcan dentro del rango $[0, 9]$ y que ninguna interseque celdas ocupadas por navíos previamente colocados.
- **Disparos (`processAttack`):**
    - Rechaza coordenadas fuera de límites o celdas previamente atacadas (`WATER`, `HIT`, `SUNK_SHIP`) devolviendo `AttackResult.Invalid`.
    - Si no hay barco en la celda, actualiza a `CellState.WATER` (`AttackResult.Water`).
    - Si impacta un barco, registra la coordenada en `ship.hits`. Cuando `ship.hits.size == ship.type.size`, todas las posiciones del navío pasan a `CellState.SUNK_SHIP` (`AttackResult.Sunk`).
- **Mecánica Nueva Vida:** Si toda la flota del jugador es hundida y `_hasNewLifeAvailable` sigue activo, se dispara `triggerNewLifeEvent` navegando a `NewLifeScreen` para permitir recuperar la última embarcación destruida antes de declarar la derrota definitiva.
- **Cálculo de Puntaje (`calculateMatchScore`):**
  $$\text{Puntaje} = (\text{Impactos acertados} \times 50) + (\text{Barcos supervivientes} \times 100) + \text{Bono Victoria } (500)$$

---

## 4. Protocolo Multijugador Online y Concurrencia

El flujo multijugador utiliza `BattleViewModel` conectado a `FirebaseLobbyService` y `FirebaseGameSyncService`:

1. **Emparejamiento (`InviteCodeScreen` + `LobbyViewModel`):**
    - El anfitrión genera una sala en `/rooms/{roomCode}` con un código numérico aleatorio de 6 dígitos en estado `WAITING`.
    - El invitado ingresa el código; al unirse, `guestId` se registra y el estado de la sala transiciona a `PLACEMENT`.
2. **Despliegue Confidencial (`submitPrivateBoard`):**
    - Al confirmar su flota, cada jugador serializa sus barcos en `/rooms/{roomCode}/privateBoards/{uid}` y activa su bandera (`hostReady` / `guestReady`).
    - Cuando ambos jugadores están listos, la sala cambia automáticamente a estado `BATTLE` y el turno inicial pertenece al anfitrión (`hostId`).
3. **Intercambio de Eventos con Control de Revisión (`RemoteActionEvent`):**
    - Cada evento lleva un número de secuencia incremental (`revision`) para descartar duplicados o eventos desordenados:
        - `ATTACK`: El atacante publica `(row, col)` y cede el turno (`nextTurnPlayerId`).
        - `ATTACK_RESULT`: El defensor evalúa el impacto localmente contra su propia flota privada usando `NavalEngine.processAttack(...)` y responde con `WATER`, `HIT` o `SUNK`. De este modo, **ningún cliente necesita descargar las coordenadas secretas del oponente**.
        - `SURRENDER`: Si un jugador abandona la partida (`surrenderMatch`), se publica `SURRENDER`, la sala pasa a `FINISHED` y se otorga la victoria al rival.

---

## 5. Esquema de Base de Datos y Reglas de Seguridad (Firebase)

### Estructura JSON en Realtime Database

```json
{
  "users": {
    "$uid": {
      "uid": "string",
      "captainName": "string",
      "email": "string",
      "gamesPlayed": 0,
      "wins": 0,
      "losses": 0,
      "bestScore": 0,
      "dailyScore": 0
    }
  },
  "match_history": {
    "$uid": {
      "$matchId": { "runNumber": 1, "won": true, "score": 850, "timestamp": 1733097600000 }
    }
  },
  "daily_leaderboards": {
    "2026-12-01": {
      "$uid": { "captainName": "string", "dailyScore": 1200 }
    }
  },
  "daily_challenges": {
    "2026-12-01": {
      "$uid": {
        "play_2": { "currentProgress": 2, "targetProgress": 2, "rewardPoints": 150, "isClaimed": false }
      }
    }
  },
  "notifications": {
    "$uid": {
      "$notificationId": { "title": "string", "message": "string", "isRead": false, "timestamp": 1733097600000 }
    }
  },
  "rooms": {
    "$roomCode": {
      "roomCode": "482910",
      "hostId": "uid_host",
      "guestId": "uid_guest",
      "status": "BATTLE",
      "currentTurnPlayerId": "uid_host",
      "hostReady": true,
      "guestReady": true,
      "privateBoards": {
        "$uid": "{\"size\":10,\"ships\":[...]}"
      },
      "actions": {
        "$actionId": { "revision": 1, "senderId": "uid_host", "actionType": "ATTACK", "row": 3, "col": 4 }
      }
    }
  }
}
```

### Reglas de Seguridad Recomendadas (`database.rules.json`)

```json
{
  "rules": {
    "users": {
      ".read": "auth != null",
      "$uid": {
        ".write": "auth != null && auth.uid == $uid"
      }
    },
    "match_history": {
      "$uid": {
        ".read": "auth != null && auth.uid == $uid",
        ".write": "auth != null && auth.uid == $uid"
      }
    },
    "daily_leaderboards": {
      ".read": "auth != null",
      "$date": {
        "$uid": {
          ".write": "auth != null && auth.uid == $uid"
        }
      }
    },
    "daily_challenges": {
      "$date": {
        "$uid": {
          ".read": "auth != null && auth.uid == $uid",
          ".write": "auth != null && auth.uid == $uid"
        }
      }
    },
    "notifications": {
      "$uid": {
        ".read": "auth != null && auth.uid == $uid",
        ".write": "auth != null"
      }
    },
    "rooms": {
      "$roomCode": {
        ".read": "auth != null",
        ".write": "auth != null",
        "privateBoards": {
          "$uid": {
            ".read": "auth != null && auth.uid == $uid",
            ".write": "auth != null && auth.uid == $uid"
          }
        }
      }
    }
  }
}
```

---

## 6. Módulos Sociales, Perfil, Rankings y Desafíos

- **Perfil del Capitán (`ProfileScreen`):** Visualiza en tiempo real partidas totales, victorias, porcentaje de efectividad (`winRatePercentage`), mejor puntaje histórico y listado de las últimas 10 partidas (`match_history`).
- **Rankings Competitivos (`LeaderboardScreen`):**
    - **Global:** Ordenado descendentemente por `bestScore`.
    - **Diario:** Ordenado descendentemente por `dailyScore` filtrado por fecha `yyyy-MM-dd`.
- **Desafíos Diarios (`DailyChallenge`):** Genera automáticamente 3 retos diarios por jugador (*Patrulla Activa*, *Primera Victoria*, *Estratega Letal*), actualiza el progreso tras cada partida y permite reclamar recompensas en puntos directamente hacia el ranking diario.
- **Notificaciones (`NotificationsScreen`):** Registra alertas de victorias, derrotas y desafíos completados, resaltando elementos no leídos y permitiendo marcarlos como leídos en lote.

---

## 7. Internacionalización y Persistencia Local

- **Soporte Bilingüe:** Recursos localizados en `res/values/strings.xml` (Español) y `res/values-en/strings.xml` (Inglés), seleccionables desde `SettingsScreen`.
- **Preferencias Locales:** Almacenadas de forma asíncrona mediante **Jetpack DataStore** para conservar la selección de idioma, efectos de sonido y preferencias de notificación entre sesiones.

---

## 8. Pruebas Unitarias

La suite `NavalProtocolUnitTest.kt` ubicada en `app/src/test/java/com/caos/batallanaval/` valida mediante **JUnit 4**:
1. **`validacion de posicionamiento impide solapamiento y desbordamiento`:** Comprueba que `NavalEngine` bloquee colisiones entre embarcaciones y coordenadas fuera del tablero $10 \times 10$.
2. **`ataque sobre todas las coordenadas de un barco lo marca como hundido`:** Verifica la transición de estados `Hit` $\rightarrow$ `Sunk` y el cambio de `ship.isSunk` al recibir impactos en todas sus celdas.
3. **`calculo de efectividad en perfil de usuario`:** Valida el cálculo seguro de `winRatePercentage` con 0 partidas (sin división por cero) y con historial activo.
4. **`evaluacion de cumplimiento en desafios diarios`:** Comprueba la propiedad `isCompleted` al alcanzar `targetProgress`.

---

## 9. Requisitos, Configuración y Generación de APK

### Requisitos del Entorno
- **Android Studio** Ladybug / Meerkat o superior.
- **JDK 17** o superior.
- **Android SDK:** `minSdk 24` (Android 7.0) / `targetSdk 35`.
- Proyecto activo en **Firebase Console** con `app/google-services.json` integrado y los proveedores **Correo electrónico/contraseña** y **Anónimo** habilitados en *Authentication*.

### Comandos de Compilación y Pruebas

```bash
# 1. Ejecutar todas las pruebas unitarias
./gradlew testDebugUnitTest

# 2. Compilar el paquete instalable APK
./gradlew assembleDebug
```

El instalador generado se ubica en:
```text
app/build/outputs/apk/debug/app-debug.apk
```