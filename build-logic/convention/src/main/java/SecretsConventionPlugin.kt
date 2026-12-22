import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension
import com.gasguru.build_logic.convention.secret
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class SecretsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                configure<ApplicationExtension> {
                    configureSecrets(this)
                }
            }

            pluginManager.withPlugin("com.android.library") {
                configure<LibraryExtension> {
                    configureSecrets(this)
                }
            }
        }
    }

    private fun Project.configureSecrets(
        commonExtension: CommonExtension<*, *, *, *, *, *>,
    ) {
        commonExtension.apply {
            buildFeatures {
                buildConfig = true
            }

            defaultConfig {
                SECRET_KEYS.forEach { (localKey, envKeys) ->
                    val value = secret(localKey, *envKeys.toTypedArray())
                    val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
                    buildConfigField("String", localKey, "\"$escaped\"")
                    manifestPlaceholders[localKey] = value
                }
            }
        }
    }

    private companion object {
        val SECRET_KEYS: List<Pair<String, List<String>>> = listOf(
            "googleApiKey" to listOf("GOOGLE_MAPS_API_KEY", "GOOGLE_API_KEY"),
            "googleStyleId" to listOf("GOOGLE_STYLE_MAP_ID"),
            "onesignalAppId" to listOf("ONE_SIGNAL", "ONESIGNAL_APP_ID"),
            "mixpanelProjectToken" to listOf("MIXPANEL"),
            "clarityProjectId" to listOf("CLARITY_PROJECT_ID"),
            "sha1Debug" to listOf("SHA1_DEBUG"),
            "sha1PlayStore" to listOf("SHA1_PLAY_STORE"),
        )
    }
}
