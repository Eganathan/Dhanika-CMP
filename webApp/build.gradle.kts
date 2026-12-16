import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class) wasmJs {
        outputModuleName = "dhanika"
        browser { commonWebpackConfig { outputFileName = "dhanika.js" } }
        binaries.executable()
    }

    sourceSets {
        wasmJsMain.dependencies {
            implementation(projects.shared)
            implementation(libs.compose.ui)
            implementation(libs.kotlinx.browser)
        }
    }
}
