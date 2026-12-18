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

// The browser fetches dhanika.js and its WebAssembly as soon as it reads the page, side by side, instead of one after
// another once start.js has run. Their names change with each build, so the build writes the lines. SQLite's WebAssembly
// is left out: the database worker loads it, and a preload in the page can't help a worker.
val preloadWasm = tasks.register("preloadWasm") {
    val folder = layout.buildDirectory.dir("dist/wasmJs/productionExecutable")
    doLast {
        val dist = folder.get().asFile
        val app = dist.resolve("dhanika.js").readText()
        val wasm = dist.listFiles { file -> file.extension == "wasm" }.orEmpty().map { it.name }.filter { it in app }.sorted()
        val links = listOf("<link rel=\"preload\" href=\"dhanika.js\" as=\"script\">") +
            wasm.map { "<link rel=\"preload\" href=\"$it\" as=\"fetch\" type=\"application/wasm\" crossorigin>" }
        val page = dist.resolve("index.html")
        val marker = Regex("<!-- preload:.*?-->")
        check(marker.containsMatchIn(page.readText())) { "index.html has no preload marker" }
        page.writeText(page.readText().replace(marker, links.joinToString("\n    ")))
    }
}
tasks.matching { it.name == "wasmJsBrowserDistribution" }.configureEach { finalizedBy(preloadWasm) }
