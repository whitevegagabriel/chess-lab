plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  jvmToolchain(21)

  jvm {
    compilerOptions {
      jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
  }

  iosArm64()
  iosSimulatorArm64()

  @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
  wasmJs {
    outputModuleName.set("chess-domain")
    browser()
  }

  sourceSets {
    commonMain.dependencies {
      api(libs.kchesslib)
      api(libs.kotlinx.coroutines.core)
      api(libs.kotlinx.serialization.json)
    }
    jvmTest.dependencies {
      implementation(libs.junit)
      implementation(libs.kotlinx.coroutines.test)
    }
  }
}
