import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "it.pingy.sport.wear"
    compileSdk = 35

    defaultConfig {
        // Stesso applicationId dell'app per telefono: serve al Wearable Data Layer.
        applicationId = "it.pingy.sport"
        minSdk = 30
        targetSdk = 34
        // su GitHub ogni compilazione ha un numero più alto, così il telefono accetta l'aggiornamento
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    /* Orologio e telefono devono avere la stessa firma per parlarsi. Se le variabili
       RACQUET_KEYSTORE e RACQUET_* sono impostate (segreti di GitHub o computer locale) si usa
       quella chiave; altrimenti la chiave di debug, uguale per le due app nella stessa
       compilazione. Nessuna chiave sta nel repository. */
    val keystore = System.getenv("RACQUET_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (keystore != null) create("racquet") {
            storeFile = keystore
            storePassword = System.getenv("RACQUET_STORE_PASSWORD")
            keyAlias = System.getenv("RACQUET_KEY_ALIAS")
            keyPassword = System.getenv("RACQUET_KEY_PASSWORD")
        }
    }

    buildTypes {
        val signing = if (keystore != null) signingConfigs.getByName("racquet") else signingConfigs.getByName("debug")
        debug { signingConfig = signing }
        release {
            isMinifyEnabled = false
            signingConfig = signing
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    // anteprime delle schermate: Robolectric + Roborazzi disegnano l'interfaccia senza dispositivo
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.systemProperty("roborazzi.test.record", "true") }
        }
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2025.01.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    // play-services-wearable porta fragment 1.1.0: con registerForActivityResult serve almeno la 1.3.0
    implementation("androidx.fragment:fragment:1.8.5")
    implementation("androidx.wear.compose:compose-material:1.4.1")
    implementation("androidx.wear.compose:compose-foundation:1.4.1")
    implementation("com.google.android.gms:play-services-wearable:19.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
