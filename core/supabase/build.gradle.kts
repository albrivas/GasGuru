import com.codingfeline.buildkonfig.compiler.FieldSpec
import com.gasguru.build_logic.convention.secret

plugins {
    alias(libs.plugins.gasguru.kmp.library)
    alias(libs.plugins.gasguru.koin)
    alias(libs.plugins.gasguru.proguard)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.buildkonfig)
}

android {
    namespace = "com.gasguru.core.supabase"
}

buildkonfig {
    packageName = "com.gasguru.core.supabase"
    objectName = "SupabaseSecrets"

    defaultConfigs {
        val supabaseUrl = secret("supabaseUrl", "SUPABASE_URL")
        val supabaseKey = secret("supabaseKey", "SUPABASE_API_KEY", "SUPABASE_KEY")

        buildConfigField(FieldSpec.Type.STRING, "SUPABASE_URL", supabaseUrl)
        buildConfigField(FieldSpec.Type.STRING, "SUPABASE_KEY", supabaseKey)
    }
}

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(tasks.named("generateBuildKonfig"))
            dependencies {
                implementation(libs.supabase.postgrest)
                implementation(libs.ktor.client.core)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.io.arrow.kt.arrow.core)
            }
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.kotlinx.coroutines.android)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

