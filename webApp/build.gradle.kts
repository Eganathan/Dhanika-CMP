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
        // The page is not copied anew when nothing changed, so the lines of the build before are taken out first.
        val before = page.readText().replace(Regex("\\n *<link rel=\"preload\"[^>]*>"), "")
        check(marker.containsMatchIn(before)) { "index.html has no preload marker" }
        // The marker stays above the lines, for the next build.
        page.writeText(before.replace(marker) { (listOf(it.value) + links).joinToString("\n    ") })
    }
}
tasks.matching { it.name == "wasmJsBrowserDistribution" }.configureEach { finalizedBy(preloadWasm) }

// version.txt says which build is published. An app left open reads it and compares it with its own (NewVersion.kt),
// so it is taken from the code that shared's writeVersion put into this build.
val publishVersion = tasks.register("publishVersion") {
    val code = rootProject.layout.projectDirectory.file("shared/build/generated/version/AppVersion.kt")
    val folder = layout.buildDirectory.dir("dist/wasmJs/productionExecutable")
    doLast {
        val made = code.asFile.readText()
        fun value(name: String) = checkNotNull(Regex("$name = \"(.*)\"").find(made)) { "AppVersion.kt has no $name" }.groupValues[1]
        folder.get().asFile.resolve("version.txt").writeText("${value("APP_VERSION")} ${value("APP_COMMIT")}".trim())
    }
}
tasks.matching { it.name == "wasmJsBrowserDistribution" }.configureEach { finalizedBy(publishVersion) }
