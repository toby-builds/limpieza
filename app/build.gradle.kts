import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
}

val keyPropsFile = rootProject.file("key.properties")
val keyProps = Properties()
if (keyPropsFile.exists()) {
    keyPropsFile.inputStream().use { keyProps.load(it) }
}

// Llave fija de Limpieza, la misma que usan las otras apps: llega por variables
// de entorno desde los secretos del repositorio (FIXED_SIGNING_*).
val fixedStore = System.getenv("FIXED_SIGNING_STORE_FILE")
val fixedStorePass = System.getenv("FIXED_SIGNING_STORE_PASSWORD")
val fixedAlias = System.getenv("FIXED_SIGNING_KEY_ALIAS")
val fixedKeyPass = System.getenv("FIXED_SIGNING_KEY_PASSWORD")
val tieneFija = fixedStore != null && File(fixedStore).exists()

android {
    namespace = "com.toby.limpieza"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.toby.limpieza"
        minSdk = 31
        targetSdk = 34
        versionCode = 6
        versionName = "1.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (tieneFija) {
            create("fija") {
                storeFile = File(fixedStore!!)
                storePassword = fixedStorePass
                keyAlias = fixedAlias
                keyPassword = fixedKeyPass
            }
        }
        if (keyPropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keyProps.getProperty("storeFile"))
                storePassword = keyProps.getProperty("storePassword")
                keyAlias = keyProps.getProperty("keyAlias")
                keyPassword = keyProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            when {
                tieneFija -> signingConfig = signingConfigs.getByName("fija")
                keyPropsFile.exists() -> signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:2.3.0")
}
