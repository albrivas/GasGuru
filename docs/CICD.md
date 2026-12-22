# CI/CD

## Overview
Hay dos workflows principales:
- PRs a `develop`: `.github/workflows/main.yml`
- Deploy a Play Store al hacer push a `main`: `.github/workflows/deploy-to-playstore.yml`

## PRs (CI)
Workflow: `CI` en `.github/workflows/main.yml`

Trigger:
- `pull_request` (cualquier PR, incluido hacia `main`), con `paths-ignore` para documentación pura (`docs/**`, `**/*.md`, `.codegraph/**`). Cambios en `.github/workflows/**`, `.claude/scripts/**`, Gradle o código sí disparan CI.
- `workflow_dispatch`

Concurrencia:
- `group: ci-${{ github.ref }}` con `cancel-in-progress: true`: un push nuevo a la misma PR cancela la ejecución anterior.

Se omiten PRs de:
- `dependabot[bot]`
- ramas `sync/*`
- ramas `docs/*`

Pasos principales:
1) Checkout (con historial completo).
2) Setup JDK 21 y caches (Gradle + Sonar).
3) Genera `local.properties` y `app/google-services.json` desde secretos.
4) Detekt (`./gradlew codeCheck` con `autoCorrect = false`; para auto-corregir en local existe `./gradlew codeFormat`).
5) Unit tests + JaCoCo (prod) y reporte agregado.
6) SonarCloud Scan con el XML de JaCoCo.
7) Emulator: `connectedCheck`, `assembleProdRelease` y tests con Maestro.

Resultados:
- SonarCloud comenta en la PR con Quality Gate, issues y coverage.
- JaCoCo HTML en `build/reports/jacoco/jacocoRootReport/html/index.html`.

Plantilla de PR y evidencias QA:
- `.github/pull_request_template.md`: título en inglés (`<Type> - Short description in English`), cuerpo en español con tabla `¿Cómo se ha probado?`.
- `.claude/scripts/open-pr.py`: crea/actualiza la PR contra `develop` y sube capturas locales a la rama `qa-evidence`.

## main (CD)
Workflow: `Deploy to Play Store` en `.github/workflows/deploy-to-playstore.yml`

Trigger:
- `push` a `main`

Pasos principales:
1) Checkout y JDK 21
2) Genera `local.properties` y `app/google-services.json`
3) Lee `versions.properties` (para construir el tag de GitHub Release)
4) `bundleProdRelease`
5) Firma del AAB
6) Subida a Google Play (track production)
7) Crea GitHub Release

> **Nota (Phase 11)**: El step de bump `chkfung/android-version-actions` fue eliminado.
> `EnvironmentsConventionPlugin` (en `build-logic/convention/`) lee `versions.properties`
> directamente en tiempo de configuración de Gradle e inyecta `versionCode`/`versionName`
> tanto en el APK/AAB como en los xcconfigs de iOS. El archivo `app/build.gradle.kts` ya
> no necesita valores hardcodeados ni una action que los sobreescriba.

## Secretos necesarios
Se usan secrets en GitHub Actions:
- Google Maps, OneSignal, Mixpanel, Supabase
- Google Services JSON (base64)
- Keystore y Play Store
- SonarCloud (`SONAR_TOKEN`)

## Notas de cobertura
Para que Sonar muestre cobertura real en PRs:
- Generar JaCoCo antes del scan.
- La ruta del XML se define en el plugin de Sonar (no hace falta pasarla en el workflow).
  `build-logic/convention/src/main/java/SonarConventionPlugin.kt`
