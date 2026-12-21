import com.gasguru.build_logic.convention.secret

plugins {
    alias(libs.plugins.gasguru.android.application)
    alias(libs.plugins.gasguru.koin)
    alias(libs.plugins.gasguru.firebase)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.gms)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.gasguru.flavors)
    alias(libs.plugins.gasguru.jacoco)
    alias(libs.plugins.gasguru.secrets.google)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.stability.analyzer)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

val releaseKeyAlias: String = secret("keyAlias", "KEYSTORE_ALIAS")
val releaseStorePassword: String = secret("storePassword", "KEYSTORE_PASSWORD")
val releaseKeyPassword: String = secret("keyPassword", "KEY_PASSWORD")

android {
    namespace = "com.gasguru"

    val releaseSigning = if (
        releaseKeyAlias.isNotEmpty() &&
        releaseStorePassword.isNotEmpty() &&
        releaseKeyPassword.isNotEmpty()
    ) {
        signingConfigs.create("release") {
            storeFile = file("../keystore/fuelpump")
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    } else {
        null
    }

    defaultConfig {
        applicationId = "com.gasguru"
        // versionCode and versionName are set by EnvironmentsConventionPlugin from versions.properties
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = releaseSigning
            manifestPlaceholders["crashlyticsEnabled"] = true
        }
        debug {
            isMinifyEnabled = false
            isDebuggable = true
            applicationIdSuffix = ".debug"
            // app_name per (flavor, buildType) is set by EnvironmentsConventionPlugin
            // via the variant API — see configureAppNamePerVariant.
            manifestPlaceholders["crashlyticsEnabled"] = true
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            merges += "META-INF/LICENSE.md"
            merges += "META-INF/LICENSE-notice.md"
        }
    }
}

dependencies {

    implementation(projects.composeApp)
    implementation(projects.core.analytics)
    implementation(projects.core.data)
    implementation(projects.core.domain)
    implementation(projects.core.common)
    implementation(projects.core.supabase)
    implementation(projects.core.model)
    implementation(projects.core.notifications)
    implementation(projects.feature.onboarding)
    implementation(projects.feature.widget)
    implementation(projects.navigation)
    implementation(projects.auto.common)
    mockImplementation(projects.mocknetwork)
    androidTestImplementation(projects.core.testing)

    // Core Android dependencies
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Arch Components
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.jetbrains.navigation.compose)
    implementation(libs.koin.androidx.compose)

    // Compose
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.material.icons.extended)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.analytics)

    implementation(libs.splash.screen)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)

    // Analytics
    implementation(libs.mixpanel)
    implementation(libs.onesignal)
    implementation(libs.clarity.compose)

    testImplementation(projects.core.testing)
    testImplementation(projects.core.components)
    testImplementation(projects.core.database)
    testImplementation(projects.core.network)
    testImplementation(projects.feature.vehicle)
    testImplementation(projects.feature.detailStation)
    testImplementation(projects.feature.favoriteListStation)
    testImplementation(projects.feature.stationMap)
    testImplementation(projects.feature.profile)
    testImplementation(projects.feature.routePlanner)
    testImplementation(libs.koin.test.junit5)
    testImplementation(libs.mockk)
    testImplementation(libs.ktor.client.core)
    testRuntimeOnly(libs.junit5.engine)
}
