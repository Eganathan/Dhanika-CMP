import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(projects.shared)
    implementation(projects.widgetkit)
    implementation(projects.shortcuts)
    implementation(projects.reminders)
    implementation(libs.koin.android)
    implementation(libs.androidx.glance.appwidget)

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

// One version for every platform, in version.properties. The iOS app includes the same file, which is why its names are Xcode's.
val appVersion = Properties().apply { load(providers.fileContents(rootProject.layout.projectDirectory.file("version.properties")).asText.get().reader()) }

android {
    namespace = "dev.eknath.dhanika"
    compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt() } }

    defaultConfig {
        applicationId = "dev.eknath.dhanika"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // A release build gets its number from the release run (-PversionCode), so every upload to Google Play is higher than
        // the one before without anyone changing a file. Built on a laptop, it is the one in version.properties.
        versionCode = (providers.gradleProperty("versionCode").orNull ?: appVersion.getProperty("CURRENT_PROJECT_VERSION")).toInt()
        versionName = appVersion.getProperty("MARKETING_VERSION")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // The release key comes from the environment, so it is never in the repository. See .github/workflows/release.yml.
    val releaseKey = providers.environmentVariable("ANDROID_KEYSTORE_FILE").orNull
    signingConfigs {
        if (releaseKey != null) create("release") {
            storeFile = file(releaseKey)
            storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").get()
            keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").get()
        }
    }
    buildTypes {
        release {
            if (releaseKey != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // The names in the native code (SQLite), inside the AAB, so Google Play can show readable crashes and ANRs.
            ndk.debugSymbolLevel = "SYMBOL_TABLE"
        }
        // The speed of a release, installable with the debug key: for judging how smooth the app is.
        create("fast") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}
