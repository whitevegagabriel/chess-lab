import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.kotlin.serialization)
}

val chessBuildInfoDir = rootProject.layout.buildDirectory.dir("generated/chessBuildInfo")
tasks.configureEach {
  if (name.startsWith("compile") && name.contains("Kotlin", ignoreCase = true)) {
    dependsOn(rootProject.tasks.named("generateChessBuildInfo"))
  }
}

kotlin {
  jvmToolchain(21)

  jvm {
    compilerOptions {
      jvmTarget.set(JvmTarget.JVM_11)
    }
  }

  iosArm64()
  iosSimulatorArm64()

  @OptIn(ExperimentalWasmDsl::class)
  wasmJs {
    outputModuleName.set("shared-ui")
    browser()
  }

  sourceSets {
    commonMain {
      kotlin.srcDir("src/main/kotlin")
      kotlin.srcDir(chessBuildInfoDir)

      dependencies {
        api(project(":chess-domain"))
        api(compose.runtime)
        api(compose.foundation)
        api(compose.ui)
        api(libs.compose.cmp.material3)
        api(libs.compose.cmp.material.icons.extended)
        api(libs.lifecycle.viewmodel.compose.cmp)
        api(libs.kotlinx.coroutines.core)
        api(libs.kotlinx.serialization.json)
        api(libs.kchesslib)
      }
    }
  }
}
