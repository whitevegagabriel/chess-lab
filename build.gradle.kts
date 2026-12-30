import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsPlugin

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.jvm) apply false
  alias(libs.plugins.kotlin.multiplatform) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.compose.multiplatform) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

val chessVersion = providers.gradleProperty("chessVersion").get()
require(chessVersion.matches(Regex("""\d+\.\d+\.\d+"""))) { "chessVersion must be X.Y.Z" }
val chessBuildNumber = providers.environmentVariable("CHESS_BUILD_NUMBER").orNull?.toIntOrNull()
  ?: runCatching {
    providers.exec {
      commandLine("git", "rev-list", "--first-parent", "--count", "HEAD")
    }.standardOutput.asText.get().trim().toInt()
  }.getOrDefault(0)
val chessCommit = providers.environmentVariable("CHESS_COMMIT_SHA").orNull
  ?: runCatching {
    providers.exec { commandLine("git", "rev-parse", "--short=12", "HEAD") }.standardOutput.asText.get().trim()
  }.getOrDefault("unknown")
require(chessCommit.matches(Regex("[0-9a-fA-F]{7,40}|unknown"))) { "Invalid CHESS_COMMIT_SHA" }
extra["chessBuildNumber"] = chessBuildNumber
val buildInfoFile = layout.buildDirectory.file("generated/chessBuildInfo/com/example/chess/BuildInfo.kt")
val xcodeConfigFile = layout.buildDirectory.file("generated/chessVersion.xcconfig")
tasks.register("generateChessBuildInfo") {
  inputs.property("version", chessVersion)
  inputs.property("number", chessBuildNumber)
  inputs.property("commit", chessCommit)
  outputs.file(buildInfoFile)
  outputs.file(xcodeConfigFile)
  val output = buildInfoFile
  val version = chessVersion
  val number = chessBuildNumber
  val commit = chessCommit
  val xcodeConfig = xcodeConfigFile
  doLast {
    output.get().asFile.apply {
      parentFile.mkdirs()
      writeText("""
        package com.example.chess
        object BuildInfo {
          const val version = "$version"
          const val buildNumber = $number
          const val commit = "$commit"
          const val displayVersion = "$version.$number"
        }
      """.trimIndent())
    }
    xcodeConfig.get().asFile.apply {
      parentFile.mkdirs()
      writeText("MARKETING_VERSION = $version\nCURRENT_PROJECT_VERSION = ${39 + number}\n")
    }
  }
}

allprojects {
  plugins.withType<WasmNodeJsPlugin> {
    the<WasmNodeJsEnvSpec>().apply {
      version.set("22.24.0")
    }
  }
}

val wasmRootPackageJsonFile = layout.buildDirectory.file("wasm/package.json")
tasks.matching { it.name == "wasmRootPackageJson" }.configureEach {
  val targetFile = wasmRootPackageJsonFile
  doLast {
    val rootPkg = targetFile.get().asFile
    if (rootPkg.isFile) {
      val updated = rootPkg.readText().replace(Regex(""""name"\s*:\s*"[^"]+""""), """"name": "chess-lab"""")
      rootPkg.writeText(updated)
    }
  }
}

tasks.register<Exec>("verifyStockfishBinaries") {
  group = "verification"
  description = "Verifies Android dual-net libstockfish.so binaries, NNUE asset SHA-256s, JNI symbols, 16KB alignment, and build manifest."
  workingDir = rootDir
  commandLine("bash", "app/src/main/cpp/build_android_all.sh", "--verify-only")
}

tasks.register<Exec>("rebuildStockfish") {
  group = "build"
  description = "Rebuilds Android unpatched dual-net libstockfish.so binaries reproducibly from stockfish_build.lock (use -PforceStockfish=true, -PstockfishAbis=...)."
  workingDir = rootDir
  val args = mutableListOf("bash", "app/src/main/cpp/build_android_all.sh")
  if (providers.gradleProperty("forceStockfish").orNull == "true") {
    args.add("--force")
  }
  providers.gradleProperty("stockfishAbis").orNull?.takeIf { it.isNotBlank() }?.let {
    args.add("--abis")
    args.add(it)
  }
  commandLine(args)
}
