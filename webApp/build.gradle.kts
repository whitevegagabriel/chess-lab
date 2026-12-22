import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.kotlin.serialization)
}

val generatedWebResourcesDir = layout.buildDirectory.dir("generated-web-resources")

val copySharedWebFonts by tasks.registering(Copy::class) {
  from("../app/src/main/res/font") {
    include("*.ttf")
  }
  into(generatedWebResourcesDir.map { it.dir("font") })
}

val copySharedWebIcon by tasks.registering(Copy::class) {
  from("../desktopApp/src/main/resources/icon.png")
  into(generatedWebResourcesDir)
}

val copySharedEcoOpenings by tasks.registering(Copy::class) {
  from("../app/src/main/resources/openings/eco_openings.tsv")
  into(generatedWebResourcesDir.map { it.dir("openings") })
}

kotlin {
  jvmToolchain(21)

  @OptIn(ExperimentalWasmDsl::class)
  wasmJs {
    outputModuleName.set("chessLab")
    browser {
      commonWebpackConfig {
        outputFileName = "chessLab.js"
      }
    }
    binaries.executable()
  }

  sourceSets {
    commonMain {
      // Single source of truth: compiles the exact same Compose UI, theme, and ViewModel
      // directory used by :app (Android), :desktopApp (Linux/Windows/macOS), and :iosShared (iOS).
      kotlin.srcDir("../shared-ui/src/main/kotlin")

      dependencies {
        implementation(project(":chess-domain"))
        implementation(compose.runtime)
        implementation(compose.foundation)
        implementation(compose.ui)
        implementation(libs.compose.cmp.material3)
        implementation(libs.compose.cmp.material.icons.extended)
        implementation(libs.lifecycle.viewmodel.compose.cmp)
        implementation(libs.kotlinx.coroutines.core)
        implementation(libs.kotlinx.serialization.json)
        implementation(libs.kchesslib)
      }
    }
    val wasmJsMain by getting {
      resources.srcDir(generatedWebResourcesDir)
    }
  }
}

tasks.named("wasmJsProcessResources") {
  dependsOn(copySharedWebFonts, copySharedWebIcon, copySharedEcoOpenings)
}
