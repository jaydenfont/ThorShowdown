plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

// The QA runner and report live under src/e2e so review tools that sort files by path count them as tests (#41).
sourceSets {
    main {
        kotlin.srcDir("src/e2e/kotlin")
        resources.srcDir("src/e2e/resources")
    }
}

application {
    mainClass.set("com.example.thorshowdown.tools.GenerateMoveDataKt")
}

/**
 * Regenerates the app's bundled move, type, item and ability data from Showdown's published data (needs network).
 * Run by hand after new moves are released; never part of the build or CI.
 */
tasks.register<JavaExec>("generateMoveData") {
    description = "Downloads Showdown's data and writes moves.json, types.json, items.json and abilities.json to app/src/main/assets/data."
    group = "tools"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set(application.mainClass)
    args(rootProject.file("app/src/main/assets/data").absolutePath)
}

/** The Android SDK's adb: `sdk.dir` from local.properties, else ANDROID_HOME. */
fun adbPath(): String {
    val localProperties = rootProject.file("local.properties")
    val sdkDir =
        localProperties
            .takeIf { it.exists() }
            ?.readLines()
            ?.firstOrNull { it.startsWith("sdk.dir=") }
            ?.substringAfter("=")
            ?.replace("\\:", ":")
            ?.replace("\\\\", "\\")
            ?: System.getenv("ANDROID_HOME")
            ?: error("Set sdk.dir in local.properties or ANDROID_HOME")
    return File(sdkDir, "platform-tools/adb").absolutePath
}

/**
 * Runs the emulator workflow scenarios (one per spec in e2e/qa/scenarios) with screenshots, video and log checks,
 * and writes qa-runs/<timestamp>/report.html. Emulator only; never part of the build or CI.
 * Options: -Pscenarios=Login,BattleTurn (default all), -Pserial=emulator-5554.
 * A real device (the Thor) needs both -Pserial=<its serial> and -PallowDevice=true.
 */
tasks.register<JavaExec>("qaRun") {
    description = "Runs the workflow scenarios on the emulator and writes a QA report."
    group = "verification"
    dependsOn(":app:installDebug", ":app:installDebugAndroidTest")
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.example.thorshowdown.tools.qa.QaRunMainKt")
    // Plain values and providers only: the configuration cache can't keep references to the script.
    val root = rootProject.projectDir
    val adb = adbPath()
    val serial = providers.gradleProperty("serial").orElse("emulator-5554")
    val scenarios = providers.gradleProperty("scenarios").orElse("")
    val allowDevice = providers.gradleProperty("allowDevice").orElse("false")
    val commit =
        providers
            .exec { commandLine("git", "rev-parse", "--short", "HEAD") }
            .standardOutput.asText
            .map { it.trim() }
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "adb=$adb",
                "serial=${serial.get()}",
                "allowDevice=${allowDevice.get()}",
                "specs=${File(root, "e2e/qa/scenarios")}",
                "runs=${File(root, "qa-runs")}",
                "canaries=${File(root, "app/src/e2e/kotlin/com/example/thorshowdown/qa/Canaries.kt")}",
                "commit=${commit.get()}",
                "scenarios=${scenarios.get()}",
            )
        },
    )
}

/** Re-renders a run's report after the QA agent writes review.json: -PrunDir=qa-runs/<timestamp>. */
tasks.register<JavaExec>("qaReport") {
    description = "Re-renders a QA run's HTML report, merging review.json."
    group = "verification"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.example.thorshowdown.tools.qa.QaReportMainKt")
    val root = rootProject.projectDir
    val runDir = providers.gradleProperty("runDir")
    argumentProviders.add(CommandLineArgumentProvider { listOf(File(root, runDir.get()).absolutePath) })
}

/**
 * Finds the release that a new release's notes start from, for .github/workflows/release.yml (context/design/release.md).
 * -Ptag=<new tag> -PpublishedTags=<file with one tag per line> -PenvFile=<file to add NOTES_START_TAG to>.
 */
tasks.register<JavaExec>("findReleaseNotesStart") {
    description = "Finds the release that a new release's notes start from. Publishes nothing."
    group = "tools"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.example.thorshowdown.tools.release.FindReleaseNotesStartKt")
    val root = rootProject.projectDir
    val tag = providers.gradleProperty("tag")
    val publishedTags = providers.gradleProperty("publishedTags")
    val envFile = providers.gradleProperty("envFile")
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOf(tag.get(), root.resolve(publishedTags.get()).path, root.resolve(envFile.get()).path)
        },
    )
}

dependencies {
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
