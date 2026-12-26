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

/** Writes the version and the commit it was built from into the code, so that the app can show them. A + means there were changes that aren't in that commit. */
abstract class WriteVersion : DefaultTask() {
    @get:Input abstract val version: Property<String>
    @get:Input abstract val commit: Property<String>
    @get:OutputDirectory abstract val folder: DirectoryProperty

    @TaskAction
    fun write() = folder.file("AppVersion.kt").get().asFile.writeText(
        "package dev.eknath.dhanika\n\ninternal const val APP_VERSION = \"${version.get()}\"\ninternal const val APP_COMMIT = \"${commit.get()}\"\n"
    )
}

val writeVersion = tasks.register<WriteVersion>("writeVersion") {
    version = providers.fileContents(rootProject.layout.projectDirectory.file("version.properties")).asText.map { text ->
        text.lines().first { it.startsWith("MARKETING_VERSION=") }.substringAfter("=").trim()
    }
    commit = providers.exec {
        commandLine("git", "describe", "--always", "--exclude=*", "--dirty=+")
        isIgnoreExitValue = true // the code can also be built without git
    }.standardOutput.asText.map { it.trim() }
    folder = layout.buildDirectory.dir("generated/version")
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
        commonMain { kotlin.srcDir(writeVersion) }
        commonMain.dependencies {
            api(projects.designsystem)
            api(projects.widgetkit)
            api(projects.shortcuts)
            api(projects.reminders)
            implementation(projects.applock)
            implementation(projects.stateCompose)
            implementation(projects.find)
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
            implementation(libs.ktor.client.core)
        }
        listOf(androidMain, named("desktopMain")).forEach { it.dependencies { implementation(libs.ktor.client.okhttp) } }
        iosMain.dependencies { implementation(libs.ktor.client.darwin) }
        // A browser has no files or native code, so it gets its own database driver.
        listOf(androidMain, named("desktopMain"), iosMain).forEach { it.dependencies { implementation(libs.sqlite.bundled) } }
        wasmJsMain.dependencies { implementation(projects.sqliteWebWorker); implementation(libs.ktor.client.js) }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        named("desktopMain") {
            dependencies { implementation(libs.kotlinx.coroutines.swing) }
        }
        // Only for tests: it lets one draw a screen on the desktop, then press in it.
        named("desktopTest") { dependencies { implementation(compose.desktop.currentOs); implementation(libs.compose.uiTest) } }
    }
}

dependencies {
    listOf("kspAndroid", "kspDesktop", "kspIosArm64", "kspIosSimulatorArm64", "kspWasmJs").forEach { add(it, libs.room.compiler) }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}
