pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "rexx"

include(":app")
include(":core:model")
include(":core:designsystem")
include(":core:i18n")
include(":core:data")
include(":core:privacy")
include(":core:rules")
include(":feature:voice")
include(":feature:commands")
include(":feature:automation")
include(":feature:activation")
include(":feature:ai")
