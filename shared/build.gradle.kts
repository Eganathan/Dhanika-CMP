import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    jvm("desktop") {
        compilerOptions { jvmTarget = JvmTarget.JVM_11 }
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }
    android {
        namespace = "dev.eknath.dhanika.shared"
        compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt() } }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget = JvmTarget.JVM_11 }
        androidResources { enable = true }
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.designsystem)
            api(projects.widgetkit)
            api(projects.shortcuts)
            api(projects.reminders)
            implementation(projects.stateCompose)
            api(projects.state)
            implementation(projects.widgetkitEditor)
            implementation(projects.files)
            implementation(libs.compose.components.resources)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.navigation.compose)
            implementation(libs.navigation.event.compose)
            api(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.serialization.json)
            api(libs.kotlinx.datetime)
            api(libs.room.runtime)
            implementation(libs.sqlite.async)
        }
        // A browser has no files or native code, so it gets its own database driver.
        listOf(androidMain, named("desktopMain"), iosMain).forEach { it.dependencies { implementation(libs.sqlite.bundled) } }
        wasmJsMain.dependencies { implementation(projects.sqliteWebWorker) }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        named("desktopMain") {
            dependencies { implementation(libs.kotlinx.coroutines.swing) }
        }
    }
}

dependencies {
    listOf("kspAndroid", "kspDesktop", "kspIosArm64", "kspIosSimulatorArm64", "kspWasmJs").forEach { add(it, libs.room.compiler) }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}
