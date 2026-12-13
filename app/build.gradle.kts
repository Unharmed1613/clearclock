import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "de.privat.uhr"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        // Store-Paketname; die Kotlin-Pakete (namespace) bleiben de.privat.uhr.
        applicationId = "eu.clearclock.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "1.3"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Google Play expects this key for uploads too, so the bundle and the APK share it.
        // Key and password stay local and out of Git. Without them release builds are left unsigned.
        val releaseProps = rootProject.file("keystore/app-signing.properties")
        if (releaseProps.exists()) {
            val p = Properties()
            releaseProps.inputStream().use { p.load(it) }
            create("release") {
                storeFile = rootProject.file(p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("debug") }
        release {
            signingConfig = signingConfigs.findByName("release")
            // R8 shrinks and obfuscates; the mapping file ends up inside the app bundle.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    testOptions { unitTests.isReturnDefaultValues = true }
}

ksp {
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}

// Copy the finished APK back into the project folder (apk/clearclock-debug.apk).
val copyApk = tasks.register<Copy>("copyApk") {
    from(layout.buildDirectory.dir("outputs/apk/debug")) { include("*.apk") }
    into(rootProject.layout.projectDirectory.dir("apk"))
    rename { "clearclock-debug.apk" }
}
tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(copyApk) }

// APK for the website (apk/clearclock-release.apk).
val copyReleaseApk = tasks.register<Copy>("copyReleaseApk") {
    from(layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk") }
    into(rootProject.layout.projectDirectory.dir("apk"))
    rename { "clearclock-release.apk" }
}
tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(copyReleaseApk) }

// Place the Play Store app bundle next to the APKs.
val copyReleaseBundle = tasks.register<Copy>("copyReleaseBundle") {
    from(layout.buildDirectory.dir("outputs/bundle/release")) { include("*.aab") }
    into(rootProject.layout.projectDirectory.dir("apk"))
    rename { "clearclock-release.aab" }
}
tasks.matching { it.name == "bundleRelease" }.configureEach { finalizedBy(copyReleaseBundle) }
