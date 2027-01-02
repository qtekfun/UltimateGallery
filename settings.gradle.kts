pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central goes first: Maven Central limits how much one address downloads
        // and the CI starts empty every time.
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        mavenCentral()
    }
}

rootProject.name = "UltimateGallery"
include(":app")
