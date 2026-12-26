/*
 * Copyright (C) 2026 compose-jindong
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import kotlinx.validation.ExperimentalBCVApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.vanniktech.mavenPublish)
  alias(libs.plugins.kotest)
  alias(libs.plugins.ksp)
  alias(libs.plugins.binaryCompatibilityValidator)
  alias(libs.plugins.kover)
}

apiValidation {
  nonPublicMarkers.add("io.github.compose.jindong.core.InternalJindongApi")
  @OptIn(ExperimentalBCVApi::class)
  klib {
    enabled = true
  }
}

group = "io.github.compose-jindong"
version = "2.0.0-SNAPSHOT"

kotlin {
  androidLibrary {
    namespace = "io.github.compose.jindong.core"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    minSdk = libs.versions.android.minSdk.get().toInt()

    compilations.configureEach {
      compileTaskProvider.configure {
        compilerOptions {
          jvmTarget.set(JvmTarget.JVM_17)
        }
      }
    }

    withHostTest {
      isIncludeAndroidResources = true
    }
  }
  iosX64()
  iosArm64()
  iosSimulatorArm64()

  sourceSets {
    all {
      languageSettings.optIn("io.github.compose.jindong.core.InternalJindongApi")
    }

    commonMain.dependencies {
      implementation(libs.kotlinx.coroutines.core)
    }

    androidMain.dependencies {
      implementation(libs.androidx.annotation)
    }

    commonTest.dependencies {
      implementation(libs.kotest.framework.engine)
      implementation(libs.kotest.assertions.core)
      implementation(libs.kotest.property)
      implementation(libs.kotlinx.coroutines.test)
    }

    commonTest.configure {
      // Kotlin emitted by the Figma plugin's code generator; see figma-plugin/README.md.
      kotlin.srcDir(rootProject.file("figma-plugin/golden/core"))
    }

    named("androidHostTest").dependencies {
        implementation(libs.robolectric)
        implementation(libs.androidx.test.core)
        implementation(libs.androidx.test.runner)
        implementation(libs.kotest.assertions.core)
        implementation(libs.kotest.runner.junit5)
        // JUnit4 Robolectric tests run under the JUnit Platform via the vintage engine.
        runtimeOnly(libs.junit.vintage.engine)
      }
  }
}

mavenPublishing {
  publishToMavenCentral()

  signAllPublications()

  coordinates(group.toString(), "jindong-core", version.toString())

  pom {
    name = "Jindong Core"
    description = "Core module for Jindong - Declarative Haptic Feedback Library for Kotlin Multiplatform"
    inceptionYear = "2026"
    url = "https://github.com/compose-jindong/jindong"
    licenses {
      license {
        name = "Apache-2.0"
        url = "https://www.apache.org/licenses/LICENSE-2.0"
      }
    }
    developers {
      developer {
        id = "l2hyunwoo"
        name = "Hyunwoo Lee"
      }
      developer {
        id = "wisemuji"
        name = "Suhyeon Kim"
      }
    }
    scm {
      url = "https://github.com/compose-jindong/jindong"
      connection = "scm:git:git://github.com/compose-jindong/jindong.git"
      developerConnection = "scm:git:ssh://github.com/compose-jindong/jindong.git"
    }
  }
}

tasks.withType<Test>().configureEach {
  useJUnitPlatform()
}

kover {
  reports {
    total {
      html {
        onCheck = true
      }
      xml {
        onCheck = true
      }
    }
  }
}
