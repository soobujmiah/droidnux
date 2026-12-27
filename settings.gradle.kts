pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Google-hosted Maven Central mirror (added after main runs 52143094323 and
        // 52147039849 died with HTTP 429 from repo.maven.apache.org on fresh-cache
        // downloads; the mirror has its own rate bucket). Central stays as fallback.
        maven {
            name = "MavenCentralGoogleMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2")
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google-hosted Maven Central mirror (added after main runs 52143094323 and
        // 52147039849 died with HTTP 429 from repo.maven.apache.org on fresh-cache
        // downloads; the mirror has its own rate bucket). Central stays as fallback.
        maven {
            name = "MavenCentralGoogleMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2")
        }
        mavenCentral()
    }
}

rootProject.name = "droidnux"
include(":core")
include(":app")
