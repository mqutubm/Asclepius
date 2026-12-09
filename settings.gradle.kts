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

rootProject.name = "AIHealthCompanion"

include(
    ":app",
    ":core:common",
    ":core:model",
    ":core:domain",
    ":core:reminder",
    ":core:ai",
    ":core:database",
    ":core:data",
    ":core:device",
    ":core:designsystem",
    ":feature:dashboard",
    ":feature:assistant",
    ":feature:reports",
    ":feature:log",
    ":feature:auth",
)
