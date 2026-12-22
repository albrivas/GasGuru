---
paths:
  - "feature/**/src/**/kotlin/**"
  - "core/ui/**"
  - "core/uikit/**"
  - "core/components/**"
  - "composeApp/**"
---

## Description

Convenciones de Jetpack/Compose Multiplatform, MVI (State / Event / Effect), estado local vs ViewModel y theming en GasGuru. Ver [docs/MVI_EFFECTS.md](../../docs/MVI_EFFECTS.md), [docs/RECOMPOSITION_OPTIMIZATIONS.md](../../docs/RECOMPOSITION_OPTIMIZATIONS.md) y [docs/UI_MAPPERS.md](../../docs/UI_MAPPERS.md).

## Always do

- Expón desde el `ViewModel` una `UiState` sellada (`StateFlow`) + función `handleEvent(...)` para entradas de usuario.
- Recoge el estado de UI con `collectAsStateWithLifecycle()`.
- Separa Screen UI state (datos de negocio en el `UiState` del `ViewModel`) de UI element state (visibilidad de sheets/dialogs, scroll o expandido/colapsado en `remember { mutableStateOf(...) }` local al composable).
- Modela eventos one-shot (Snackbar, Intent, permiso, in-app review, refresh de widget) con `<Feature>Effect` respaldado por `Channel<Effect>(Channel.BUFFERED)` + `receiveAsFlow()`, consumido en la UI con `LaunchedEffect(Unit)`.
- Anota los componentes con `@Stable` cuando aplique.
- Coloca el modelo de cada componente siempre en un archivo separado (`NombreModel.kt`) dentro del mismo paquete que el composable.
- Usa siempre `GasGuruColors` del tema para garantizar coherencia visual entre modo Light y Dark.

## Never do

- Nunca uses `!!` en código de UI o ViewModels.
- Nunca hardcodees colores (`Color(0xFF...)`) directamente en composables; usa siempre tokens de `GasGuruColors`.
- Nunca consumas `effects` con `collectAsStateWithLifecycle()` (re-dispara el último efecto al rotar) ni crees `*Effect` para navegación normal (usa `NavigationManager`).
- Nunca metas visibilidad de bottom sheets o dialogs sin lógica de negocio en el `UiState` del `ViewModel`.
