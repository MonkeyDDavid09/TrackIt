pluginManagement {
    repositories {
        val localRepo = java.io.File(System.getenv("HOME") ?: System.getProperty("user.home"), "workspace/toolchains/maven-local")
        if (localRepo.exists() && System.getenv("TRACKIT_ONLINE") == null) {
            maven { name = "LocalDeps"; url = localRepo.toURI() }
        } else {
            google(); mavenCentral(); gradlePluginPortal()
        }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        val localRepo = java.io.File(System.getenv("HOME") ?: System.getProperty("user.home"), "workspace/toolchains/maven-local")
        if (localRepo.exists() && System.getenv("TRACKIT_ONLINE") == null) {
            maven { name = "LocalDeps"; url = localRepo.toURI() }
        } else {
            google(); mavenCentral()
        }
    }
}
rootProject.name = "TrackIt"
include(":app")
