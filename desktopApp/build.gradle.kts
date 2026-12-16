import java.util.Properties
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_11 }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

dependencies {
    implementation(projects.shared)
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
}

// One version for every platform, in version.properties. The iOS app includes the same file, which is why its names are Xcode's.
val appVersion = Properties().apply { load(providers.fileContents(rootProject.layout.projectDirectory.file("version.properties")).asText.get().reader()) }

compose.desktop {
    application {
        mainClass = "dev.eknath.dhanika.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Pkg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Dhanika"
            packageVersion = appVersion.getProperty("MARKETING_VERSION")
            modules("java.sql", "java.naming", "jdk.unsupported", "jdk.crypto.ec")
            macOS {
                bundleID = "dev.eknath.dhanika"
                iconFile = file("icons/logo.icns")
            }
            linux { iconFile = file("src/main/resources/logo.png") }
        }
    }
}
