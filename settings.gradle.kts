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
        // Add JitPack just in case some of your 'libs' need it
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "MyFirstApp"
include(":app")