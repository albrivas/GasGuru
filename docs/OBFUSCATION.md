# Code Obfuscation

## Structure

The project uses **distributed obfuscation per module** where each module manages its own ProGuard rules.

## How it Works

1. **Main module (app)**: Has `isMinifyEnabled = true` in `release` build type
2. **Propagation**: Obfuscation automatically propagates to all project modules
3. **Specific rules**: Each module has its own `proguard-rules.pro` file with rules for its specific dependencies

## Convention Plugin

Uses the **ProguardConventionPlugin** which:
- Automatically detects if `proguard-rules.pro` exists in each module
- Applies `consumerProguardFiles("proguard-rules.pro")` automatically
- Applied using `alias(libs.plugins.gasguru.proguard)` in each module

## Modules with Obfuscation Rules

All modules have obfuscation rules except **core/model**:

## Exception class names

`app/proguard-rules.pro` keeps the names of every `Throwable` subclass (`-keepnames class * extends java.lang.Throwable`).
Mixpanel error events (`api_stations_fetch_failed`, `alerts_sync_failed`, `station_sync_worker_retried`, `in_app_review_failed`)
send the exception `simpleName` as `error_type`. Without this rule it arrives obfuscated (`p1`, `g1`) and can't be grouped.
Only names are kept; the classes can still be shrunk or optimized.

## Firebase Crashlytics

Mapping files are automatically uploaded to Crashlytics through:
- **AndroidApplicationFirebaseConventionPlugin** configures `mappingFileUploadEnabled = true`
- Crashes appear deobfuscated in Firebase Console
- Mapping files are located in `app/build/outputs/mapping/prodRelease/`