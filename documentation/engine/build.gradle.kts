plugins {
  alias(libs.plugins.kotlinMultiplatform)
}

repositories { mavenCentral() }

// The pattern code of the library itself, not a copy that can drift. Playback needs a device, so it stays out.
val patternCode by tasks.registering(Sync::class) {
  from("../../jindong-core/src/commonMain/kotlin")
  include("**/core/DurationExtensions.kt", "**/core/dsl/**", "**/core/element/**", "**/core/model/**")
  include("**/executor/HapticSegment.kt", "**/executor/MergeToSerial.kt", "**/executor/InsertFallRamps.kt")
  into(layout.buildDirectory.dir("patternCode"))
}

kotlin {
  js {
    outputModuleName = "jindong-engine"
    browser()
    useEsModules()
    binaries.library()
    generateTypeScriptDefinitions()
  }

  sourceSets {
    all { languageSettings.optIn("kotlin.js.ExperimentalJsExport") }
    commonMain { kotlin.srcDir(patternCode) }
  }
}
