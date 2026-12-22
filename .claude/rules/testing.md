---
paths:
  - "**/src/*Test/**"
  - "**/src/test/**"
  - "core/testing/**"
---

## Description

Estándares de testing unitario, cobertura y uso de fakes en GasGuru. Ver [docs/TESTING.md](../../docs/TESTING.md), [docs/JACOCO.md](../../docs/JACOCO.md) y [docs/ROOM_KMP.md](../../docs/ROOM_KMP.md).

## Always do

- Crea tests en el mismo paso para toda clase o funcionalidad nueva, y actualiza los tests asociados al modificar una clase existente.
- Asegura un mínimo del **65% de cobertura** (líneas + ramas) en cada feature nueva antes de hacer merge.
- Usa **siempre JUnit5** (`org.junit.jupiter.api`: `@Test`, `@BeforeEach`, `@AfterEach`, `Assertions.*`).
- Añade **`@DisplayName`** en toda clase de test y en cada método `@Test` (formato `GIVEN ... WHEN ... THEN ...`).
- Prefiere **fakes** frente a mocks y usa los UseCases reales en tests de ViewModel. Coloca fakes reutilizados por más de un módulo en `:core:testing`, y fakes de un solo módulo en `<módulo>/src/*Test/.../fakes/`.
- Usa **Turbine** para verificar `Flow`/`StateFlow` y `effects`.
- Inyecta dispatchers de test en ViewModels que usen `Dispatchers.IO`/`Default` (`CoroutinesTestExtension` solo sustituye `Dispatchers.Main`).
- Cuando un ViewModel use `SavedStateHandle`, pasa `SavedStateHandle(mapOf("myParam" to value))` en el test y añade `unitTests.isReturnDefaultValues = true` en el `testOptions` del módulo.
- Escribe tests de DAOs y migraciones Room en `jvmTest` usando `BundledSQLiteDriver`.

## Never do

- Nunca uses JUnit4 (`org.junit.Test`, `org.junit.Before`, `org.junit.After`).
- Nunca omitas `@DisplayName` en una clase o método `@Test`.
- Nunca añadas nuevas dependencias a `:core:testing` salvo que al menos dos módulos consumidores las necesiten.
- Nunca mockees interfaces simples propias del proyecto (como `SupabaseManager` u `OneSignalManager`): crea un fake.
