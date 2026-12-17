buildscript {
    repositories {
        google()
        mavenCentral()
        maven{url = uri ("https://developer.huawei.com/repo/")}
    }

    dependencies {
        // El plugin de AGConnect verifica este classpath explícitamente (bug conocido:
        // no le basta con que el AGP esté aplicado vía el bloque plugins{} de abajo).
        classpath("com.android.tools.build:gradle:8.5.2")
        classpath("com.huawei.agconnect:agcp:1.9.3.301")
    }
}

// Build script raíz. Los plugins reales se aplican en app/build.gradle.kts.
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    // AGConnect (HMS Core) se aplica vía el classpath del buildscript de arriba + app/build.gradle.kts.
}
