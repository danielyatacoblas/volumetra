import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.danielyatacoblas.volumetra"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.danielyatacoblas.volumetra"
        minSdk = 31
        targetSdk = 37
        versionCode = 4
        versionName = "0.3.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            // Release ships arm64 only (NPU runtimes are arm64-only). Debug adds x86_64 for the emulator.
            abiFilters += "arm64-v8a"
        }
    }

    // Release signing: local.properties may point to a properties file OUTSIDE the repo
    // (volumetra.signingProperties=...) with storeFile, storePassword, keyAlias, keyPassword.
    // Without it (CI, other machines) release builds are signed with the debug key.
    val releaseSigning = signingPropertiesFile()?.let { file ->
        val props = Properties().apply { file.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile =
                File(props.getProperty("storeFile")).let { if (it.isAbsolute) it else File(file.parentFile, it.path) }
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            ndk { abiFilters += "x86_64" }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = releaseSigning ?: signingConfigs.getByName("debug")
        }
        create("benchmark") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles("benchmark-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        // Keep .so files uncompressed and page-aligned (16 KB page size support).
        jniLibs.useLegacyPackaging = false
    }

    androidResources {
        noCompress += "tflite"
        // Per-app language (Settings, API 33+): English (default resources) and Spanish.
        generateLocaleConfig = true
        localeFilters += listOf("en", "es")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkDependencies = true
        // arm64-only by design (NPU runtimes); x86_64 is added to debug for the emulator.
        disable += "ChromeOsAbiSupport"
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":feature:measure"))
    implementation(project(":feature:history"))
    implementation(project(":feature:debug-overlay"))
    implementation(project(":testing:fixtures"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.profileinstaller)
    implementation(libs.camerax.view)
    implementation(libs.arcore)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.truth)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}

// The app must never get network access: fail the build if a merged manifest asks for it.
androidComponents {
    onVariants { variant ->
        val suffix = variant.name.replaceFirstChar { it.uppercase() }
        val manifest = variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.MERGED_MANIFEST)
        val verify = tasks.register("verifyNoInternetPermission$suffix") {
            description = "Fails if the merged ${variant.name} manifest declares android.permission.INTERNET."
            group = "verification"
            inputs.file(manifest)
            doLast {
                val text = manifest.get().asFile.readText()
                check(!text.contains("android.permission.INTERNET")) { "INTERNET permission found in ${variant.name}" }
            }
        }
        tasks.matching { it.name == "assemble$suffix" || it.name == "check" }.configureEach { dependsOn(verify) }
    }
}

/** Path of the signing properties file named in local.properties, if it exists. */
fun signingPropertiesFile(): File? {
    val local = rootProject.file("local.properties").takeIf { it.exists() } ?: return null
    val path = Properties().apply { local.inputStream().use { load(it) } }
        .getProperty("volumetra.signingProperties") ?: return null
    return file(path).takeIf { it.exists() }
}
