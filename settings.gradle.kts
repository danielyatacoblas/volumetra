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

include(":core:spatial")
include(":testing:fixtures")
include(":core:imaging")
include(":core:frames")
include(":core:inference")
include(":core:perf")
include(":core:designsystem")
include(":feature:debug-overlay")
include(":feature:history")
include(":feature:measure")
