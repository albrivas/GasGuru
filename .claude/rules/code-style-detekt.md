---
paths:
  - "**/*.kt"
  - "**/*.kts"
  - "config/detekt/**"
---

## Description

Convenciones de estilo de código Kotlin y flujo de análisis estático con Detekt (`codeFormat` vs `codeCheck`) en GasGuru.

## Always do

- Usa argumentos nombrados en llamadas a funciones y constructores cuando mejore la legibilidad (ej: `getLocation(location = loc)`).
- Usa nombres de variables descriptivos que expresen el dominio (`currentVehicle`, `selectedFuelType`, `tankCapacityLitres`).
- Usa trailing comma siempre que sea posible y elimina los imports sin usar.
- Ejecuta `./gradlew codeFormat` en local si necesitas auto-corregir formato y verifica siempre con `.claude/scripts/gradle-summary.sh codeCheck` antes de abrir o actualizar una PR.

## Never do

- Nunca uses abreviaciones de una sola letra ni nombres genéricos (`v`, `it`, `x`) cuando exista un nombre de dominio claro.
- Nunca actives `autoCorrect = true` en la tarea `codeCheck`: `codeCheck` debe fallar en CI ante cualquier problema de formato o estilo sin reescribir archivos silenciosamente.
