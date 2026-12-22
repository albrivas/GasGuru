package com.gasguru.build_logic.convention

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.extra
import org.gradle.kotlin.dsl.getByType
import java.util.Properties

val Project.libs
    get(): VersionCatalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun Project.getLibrary(name: String) = libs.findLibrary(name).get()

/**
 * Loads `local.properties` from the repo root once per project, cached so every call to
 * [secret] in the same build doesn't re-read the file from disk.
 */
private val Project.localProperties: Properties
    get() {
        val cacheKey = "com.gasguru.build_logic.convention.localProperties"
        (project.extra.properties[cacheKey] as? Properties)?.let { return it }

        val properties = Properties().apply {
            rootProject.file("local.properties")
                .takeIf { it.exists() }
                ?.inputStream()
                ?.use(::load)
        }
        project.extra.set(cacheKey, properties)
        return properties
    }

/**
 * Reads a secret (API key, base URL, token, keystore credential) without breaking Gradle
 * configuration or debug builds when `local.properties` or a specific key is missing:
 * `local.properties` first, then the first non-blank environment variable in [envKeys],
 * or an empty string if none is set.
 */
fun Project.secret(localKey: String, vararg envKeys: String): String {
    val localValue = localProperties.getProperty(localKey)
        ?.trim()
        ?.removeSurrounding("\"")
        ?.takeIf { it.isNotBlank() }
    if (localValue != null) return localValue
    return envKeys
        .firstNotNullOfOrNull { key ->
            System.getenv(key)?.trim()?.removeSurrounding("\"")?.takeIf { it.isNotBlank() }
        }
        .orEmpty()
}
