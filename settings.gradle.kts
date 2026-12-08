pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central first: repo.maven.apache.org rate-limits CI often.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's mirror of Maven Central first: repo.maven.apache.org rate-limits CI often.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "measure-app"
include(":geometry", ":app")
