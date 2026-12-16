import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// The SQLite worker that the androidx web driver needs and does not ship, so Room works in a browser. For any app.
plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    explicitApi()

    @OptIn(ExperimentalWasmDsl::class) wasmJs { browser() }

    sourceSets {
        wasmJsMain.dependencies {
            api(libs.sqlite.web)
            implementation(libs.kotlinx.browser)
            implementation(npm("sqlite-opfs-worker", file("worker")))
        }
    }
}
