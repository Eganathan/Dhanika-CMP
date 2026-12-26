import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// Components with their own look, for any app. It must never depend on Dhanika: it moves to its own repository later.
// Nor on Material, in its public side and on Android, desktop and web. On iOS, Calf shows the system's alert
// and brings Material along inside; only Native.ios.kt touches Calf.
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    explicitApi()

    jvm("desktop") {
        compilerOptions { jvmTarget = JvmTarget.JVM_11 }
    }
    iosArm64()
    iosSimulatorArm64 {
        // Compose asks the app's Info.plist before it makes a view controller, as a sheet does. A test has none of its own.
        binaries.getTest("DEBUG").linkerOpts("-sectcreate", "__TEXT", "__info_plist", file("src/iosTest/Info.plist").absolutePath)
    }
    @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }
    android {
        namespace = "dev.eknath.components"
        compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt() } }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget = JvmTarget.JVM_11 }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.kotlinx.datetime) // for the calendar
        }
        iosMain.dependencies { implementation(libs.calf.ui) } // brings Material along on iOS
        commonTest.dependencies { implementation(libs.kotlin.test) }
        // Only for tests: it lets one draw a component on the desktop, then press and type in it.
        named("desktopTest") { dependencies { implementation(compose.desktop.currentOs) } }
    }
}
