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
        // 1.31: only for Café Bazaar's official update SDK (Bazaar build); nothing else may come from JitPack
        maven("https://jitpack.io") { content { includeGroup("com.github.cafebazaar") } }
    }
}

rootProject.name = "Sepan"
include(":app")
include(":admin")
