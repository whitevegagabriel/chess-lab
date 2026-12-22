pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
  repositories {
    google()
    mavenCentral()
    ivy("https://nodejs.org/dist") {
      name = "Node Distributions at https://nodejs.org/dist"
      patternLayout { artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]") }
      metadataSources { artifact() }
      content { includeModule("org.nodejs", "node") }
    }
    ivy("https://github.com/yarnpkg/yarn/releases/download") {
      name = "Yarn Distributions at https://github.com/yarnpkg/yarn/releases/download"
      patternLayout { artifact("v[revision]/[artifact](-v[revision]).[ext]") }
      metadataSources { artifact() }
      content { includeModule("com.yarnpkg", "yarn") }
    }
    ivy("https://github.com/WebAssembly/binaryen/releases/download") {
      name = "Binaryen Distributions at https://github.com/WebAssembly/binaryen/releases/download"
      patternLayout { artifact("version_[revision]/[module]-version_[revision]-[classifier].[ext]") }
      metadataSources { artifact() }
      content { includeModule("com.github.webassembly", "binaryen") }
    }
  }
}

rootProject.name = "Chess Lab"

include(":app", ":chess-domain", ":shared-ui", ":analyzer-cli", ":desktopApp", ":iosShared", ":webApp")
