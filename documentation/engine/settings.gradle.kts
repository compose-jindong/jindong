// A build of its own, so that the documentation needs neither the Android SDK nor Xcode.
pluginManagement {
  repositories {
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  versionCatalogs {
    create("libs") { from(files("../../gradle/libs.versions.toml")) }
  }
}

rootProject.name = "jindong-docs-engine"
