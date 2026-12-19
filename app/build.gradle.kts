plugins {
    id("com.android.application")
}

android {
    namespace = "com.moh.mawaqithome"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.moh.mawaqithome"
        minSdk = 22          // Fire OS 6 = Android 7.1 (API 25)
        targetSdk = 28
        // Keep every release above the manually tested 2.1.208 build.
        // Use a stable offset so GitHub workflow run numbers cannot create a downgrade.
        val run = (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()
        val releaseNumber = 300 + run
        versionCode = releaseNumber
        versionName = "2.1.$releaseNumber"
    }

    // One fixed key for every build, so new APKs install OVER the old one and keep all settings.
    // The key is NOT in the repository: CI decodes it from GitHub Secrets into these variables.
    val ksFile: String? = System.getenv("KEYSTORE_FILE")
    val ksPass: String? = System.getenv("KEYSTORE_PASSWORD")
    signingConfigs {
        if (ksFile != null && ksPass != null) {
            create("mawaqit") {
                storeFile = file(ksFile)
                storePassword = ksPass
                keyAlias = "mawaqit"
                keyPassword = ksPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("mawaqit")
        }
        debug {
            signingConfig = signingConfigs.findByName("mawaqit")
        }
    }

    lint {
        // targetSdk 28 on purpose (Fire OS 6 / sideloaded app); the Play-Store rule does not apply
        checkReleaseBuilds = false
        abortOnError = false
        textReport = true
        textOutput = file("stdout")
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true      // java.util.Base64 & co. on Fire OS 6 (API 25)
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    // Talks to the device's own adb daemon (open hidden settings screens, sleep the device)
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")
    implementation("com.google.zxing:core:3.5.3")
}
