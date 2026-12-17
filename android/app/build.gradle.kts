import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// AppGallery Connect necesita app/agconnect-services.json, que no se sube al
// repo (tiene credenciales). En la PC de desarrollo existe y se aplica; en el
// build automático de Huawei Cloud CodeArts no existe y se omite (ese build
// solo verifica que la app compile y que pasen los tests).
if (file("agconnect-services.json").exists()) {
    apply(plugin = "com.huawei.agconnect")
} else {
    logger.warn("agconnect-services.json no encontrado: se compila sin el plugin de AppGallery Connect")
}

// Datos del backend MovaCare en Huawei Cloud. Van en android/local.properties
// (no se sube al repo) para no publicar la API key:
//   movacare.cloudUrl=http://<IP-del-servidor>
//   movacare.cloudApiKey=<clave que imprime deploy/install.sh>
// Si faltan, la app funciona igual pero sin sincronizar.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun localProp(name: String): String = (localProps.getProperty(name) ?: "").trim().replace("\"", "")

android {
    namespace = "com.huaweirehab.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.huaweirehab.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0-fase0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "CLOUD_BASE_URL", "\"${localProp("movacare.cloudUrl")}\"")
        buildConfigField("String", "CLOUD_API_KEY", "\"${localProp("movacare.cloudApiKey")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // Fase 1: CameraX
    val cameraxVersion = "1.3.4"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // HMS ML Kit — Hand Keypoint Detection.
    // Los paquetes de modelo se versionan aparte: el último modelo de mano
    // publicado es 3.7.0.301 (no existe 3.11 para ese artefacto).
    implementation("com.huawei.hms:ml-computer-vision-handkeypoint:3.11.0.301")
    implementation("com.huawei.hms:ml-computer-vision-handkeypoint-model:3.7.0.301")

    // HMS ML Kit — Skeleton Detection (14 articulaciones del cuerpo), para la
    // flexión/extensión de codo. API verificada con javap sobre 3.11.0.301.
    implementation("com.huawei.hms:ml-computer-vision-skeleton:3.11.0.301")
    implementation("com.huawei.hms:ml-computer-vision-skeleton-model:3.11.0.301")

    // Iconos Material (versión fijada por el BOM de Compose).
    implementation("androidx.compose.material:material-icons-extended")

    // Fase 9+: Room, WorkManager

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
