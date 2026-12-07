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
        // Tesseract4Android is published on JitPack; it has no Maven Central release.
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "Paper-and-Ink"
include(":app")
include(":core:model")
include(":core:designsystem")
include(":core:data")
include(":feature:home")
include(":feature:library")
include(":feature:details")
include(":feature:collections")
