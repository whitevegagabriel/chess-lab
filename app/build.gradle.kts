import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

tasks.configureEach {
  if (name.startsWith("compile") && name.contains("Kotlin", ignoreCase = true)) {
    dependsOn(rootProject.tasks.named("generateChessBuildInfo"))
  }
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.chess.knightlab.qzxvrm"
    minSdk = 26
    targetSdk = 36
    versionCode = 39 + rootProject.property("chessBuildNumber").toString().toInt()
    versionName = providers.gradleProperty("chessVersion").get()

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  androidResources {
    noCompress += "nnue"
  }
  sourceSets {
    getByName("main") {
      kotlin.directories.add("../shared-ui/src/main/kotlin")
      kotlin.directories.add(rootProject.layout.buildDirectory.dir("generated/chessBuildInfo").get().asFile.absolutePath)
    }
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

dependencies {
  implementation(project(":chess-domain"))
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.work.runtime.ktx)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // implementation(libs.firebase.firestore)
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kchesslib)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

abstract class EnsureStockfishNnueAssetsTask : DefaultTask() {
  @get:InputFile
  abstract val lockFile: RegularFileProperty

  @get:OutputFile
  abstract val bigNnueFile: RegularFileProperty

  @get:OutputFile
  abstract val smallNnueFile: RegularFileProperty

  @TaskAction
  fun ensureAssets() {
    val lockValues = lockFile.get().asFile.readLines()
      .map { it.trim() }
      .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
      .associate { line ->
        val idx = line.indexOf('=')
        line.substring(0, idx).trim() to line.substring(idx + 1).trim()
      }

    val targets = listOf(
      Triple(
        lockValues["BIG_NNUE_FILENAME"] ?: error("Missing BIG_NNUE_FILENAME in stockfish_build.lock"),
        lockValues["BIG_NNUE_SHA256"] ?: error("Missing BIG_NNUE_SHA256 in stockfish_build.lock"),
        bigNnueFile.get().asFile,
      ),
      Triple(
        lockValues["SMALL_NNUE_FILENAME"] ?: error("Missing SMALL_NNUE_FILENAME in stockfish_build.lock"),
        lockValues["SMALL_NNUE_SHA256"] ?: error("Missing SMALL_NNUE_SHA256 in stockfish_build.lock"),
        smallNnueFile.get().asFile,
      ),
    )

    for ((filename, expectedSha, dest) in targets) {
      if (dest.isFile && sha256Hex(dest).equals(expectedSha, ignoreCase = true)) {
        continue
      }
      dest.parentFile?.mkdirs()
      val tmp = File(dest.parentFile, "$filename.tmp")
      val url = "https://tests.stockfishchess.org/api/nn/$filename"
      logger.lifecycle("Downloading missing NNUE asset $filename from $url ...")
      try {
        downloadWithRedirects(url, tmp)
        val actualSha = sha256Hex(tmp)
        if (!actualSha.equals(expectedSha, ignoreCase = true)) {
          tmp.delete()
          throw GradleException(
            "SHA-256 mismatch for $filename (expected $expectedSha, got $actualSha)",
          )
        }
        Files.move(
          tmp.toPath(),
          dest.toPath(),
          StandardCopyOption.REPLACE_EXISTING,
        )
        logger.lifecycle("[ok] Verified $filename ($actualSha)")
      } catch (e: Exception) {
        tmp.delete()
        throw GradleException(
          "Failed to fetch required Stockfish NNUE asset '$filename' from $url: ${e.message}",
          e,
        )
      }
    }
  }

  private fun downloadWithRedirects(initialUrl: String, destination: File) {
    var currentUrl = initialUrl
    repeat(8) {
      val conn = URI(currentUrl).toURL().openConnection() as HttpURLConnection
      conn.instanceFollowRedirects = false
      conn.connectTimeout = 30_000
      conn.readTimeout = 120_000
      val code = conn.responseCode
      if (code in 300..399) {
        val location = conn.getHeaderField("Location")
          ?: throw IOException("Redirect ($code) without Location header from $currentUrl")
        conn.disconnect()
        currentUrl = URI(currentUrl).resolve(location).toString()
      } else if (code == 200) {
        try {
          conn.inputStream.use { input ->
            destination.outputStream().use { output ->
              input.copyTo(output, bufferSize = 64 * 1024)
            }
          }
        } finally {
          conn.disconnect()
        }
        return
      } else {
        conn.disconnect()
        throw IOException("HTTP $code downloading $currentUrl")
      }
    }
    throw IOException("Too many redirects downloading $initialUrl")
  }

  private fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    file.inputStream().use { input ->
      while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        digest.update(buffer, 0, read)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }
}

val ensureStockfishNnueAssets = tasks.register<EnsureStockfishNnueAssetsTask>("ensureStockfishNnueAssets") {
  group = "build setup"
  description = "Downloads and SHA-256-verifies any missing Stockfish dual-net NNUE assets from stockfish_build.lock."
  lockFile.set(layout.projectDirectory.file("src/main/cpp/stockfish_build.lock"))
  bigNnueFile.set(layout.projectDirectory.file("src/main/assets/nn-1c0000000000.nnue"))
  smallNnueFile.set(layout.projectDirectory.file("src/main/assets/nn-37f18f62d772.nnue"))
}

tasks.named("preBuild") {
  dependsOn(ensureStockfishNnueAssets)
}
