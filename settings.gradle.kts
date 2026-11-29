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

rootProject.name = "TrailLedger"

include(":app")
include(":core:model")
include(":core:database")
include(":core:geo")
include(":core:recording")
include(":core:export")
include(":core:maps")
include(":core:designsystem")
include(":feature:live")
include(":feature:history")
include(":feature:mapdata")
include(":feature:settings")
include(":tools:launcher")
