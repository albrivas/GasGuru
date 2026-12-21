# Analytics — GasGuru

## Overview

GasGuru usa **Mixpanel** para analíticas de producto. El sistema sigue el patrón NowInAndroid:
- `AnalyticsHelper` interface inyectable via **Koin** en ViewModels y clases non-composable
- `LocalAnalyticsHelper` CompositionLocal para acceso desde Composables
- `NoOpAnalyticsHelper` para tests y previews (sin side effects)

La app **no tiene login**, por lo que no se usa People Analytics ni `identify()`. La identificación
es anónima por dispositivo (`distinctId` auto-generado por el SDK de Mixpanel).

---

## Arquitectura KMP

El módulo `core:analytics` es **KMP-native** (migrado en Phase 4a). La interfaz y el modelo viven en `commonMain`; las implementaciones Mixpanel son plataforma-específicas:

```
                  commonMain
              ┌───────────────────┐
              │ AnalyticsHelper   │  ← interfaz
              │ AnalyticsEvent    │  ← modelo
              │ NoOpAnalyticsHelper│
              └────────┬──────────┘
           ┌───────────┴────────────┐
      androidMain               iosMain
   ┌──────────────┐         ┌────────────────────┐
   │ MixpanelAH   │         │ MixpanelAHIos       │
   │ (Android SDK)│         │ (iOS SDK via pod)   │
   │ LogcatAH     │         │ AnalyticsModuleIos  │
   │ LocalAH      │         └────────────────────┘
   │ AnalyticsModule│       pod: Mixpanel-swift ~> 4.2
   └──────────────┘
```

## Estructura del módulo `core:analytics`

```
core/analytics/
├── build.gradle.kts                 — gasguru.kmp.library + cocoapods
├── proguard-rules.pro
└── src/
    ├── commonMain/kotlin/com/gasguru/core/analytics/
    │   ├── AnalyticsEvent.kt        — data class + Types, Categories y ParamKeys
    │   ├── AnalyticsHelper.kt       — interface: logEvent + updateSuperProperties
    │   └── NoOpAnalyticsHelper.kt   — implementación vacía para tests y previews
    ├── androidMain/kotlin/com/gasguru/core/analytics/
    │   ├── LogcatAnalyticsHelper.kt — debug (android.util.Log)
    │   ├── MixpanelAnalyticsHelper.kt — producción (Mixpanel Android SDK)
    │   ├── LocalAnalyticsHelper.kt  — staticCompositionLocalOf<AnalyticsHelper>
    │   └── di/AnalyticsModule.kt    — Koin Android: DEBUG→Logcat, PROD→Mixpanel
    ├── iosMain/kotlin/com/gasguru/core/analytics/
    │   ├── MixpanelAnalyticsHelperIos.kt — producción (Mixpanel iOS SDK via CocoaPods)
    │   └── di/AnalyticsModuleIos.kt — Koin: single<AnalyticsHelper>
    ├── commonTest/kotlin/com/gasguru/core/analytics/
    │   └── AnalyticsEventCategoriesTest.kt — kotlin.test
    └── test/kotlin/com/gasguru/core/analytics/
        ├── AnalyticsEventCategoriesTest.kt
        ├── LogcatAnalyticsHelperTest.kt
        └── MixpanelAnalyticsHelperTest.kt
```

### Clases principales

#### `AnalyticsHelper` — Interface

```kotlin
interface AnalyticsHelper {
    fun logEvent(event: AnalyticsEvent)
    fun updateSuperProperties(properties: Map<String, Any>)
}
```

#### `AnalyticsEvent` — Modelo de evento

```kotlin
data class AnalyticsEvent(
    val type: String,
    val extras: List<Param> = emptyList(),
) {
    data class Param(val key: String, val value: String)

    val category: String
        get() = Categories.fromType(type)

    object Types { /* constantes de nombre de evento */ }
    object Categories { /* categorías y fromType() */ }
    object ParamKeys { /* constantes de clave de parámetro */ }
}
```

La propiedad `category` se deriva automáticamente del `type` mediante `Categories.fromType()`.
No es necesario especificarla al crear el evento.

#### `MixpanelAnalyticsHelper` — Producción

Inyecta la instancia de `MixpanelAPI` via Koin. No registra super properties estáticas —
Mixpanel recoge `$os` (Android/iOS) y `$app_version_string` **automáticamente** en ambas
plataformas, por lo que las propiedades custom `platform`/`app_version` son redundantes y
se eliminaron (ver nota en la sección Super Properties).

```kotlin
class MixpanelAnalyticsHelper(
    private val mixpanel: MixpanelAPI,
) : AnalyticsHelper {

    override fun logEvent(event: AnalyticsEvent) {
        val properties = JSONObject()
        properties.put(ParamKeys.CATEGORY, event.category)
        event.extras.forEach { param -> properties.put(param.key, param.value) }
        mixpanel.track(event.type, properties)
    }

    override fun updateSuperProperties(properties: Map<String, Any>) {
        val jsonProperties = JSONObject()
        properties.forEach { (key, value) -> jsonProperties.put(key, value) }
        mixpanel.registerSuperProperties(jsonProperties)
    }
}
```

#### `AnalyticsModule` — Koin

```kotlin
val analyticsModule = module {
    single<MixpanelAPI> {
        MixpanelAPI.getInstance(androidContext(), null, true)
    }
    single<AnalyticsHelper> {
        if (BuildConfig.DEBUG) LogcatAnalyticsHelper()
        else MixpanelAnalyticsHelper(mixpanel = get())
    }
}
```

#### `LocalAnalyticsHelper` — CompositionLocal

```kotlin
val LocalAnalyticsHelper = staticCompositionLocalOf<AnalyticsHelper> { NoOpAnalyticsHelper() }
```

Provisto en `MainActivity` mediante `CompositionLocalProvider(LocalAnalyticsHelper provides analyticsHelper)`.

#### `LogcatAnalyticsHelper` — Debug

Implementación activa únicamente en builds de debug (`BuildConfig.DEBUG = true`).
Escribe cada evento en Logcat con tag `Analytics`, la categoría, el nombre del evento
y sus parámetros como pares `key=value`. El método `updateSuperProperties` escribe
las propiedades con tag `⚙ [super_properties]`:

```
D/Analytics: ▶ [vehicle] vehicle_created | vehicle_type=CAR, fuel_type=GASOLINE_95
D/Analytics: ▶ [session] app_opened | source=direct
D/Analytics: ⚙ [super_properties] primary_fuel_type=GASOLINE_95, vehicle_count=1
```

### Flujo de dependencias

```
app                → core:analytics  (MainActivity, StationSyncWorker)
composeApp         → core:analytics  (SessionAnalyticsExt, WorkerAnalyticsExt, IosBridgeImpl)
feature:*          → core:analytics  (todos los ViewModels)
feature:widget     → core:analytics  (WidgetStationClickCallback)
auto:common        → core:analytics  (GasGuruSession, MapAutomotiveScreen, NearbyStationsScreen, FavoriteStationsScreen, FavoriteSortCriteriaScreen)
core:data          → core:analytics  (PriceAlertRepositoryImpl, OfflineFuelStationRepository)
core:notifications → core:analytics  (PushNotificationService)
core:components    → core:analytics  (GasGuruSearchBarViewModel)
```

`core:supabase` **no** depende de `core:analytics`: devuelve `NetworkError` y es `core:data` quien decide si el fallo se trackea.

---

## Super Properties

Las super properties se adjuntan automáticamente a **todos** los eventos vía
`mixpanel.registerSuperProperties()`, sin intervención del caller.

| Propiedad | Tipo | Valor |
|-----------|------|-------|
| `primary_fuel_type` | `String` | Combustible del vehículo principal (`""` si no hay vehículos) |
| `vehicle_count` | `Int` | Número de vehículos |
| `favorite_count` | `Int` | Número de gasolineras favoritas |
| `price_alert_count` | `Int` | Número de alertas de precio activas (excluye las pendientes de borrar) |

Las registra `SuperPropertiesSyncManager` (`core:data`, commonMain), que se arranca al iniciar la app en ambas
plataformas (`GasGuruApplication.initSyncManager()` en Android, `initKoin()` en iOS). Observa `UserDataRepository.userData`,
`FavoriteStationDao.getFavoriteStationIds()` y `PriceAlertDao.getAllPriceAlerts()` y vuelve a llamar a
`updateSuperProperties` solo cuando cambia alguno de los cuatro valores (`distinctUntilChanged`).
Las claves están en `SuperPropertyKeys` (`core:analytics`).

> Cada evento lleva el valor vigente **en el momento de enviarse**: sirve para segmentar
> (p. ej. retención de usuarios con favoritos frente a sin favoritos), no como histórico.

> **Nota — `$os` y `$app_version_string` (automáticas):** Los SDKs de Mixpanel para Android
> e iOS adjuntan automáticamente `$os` (`"Android"` / `"iOS"`) y `$app_version_string` a todos
> los eventos. Las propiedades custom `platform` y `app_version` que existían previamente en
> `MixpanelAnalyticsHelper` (Android) se eliminaron por ser redundantes y porque en iOS nunca
> se habían registrado, rompiendo la paridad. Para segmentar por plataforma en el dashboard de
> Mixpanel usa el filtro `$os`.

En iOS, `MixpanelAnalyticsHelper.swift` solo conserva valores `MixpanelType`: `String` y números (`Int`/`Boolean` llegan como `NSNumber`).
Cualquier otro tipo se descarta sin aviso.

---

## Sistema de categorías

Cada evento se enriquece automáticamente con una propiedad `category` en Mixpanel.
Esto permite filtrar, segmentar y construir funnels por área funcional sin configuración adicional.

| Categoría | Constante | Qué mide |
|-----------|-----------|----------|
| `session` | `Categories.SESSION` | Aperturas de la app y retención |
| `onboarding` | `Categories.ONBOARDING` | Funnel de activación primera vez |
| `vehicle` | `Categories.VEHICLE` | Configuración y gestión de vehículos |
| `map` | `Categories.MAP` | Interacciones con el mapa principal |
| `station_detail` | `Categories.STATION_DETAIL` | Detalle de gasolinera: favoritos, alertas, compartir |
| `search` | `Categories.SEARCH` | Búsqueda de ubicaciones |
| `route_planner` | `Categories.ROUTE_PLANNER` | Planificador de rutas |
| `sync` | `Categories.SYNC` | Workers y sincronización de alertas en background (solo errores) |
| `api` | `Categories.API` | Llamadas a la API de gasolineras (solo errores) |
| `push` | `Categories.PUSH` | Notificaciones push |
| `widget` | `Categories.WIDGET` | Widget de pantalla de inicio |
| `auto` | `Categories.AUTO` | Android Auto |

La categoría se deriva automáticamente en `Categories.fromType(type)`. Al añadir un nuevo
evento hay que registrarlo en ese `when` para evitar que caiga en `unknown`.

---

## Catálogo de eventos por categoría

---

### session

**Dónde se instrumenta:** `MainActivity` (Android), `IosBridge.trackAppOpened` desde `iOSApp.swift` (iOS)

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| App abierta | `APP_OPENED` | `source: String` (direct / notification / widget) |

> En Android, `MainActivity` distingue push y widget por los extras del intent: ambos llevan `station_id` y el widget añade `open_source=widget`.

---

### onboarding

**Dónde se instrumenta:** `NewOnboardingViewModel`, `OnboardingViewModel`, `CapacityTankViewModel`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Onboarding iniciado | `ONBOARDING_STARTED` | — |
| Página visualizada | `ONBOARDING_PAGE_VIEWED` | `page_number: Int` |
| Onboarding saltado | `ONBOARDING_SKIPPED` | `page_number: Int` (página en la que se abandona) |
| Onboarding completado | `ONBOARDING_COMPLETED` | — |

---

### vehicle

**Dónde se instrumenta:** `AddVehicleViewModel`, `ProfileViewModel`, `DetailStationViewModel`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Vehículo creado | `VEHICLE_CREATED` | `vehicle_type`, `fuel_type`, `capacity_litres`, `is_principal` |
| Vehículo editado | `VEHICLE_EDITED` | `vehicle_type`, `fuel_type` |
| Vehículo eliminado | `VEHICLE_DELETED` | `was_principal: Boolean`, `vehicles_remaining: Int` |
| Vehículo cambiado desde el detalle de estación | `VEHICLE_SWITCHED` | `vehicle_type: String` |

---

### map

**Dónde se instrumenta:** `StationMapViewModel`, `StationMapScreen`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Gasolinera seleccionada | `STATION_SELECTED` | `station_brand: String`, `selection_source: String` (map/search/favorites) |
| Filtro de marca cambiado | `FILTER_BRAND_CHANGED` | `brand_count: Int`, `brand_names: String` (comma-separated) |
| Filtro de distancia cambiado | `FILTER_NEARBY_CHANGED` | `nearby_km: String` |
| Filtro de horario cambiado | `FILTER_SCHEDULE_CHANGED` | `schedule: String` |
| Tab cambiado (Precio/Distancia) | `MAP_TAB_CHANGED` | `tab: String` |
| Ruta iniciada | `ROUTE_STARTED` | `station_brand: String`, `avoid_tolls: Boolean` |
| Ruta cancelada | `ROUTE_CANCELLED` | `station_brand: String` |
| Búsqueda en esta zona | `SEARCH_THIS_AREA` | `station_count: Int`, `is_truncated: Boolean` (hay más gasolineras en la zona que el número elegido en el filtro de cercanas) |
| Ubicación elegida en el mapa (pulsado largo) | `MAP_LOCATION_SELECTED` | — |

---

### station_detail

**Dónde se instrumenta:** `DetailStationViewModel`, `DetailStationScreen`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Detalle de gasolinera visto | `STATION_DETAIL_VIEWED` | `station_brand: String`, `is_favorite: Boolean`, `has_price_alert: Boolean`, `source: String` (map / favorites / notification / widget) |
| Gasolinera añadida a favoritos | `STATION_FAVORITED` | `station_brand: String` |
| Gasolinera eliminada de favoritos | `STATION_UNFAVORITED` | `station_brand: String`, `source: String` (detail / list) |
| Gasolinera compartida | `STATION_SHARED` | `station_brand: String` |
| Alerta de precio activada | `PRICE_ALERT_ENABLED` | — (fuel via super property `primary_fuel_type`) |
| Alerta de precio desactivada | `PRICE_ALERT_DISABLED` | — |
| Navegación a la gasolinera abierta | `STATION_NAVIGATION_OPENED` | `station_brand: String`, `maps_app: String` (apple_maps / google_maps / waze / system_chooser) |
| In-app review completada | `IN_APP_REVIEW_COMPLETED` | — |
| In-app review fallida | `IN_APP_REVIEW_FAILED` | `error_message: String`, `error_type: String` |

> `STATION_UNFAVORITED` unifica los eventos antes separados (desde detalle y desde lista). El parámetro
> `source` indica el origen: `"detail"` desde `DetailStationViewModel` y `"list"` desde `FavoriteListStationViewModel`.
>
> El `source` de `STATION_DETAIL_VIEWED` viene de `NavigationDestination.DetailStation.source` (`DetailStationSource`),
> viaja en la ruta y lo lee `DetailStationViewModel` del `SavedStateHandle` (por defecto `map`).
>
> `maps_app`: en iOS se sabe qué app eligió el usuario en el action sheet; en Android se abre el chooser del sistema,
> que no informa de la app elegida, por eso siempre es `system_chooser`.

---

### search

**Dónde se instrumenta:** `GasGuruSearchBarViewModel`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Búsqueda realizada | `SEARCH_PERFORMED` | `query_length: Int`, `result_count: Int` |
| Lugar seleccionado de resultados | `SEARCH_PLACE_SELECTED` | — |

> `SEARCH_PERFORMED` se emite cuando llegan resultados de Places para una consulta válida (las consultas demasiado cortas no se buscan ni se trackean).
> No se envía el texto buscado, solo su longitud.

---

### route_planner

**Dónde se instrumenta:** `RoutePlannerViewModel`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Destino establecido | `ROUTE_PLANNER_DESTINATION_SET` | `is_current_location: Boolean` |
| Destinos intercambiados | `ROUTE_PLANNER_DESTINATIONS_SWAPPED` | — |
| Búsqueda reciente usada | `RECENT_SEARCH_USED` | — |

---

### sync

**Dónde se instrumenta:** `PriceAlertRepositoryImpl`, `StationSyncWorker` (Android), `IosBridgeImpl.refreshStations` (iOS)

Solo se registran eventos de error — los eventos de éxito se eliminaron por ser ruido técnico.
Las `CancellationException` se relanzan antes de trackear: una corrutina cancelada no es un error.

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Sincronización de alertas fallida | `ALERTS_SYNC_FAILED` | `error_message: String`, `error_type: String` |
| Worker reintentando | `STATION_SYNC_WORKER_RETRIED` | `error_message: String`, `error_type: String` |

---

### api

**Dónde se instrumenta:** `OfflineFuelStationRepository.addAllStations` (`core:data`)

Solo se registra el error, y **solo si `NetworkMonitor` indica que hay conexión**: los fallos sin red son
esperables y ocultaban los errores reales del backend.

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Fetch de gasolineras fallido | `API_STATIONS_FETCH_FAILED` | `error_message: String`, `error_type: String` |

---

### push

**Dónde se instrumenta:** `PushNotificationService`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Notificación push pulsada | `PUSH_NOTIFICATION_TAPPED` | `notification_type: String` |

---

### widget

**Dónde se instrumenta:** `WidgetStationClickCallback`, Glance widget `onEnabled()`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Gasolinera pulsada en el widget | `WIDGET_STATION_TAPPED` | — |
| Widget añadido a la pantalla de inicio | `WIDGET_ADDED_TO_HOME` | — |

---

### auto

**Dónde se instrumenta:** `GasGuruSession`, `MapAutomotiveScreen`, `NearbyStationsScreen`, `FavoriteStationsScreen`, `FavoriteSortCriteriaScreen`

| Evento | Tipo | Parámetros |
|--------|------|-----------|
| Sesión de Android Auto iniciada | `AUTO_SESSION_STARTED` | — |
| Pantalla de gasolineras cercanas abierta | `AUTO_NEARBY_STATIONS_OPENED` | — |
| Pantalla de favoritos abierta | `AUTO_FAVORITE_STATIONS_OPENED` | — |
| Navegación a gasolinera iniciada | `AUTO_STATION_NAVIGATION_STARTED` | `station_brand: String` |
| Criterio de orden de favoritos seleccionado | `AUTO_FAVORITE_SORT_SELECTED` | `tab: String` (`PRICE` / `DISTANCE` / `NONE`) |

---

## Resumen de ParamKeys

| Clave | Tipo | Descripción |
|-------|------|-------------|
| `category` | `String` | Categoría del evento (inyectada automáticamente) |
| `source` | `String` | Origen de la acción (`app_opened`: direct/notification/widget; `station_detail_viewed`: map/favorites/notification/widget; `station_unfavorited`: detail/list) |
| `page_number` | `Int` | Número de página en onboarding |
| `fuel_type` | `String` | Tipo de combustible (ej. `GASOLINE_95`) |
| `capacity_litres` | `Int` | Capacidad del depósito en litros |
| `vehicle_type` | `String` | Tipo de vehículo (ej. `CAR`, `MOTORCYCLE`) |
| `is_principal` | `Boolean` | Si el vehículo es el principal |
| `was_principal` | `Boolean` | Si el vehículo eliminado era el principal |
| `vehicles_remaining` | `Int` | Vehículos restantes tras eliminar |
| `station_brand` | `String` | Marca de la gasolinera (ej. `REPSOL`, `CEPSA`) — baja cardinalidad |
| `selection_source` | `String` | Cómo llegó el usuario a la gasolinera (`map` / `search` / `favorites`) |
| `is_favorite` | `Boolean` | Si la gasolinera es favorita |
| `has_price_alert` | `Boolean` | Si la gasolinera tiene alerta de precio activa |
| `brand_count` | `Int` | Número de marcas seleccionadas en filtro |
| `brand_names` | `String` | Marcas seleccionadas separadas por coma (ej. `"REPSOL,CEPSA"`) |
| `nearby_km` | `String` | Distancia en km del filtro de proximidad |
| `schedule` | `String` | Tipo de horario del filtro |
| `tab` | `String` | Tab seleccionado |
| `is_current_location` | `Boolean` | Si el destino es la ubicación actual |
| `avoid_tolls` | `Boolean` | Si el usuario pidió evitar peajes al iniciar la ruta |
| `query_length` | `Int` | Longitud de la consulta de búsqueda |
| `result_count` | `Int` | Número de resultados de búsqueda |
| `station_count` | `Int` | Gasolineras devueltas por «Buscar en esta zona» |
| `is_truncated` | `Boolean` | Si el resultado de «Buscar en esta zona» se recortó al tope de gasolineras |
| `notification_type` | `String` | Tipo de notificación push (ej. `price_alert`) |
| `maps_app` | `String` | App de mapas abierta para navegar (`apple_maps` / `google_maps` / `waze` / `system_chooser`) |
| `error_message` | `String` | Primera línea del mensaje de la excepción, con URLs sustituidas por `<url>` y truncada a 150 caracteres (`toAnalyticsErrorMessage()`) |
| `error_type` | `String` | `simpleName` de la excepción (`toAnalyticsErrorType()`); R8 conserva los nombres de `Throwable` (ver OBFUSCATION.md) |

---

## Cómo usar

### Patrón: extension functions por módulo

Cada módulo define sus propias extension functions sobre `AnalyticsHelper` en un subpackage
`analytics/`. Esto mantiene la construcción de `AnalyticsEvent` centralizada y los call sites
limpios (1 línea).

**Estructura:**
```
feature/detail-station/.../analytics/StationDetailAnalyticsExt.kt
feature/station-map/.../analytics/MapAnalyticsExt.kt
feature/profile/.../analytics/ProfileAnalyticsExt.kt
feature/vehicle/.../analytics/VehicleAnalyticsExt.kt
feature/favorite-list-station/.../analytics/FavoriteListAnalyticsExt.kt
feature/onboarding/.../analytics/OnboardingAnalyticsExt.kt
feature/route-planner/.../analytics/RoutePlannerAnalyticsExt.kt
feature/widget/.../analytics/WidgetAnalyticsExt.kt
core/data/.../analytics/SyncAnalyticsExt.kt
core/data/.../analytics/ApiAnalyticsExt.kt
core/components/.../searchbar/analytics/SearchAnalyticsExt.kt
core/notifications/.../analytics/PushAnalyticsExt.kt
auto/common/.../analytics/AutoAnalyticsExt.kt
composeApp/.../analytics/SessionAnalyticsExt.kt
composeApp/.../analytics/WorkerAnalyticsExt.kt
```

**Definición de una extension function:**
```kotlin
// feature/detail-station/.../analytics/StationDetailAnalyticsExt.kt
fun AnalyticsHelper.trackStationFavorited(brand: String) {
    logEvent(
        AnalyticsEvent(
            type = AnalyticsEvent.Types.STATION_FAVORITED,
            extras = listOf(
                AnalyticsEvent.Param(key = AnalyticsEvent.ParamKeys.STATION_BRAND, value = brand),
            ),
        )
    )
}
```

**Uso en el ViewModel:**
```kotlin
class DetailStationViewModel(
    private val analyticsHelper: AnalyticsHelper,
) : ViewModel() {

    fun onFavoriteClick() {
        analyticsHelper.trackStationFavorited(brand = station.brand)
    }
}
```

Registrar en el módulo Koin:

```kotlin
viewModel { MyViewModel(analyticsHelper = get()) }
```

### Añadir una super property

No llamar a `updateSuperProperties` desde pantallas: añadir la clave a `SuperPropertyKeys` y su valor al `combine`
de `SuperPropertiesSyncManager`, así queda igual en Android e iOS.

### En un Composable (CompositionLocal)

```kotlin
@Composable
fun MyScreen() {
    val analyticsHelper = LocalAnalyticsHelper.current

    Button(onClick = {
        analyticsHelper.trackStationSelected(brand = station.brand)
    }) {
        Text("Seleccionar")
    }
}
```

`LocalAnalyticsHelper` se provee en la raíz de la composición desde `MainActivity`:

```kotlin
CompositionLocalProvider(LocalAnalyticsHelper provides analyticsHelper) {
    // contenido de la app
}
```

### En tests

Usar `NoOpAnalyticsHelper()` para no generar side effects:

```kotlin
val viewModel = MyViewModel(analyticsHelper = NoOpAnalyticsHelper())
```

O usar `FakeAnalyticsHelper` (en `core:testing`) para verificar eventos emitidos:

```kotlin
import com.gasguru.core.testing.fakes.analytics.FakeAnalyticsHelper

val fakeAnalyticsHelper = FakeAnalyticsHelper()
val viewModel = MyViewModel(analyticsHelper = fakeAnalyticsHelper)
// ...
assertTrue(fakeAnalyticsHelper.hasEvent(AnalyticsEvent.Types.STATION_FAVORITED))
// O con acceso completo:
val event = fakeAnalyticsHelper.eventsOfType(AnalyticsEvent.Types.ALERTS_SYNC_FAILED).first()
assertEquals("network timeout", event.extras.first { it.key == "error_message" }.value)
```

---

## Añadir un nuevo evento

1. Añadir la constante de tipo en `AnalyticsEvent.Types`.
2. Añadir las claves de parámetro necesarias en `AnalyticsEvent.ParamKeys` si hacen falta nuevas.
3. Registrar el tipo en `Categories.fromType()` mapeándolo a la categoría correcta.
4. Crear (o actualizar) la extension function en el archivo `analytics/XxxAnalyticsExt.kt`
   del módulo donde se instrumenta.
5. Llamar a la extension en el ViewModel o clase correspondiente.
6. Actualizar este documento.

**Eventos de error:** recibir el `Throwable` y usar `toAnalyticsErrorMessage()` / `toAnalyticsErrorType()`
(`core:analytics`). Nunca enviar `exception.message` en bruto: las excepciones de red incluyen URLs, cabeceras y tokens.

**Criterio para incluir un nuevo evento:** debe ser una **acción de usuario** o un **error de sistema**
medible y accionable. Los eventos de infraestructura (inicio/fin de workers, polling, conectividad)
no deben añadirse — solo los errores.

---

## Paridad iOS / Android

- Mixpanel se inicializa en ambas plataformas con eventos automáticos activados (`$ae_first_open`, `$ae_session`, …).
  Android: `MixpanelAPI.getInstance(context, token, true)`. iOS: `MixpanelOptions(token:, trackAutomaticEvents: true)` en
  `MixpanelAnalyticsHelper.swift`. El informe de retención parte de `$ae_first_open`; los usuarios iOS existentes generan
  uno al actualizar a la versión que lo activa.
- `app_opened`: Android en `MainActivity` (cold start `notification`/`widget`/`direct`, y `direct` al volver de background).
  iOS en `iOSApp.swift` vía `IosBridge.trackAppOpened(fromNotification:)`: cold start (`notification` si
  `launchOptions[.remoteNotification]`) y `UIApplication.willEnterForegroundNotification` (`direct`).
- Solo Android: `widget_*` (Glance) y `auto_*` (Android Auto). `widget_added_to_home` no tiene llamadores.
- iOS Debug usa `LogAnalyticsHelperIos` (solo NSLog); para ver eventos en Mixpanel hace falta un build Release.
- El token iOS viene de BuildKonfig (`mixpanelProjectToken` en `local.properties` o variable de entorno `MIXPANEL`).
  Si está vacío, iOS no envía nada y no da error.

## Inicialización de Mixpanel

Mixpanel se inicializa en `GasGuruApplication.mixpanelSetUp()` con el token del proyecto
desde `BuildConfig.mixpanelProjectToken`. `MixpanelAnalyticsHelper` recibe el singleton
ya inicializado via Koin — no se produce una segunda inicialización.

No hay super properties estáticas (`$os` y `$app_version_string` las añade el SDK). Las dinámicas las
mantiene `SuperPropertiesSyncManager` (ver Super Properties).
