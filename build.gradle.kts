plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.gms) apply false
    alias(libs.plugins.firebase.crashlitycs) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.jetbrainsCompose) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.secrets) apply false
    alias(libs.plugins.junit5) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.sonarqube) apply false
    alias(libs.plugins.gasguru.jacoco)
    alias(libs.plugins.gasguru.sonar)
    alias(libs.plugins.stability.analyzer) apply false
    alias(libs.plugins.buildkonfig) apply false
}
