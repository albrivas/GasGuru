import com.codingfeline.buildkonfig.compiler.FieldSpec
import com.gasguru.build_logic.convention.secret

plugins {
    alias(libs.plugins.gasguru.kmp.library)
    alias(libs.plugins.gasguru.koin)
    alias(libs.plugins.gasguru.proguard)
    alias(libs.plugins.buildkonfig)
}

android {
    namespace = "com.gasguru.core.analytics"

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    buildFeatures {
        buildConfig = true
    }
}

buildkonfig {
    packageName = "com.gasguru.core.analytics"
    objectName = "AnalyticsSecrets"

    val mixpanelToken = secret("mixpanelProjectToken", "MIXPANEL")

    defaultConfigs {
        buildConfigField(FieldSpec.Type.STRING, "MIXPANEL_TOKEN", mixpanelToken)
    }
}

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(tasks.named("generateBuildKonfig"))
            dependencies {
                // AnalyticsEvent, AnalyticsHelper, NoOpAnalyticsHelper — Kotlin puro
            }
        }
        androidMain.dependencies {
            implementation(libs.androidx.compose.runtime)
            implementation(libs.mixpanel)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

dependencies {
    // Tests Android-específicos: LogcatAnalyticsHelperTest, MixpanelAnalyticsHelperTest
    testImplementation(libs.mockk)
    testImplementation(libs.json)
    testImplementation(libs.junit5.api)
    testRuntimeOnly(libs.junit5.engine)
}
