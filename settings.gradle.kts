pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "volumetra"

include(":app")
include(":core:frames")
include(":core:imaging")
include(":core:inference")
include(":core:spatial")
include(":core:perf")
include(":core:designsystem")
include(":feature:measure")
include(":feature:history")
include(":feature:debug-overlay")
include(":testing:fixtures")
include(":benchmark")
