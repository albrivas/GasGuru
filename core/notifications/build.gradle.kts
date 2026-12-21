import com.codingfeline.buildkonfig.compiler.FieldSpec
import com.gasguru.build_logic.convention.secret

plugins {
    alias(libs.plugins.gasguru.kmp.library)
    alias(libs.plugins.gasguru.koin)
    alias(libs.plugins.gasguru.proguard)
    alias(libs.plugins.buildkonfig)
}

android {
    namespace = "com.gasguru.core.notifications"
}

buildkonfig {
    packageName = "com.gasguru.core.notifications"
    objectName = "NotificationsSecrets"

    val oneSignalAppId = secret("onesignalAppId", "ONE_SIGNAL", "ONESIGNAL_APP_ID")

    defaultConfigs {
        buildConfigField(FieldSpec.Type.STRING, "ONESIGNAL_APP_ID", oneSignalAppId)
    }
}

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(tasks.named("generateBuildKonfig"))
            dependencies {
                implementation(libs.kotlinx.coroutines.core)
                implementation(projects.core.analytics)
            }
        }
        androidMain.dependencies {
            implementation(libs.onesignal)
            implementation(libs.kotlinx.coroutines.android)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
