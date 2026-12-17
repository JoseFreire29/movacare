pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        // Repositorio de Huawei — requerido para los plugins/SDK de HMS Core / AGConnect
        maven { url = uri("https://developer.huawei.com/repo/") }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://developer.huawei.com/repo/") }
    }
}

rootProject.name = "HuaweiRehab"
include(":app")
