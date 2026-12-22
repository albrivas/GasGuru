---
paths:
  - "core/**"
  - "feature/**"
  - "composeApp/**"
  - "app/**"
  - "navigation/**"
  - "settings.gradle.kts"
  - "**/build.gradle.kts"
  - "gradle/libs.versions.toml"
---

## Description

Reglas de dependencias entre módulos, navegación KMP/Compose, inyección de dependencias con Koin y centralización de dependencias en GasGuru. Ver [docs/NAVIGATION.md](../../docs/NAVIGATION.md) y [docs/DEPENDENCY_INJECTION.md](../../docs/DEPENDENCY_INJECTION.md).

## Always do

- Respeta la dirección de dependencias: `feature -> core` y `app` / `composeApp -> features/core`.
- Pasa únicamente IDs al navegar entre pantallas y carga los datos en el `ViewModel` mediante UseCases.
- Define rutas con parámetros como `@Serializable data class`. En el `ViewModel`, lee los argumentos con `savedStateHandle.toRoute<MyRoute>().myParam` dentro del bloque `init {}` e inyecta `SavedStateHandle` vía Koin con `get()`.
- Usa `NavigationManager` directamente desde el `ViewModel` (`navigationManager.navigateTo(...)`) para la navegación normal.
- Centraliza siempre todas las dependencias y plugins en `gradle/libs.versions.toml` y referéncialos en cada `build.gradle.kts` mediante el catálogo `libs`.
- Revisa si el cambio afecta a algún documento de la tabla de `CLAUDE.md` y actualízalo en el mismo paso.

## Never do

- Nunca añadas dependencias directas `feature <-> feature`.
- Nunca conectes la capa de UI directamente a data sources (DAOs, clientes Ktor, Supabase, etc.) saltándote `domain`/UseCases.
- Nunca declares versiones hardcodeadas de librerías o plugins directamente en un `build.gradle.kts` fuera de `gradle/libs.versions.toml`.
