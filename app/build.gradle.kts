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
        // Keys and passwords stay local and out of Git. Without them the APK is left unsigned.
        fun createFrom(name: String, propertiesPath: String) {
            val file = rootProject.file(propertiesPath)
            if (!file.exists()) return
            val p = Properties()
            file.inputStream().use { p.load(it) }
            create(name) {
                storeFile = rootProject.file(p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
        createFrom("release", "keystore.properties")
        createFrom("appSigning", "keystore/app-signing.properties")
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
        // The release build, signed with the app signing key that Google Play also uses.
        // Only this APK can be swapped with the Play version without reinstalling.
        create("website") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.findByName("appSigning")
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

val copyReleaseApk = tasks.register<Copy>("copyReleaseApk") {
    from(layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk") }
    into(rootProject.layout.projectDirectory.dir("apk"))
    rename { "clearclock-release.apk" }
}
tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(copyReleaseApk) }

// APK for the website (apk/clearclock-website.apk).
val copyWebsiteApk = tasks.register<Copy>("copyWebsiteApk") {
    from(layout.buildDirectory.dir("outputs/apk/website")) { include("*.apk") }
    into(rootProject.layout.projectDirectory.dir("apk"))
    rename { "clearclock-website.apk" }
}
tasks.matching { it.name == "assembleWebsite" }.configureEach { finalizedBy(copyWebsiteApk) }

// Place the Play Store app bundle next to the APKs.
val copyReleaseBundle = tasks.register<Copy>("copyReleaseBundle") {
    from(layout.buildDirectory.dir("outputs/bundle/release")) { include("*.aab") }
    into(rootProject.layout.projectDirectory.dir("apk"))
    rename { "clearclock-release.aab" }
}
tasks.matching { it.name == "bundleRelease" }.configureEach { finalizedBy(copyReleaseBundle) }
