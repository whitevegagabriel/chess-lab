plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.serialization)
  application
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

application {
  mainClass.set("com.example.chess.cli.AnalyzerCliKt")
}

dependencies {
  implementation(project(":chess-domain"))
}

tasks.named<JavaExec>("run") {
  workingDir = rootProject.projectDir
}
