plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "eu.kanade.tachiyomi.animeextension.id.lk21movies"
    compileSdk = 36

    defaultConfig {
        applicationId = "eu.kanade.tachiyomi.animeextension.id.lk21movies"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "16.1"
    }

    val store = System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    signingConfigs {
        if (store != null) {
            create("release") {
                storeFile = file(store)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // Without your own keystore the APK is development-signed.
            signingConfig = signingConfigs.getByName(if (store != null) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets.getByName("main").java.srcDir("../core/src/main/kotlin")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // All provided by the host app at runtime.
    compileOnly("com.github.aniyomiorg:extensions-lib:16")
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib:2.2.0")
    compileOnly("com.squareup.okhttp3:okhttp:5.1.0")
    compileOnly("org.jsoup:jsoup:1.23.2")
    compileOnly("com.github.mihonapp:injekt:91edab2317")
    compileOnly("androidx.preference:preference-ktx:1.2.1")
}
