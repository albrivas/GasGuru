package com.gasguru.build_logic.convention

import com.android.build.api.dsl.CommonExtension
import io.gitlab.arturbosch.detekt.Detekt
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.register

internal fun Project.configureDetekt(
    commonExtension: CommonExtension<*, *, *, *, *, *>,
) {
    commonExtension.apply {
        configureDetekt()
    }
}

internal fun Project.configureDetekt() {
    apply(plugin = "io.gitlab.arturbosch.detekt")

    dependencies {
        add("detektPlugins", getLibrary("detekt.formatting"))
        add("detektPlugins", getLibrary("detekt.koin.rules"))
    }

    registerDetektTask(
        name = "codeCheck",
        autoCorrect = false,
        ignoreFailures = false,
    )
    registerDetektTask(
        name = "codeFormat",
        autoCorrect = true,
        ignoreFailures = true,
    )
}

private fun Project.registerDetektTask(
    name: String,
    autoCorrect: Boolean,
    ignoreFailures: Boolean,
): TaskProvider<Detekt> = tasks.register<Detekt>(name) {
    group = "verification"
    description = if (autoCorrect) {
        "Runs detekt and applies autocorrectable fixes in place."
    } else {
        "Runs detekt and fails the build if the issue count exceeds build.maxIssues."
    }

    setSource(
        files(
            "src/main/java",
            "src/test/java",
            "src/main/kotlin",
            "src/test/kotlin",
            "src/extended/java",
            "src/external/java",
            "src/commonMain/kotlin",
            "src/commonTest/kotlin",
            "src/androidMain/kotlin",
            "src/androidUnitTest/kotlin",
            "src/iosMain/kotlin",
            "src/jvmMain/kotlin",
            "src/jvmTest/kotlin",
        )
    )

    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    parallel = true
    basePath = rootProject.projectDir.path
    debug = false

    this.autoCorrect = autoCorrect
    this.ignoreFailures = ignoreFailures

    reports {
        html {
            required.set(true)
            outputLocation.set(layout.buildDirectory.file("reports/detekt/$name.html"))
        }
        xml.required.set(false)
        txt.required.set(false)
        sarif.required.set(false)
        md.required.set(false)
    }
}
