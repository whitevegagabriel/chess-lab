plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  jvmToolchain(21)

  listOf(
    iosArm64(),
    iosSimulatorArm64(),
  ).forEach { target ->
    target.binaries.framework {
      baseName = "ChessLabShared"
      isStatic = true
    }
  }

  sourceSets {
    commonMain {
      // Single source of truth: compiles the exact same Compose UI, theme, and ViewModel
      // directory that :app (Android) and :desktopApp (Linux/Windows/macOS) compile.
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
  }
}
