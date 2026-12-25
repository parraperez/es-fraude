plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Firma de la versión release. La clave NUNCA se guarda en el repositorio:
// se lee de variables de entorno (en GitHub, desde los "Secrets" del repositorio).
val keystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")

android {
    namespace = "com.esfraude.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.esfraude.app"
        minSdk = 26
        targetSdk = 36
        // Google Play exige un número mayor en cada subida: en GitHub se usa el número de ejecución.
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = "1.1.0"
    }

    flavorDimensions += "distribucion"
    productFlavors {
        // Versión para Google Play: sin botón de donación externa (política de pagos de Play).
        create("play") {
            dimension = "distribucion"
        }
        // Versión para distribuir fuera de Play (web, APK directo): con botón de donación.
        create("web") {
            dimension = "distribucion"
        }
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildFeatures {
        viewBinding = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("com.google.android.material:material:1.12.0")

    testImplementation("junit:junit:4.13.2")
}
