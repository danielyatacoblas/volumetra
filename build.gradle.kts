plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ktlint) apply false
}

// Optional: keep build outputs outside a cloud-synced folder (set volumetra.buildRoot in local.properties).
// Set volumetra.buildRoot in local.properties (never committed).
val buildRoot: String? = rootProject.file("local.properties").takeIf { it.exists() }?.let { f ->
    java.util.Properties().apply { f.inputStream().use { load(it) } }.getProperty("volumetra.buildRoot")
}
if (buildRoot != null) {
    allprojects {
        val dir = if (path == ":") "root" else path.removePrefix(":").replace(':', '/')
        layout.buildDirectory.set(file("$buildRoot/$dir"))
    }
}

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    extensions.configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set(rootProject.libs.versions.ktlint.get())
        android.set(true)
    }
}

// One entry point for CI: style, lint, unit tests and a debug build of every module that has them.
val ciCheck by tasks.registering {
    group = "verification"
    description = "ktlintCheck + lint + test + assembleDebug for every module that defines them."
}
gradle.projectsEvaluated {
    ciCheck.configure {
        dependsOn(
            subprojects.flatMap { p ->
                listOf("ktlintCheck", "lint", "test", "assembleDebug").mapNotNull { p.tasks.findByName(it) }
            },
        )
    }
}
