import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  jvmToolchain(21)
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
  }
}

java {
  sourceCompatibility = JavaVersion.VERSION_11
  targetCompatibility = JavaVersion.VERSION_11
}

// Reuse the exact same bundled TTF fonts that Android ships in app/src/main/res/font/
val copySharedFonts by tasks.registering(Copy::class) {
  from(rootProject.file("app/src/main/res/font"))
  into(layout.buildDirectory.dir("generated-resources/font"))
  include("*.ttf")
}

tasks.named<ProcessResources>("processResources") {
  dependsOn(copySharedFonts)
  from(layout.buildDirectory.dir("generated-resources"))
}

// Optional directory populated by CI (e.g. -PstockfishBundleDir=...) containing the pinned
// platform Stockfish 17.1 executable (stockfish / stockfish.exe) so jpackage bundles it inside
// the native Linux/Windows installer and app-image.
val stockfishBundleDir: String? = providers.gradleProperty("stockfishBundleDir").orNull
  ?.takeIf { it.isNotBlank() && file(it).isDirectory }

val desktopPackageVersion: String = providers.gradleProperty("desktopVersion").orNull
  ?.removePrefix("v")
  ?.takeIf {
    it.matches(Regex("""\d+\.\d+\.\d+""")) &&
      (it.substringBefore('.').toIntOrNull() ?: 0) >= 1
  }
  ?: providers.gradleProperty("chessVersion").get()

dependencies {
  implementation(project(":chess-domain"))
  implementation(project(":shared-ui"))
  implementation(compose.desktop.currentOs)
  implementation(libs.compose.cmp.material3)
  implementation(libs.compose.cmp.material.icons.extended)
  implementation(libs.lifecycle.viewmodel.compose.cmp)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.swing)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kchesslib)
}

compose.desktop {
  application {
    mainClass = "com.example.desktop.MainKt"

    nativeDistributions {
      targetFormats(TargetFormat.Deb, TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Dmg)
      packageName = "ChessLab"
      packageVersion = desktopPackageVersion
      description = "Chess Lab — Analysis, Play vs Stockfish 17.1, and Blunder Drills"
      vendor = "Chess Lab"
      copyright = "© Chess Lab"

      modules(
        "java.base",
        "java.desktop",
        "java.logging",
        "java.management",
        "java.naming",
        "java.prefs",
        "jdk.unsupported",
      )

      if (stockfishBundleDir != null) {
        appResourcesRootDir.set(file(stockfishBundleDir))
      }

      linux {
        packageName = "chess-lab"
        debMaintainer = "maintainers@chesslab.local"
        menuGroup = "Games"
        shortcut = true
        appCategory = "Game"
        iconFile.set(project.file("packaging/icon.png"))
      }

      windows {
        menuGroup = "Chess Lab"
        shortcut = true
        perUserInstall = true
        dirChooser = true
        upgradeUuid = "9b2f7e4a-5c11-4f88-a7d3-2e6f1c9d0b54"
        iconFile.set(project.file("packaging/icon.ico"))
      }

      macOS {
        packageName = "ChessLab"
        bundleID = "com.aistudio.chess.knightlab.qzxvrm"
        appCategory = "public.app-category.board-games"
        iconFile.set(project.file("packaging/icon.icns"))
        signing {
          sign.set(false)
        }
      }
    }
  }
}
