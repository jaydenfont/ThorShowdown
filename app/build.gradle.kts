plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
}

/** Environment variables that carry the release signing key (see context/design/release.md). */
enum class ReleaseSigningEnv(
    val variable: String,
) {
    KeystorePath("RELEASE_KEYSTORE_PATH"),
    KeystorePassword("RELEASE_KEYSTORE_PASSWORD"),
    KeyAlias("RELEASE_KEY_ALIAS"),
    KeyPassword("RELEASE_KEY_PASSWORD"),
}

/** The signing key's settings, or null when any variable is unset: then release builds stay unsigned. */
val releaseSigning: Map<ReleaseSigningEnv, String>? =
    ReleaseSigningEnv.entries
        .associateWith { providers.environmentVariable(it.variable).orNull }
        .takeIf { settings -> settings.values.none { it.isNullOrEmpty() } }
        ?.mapValues { (_, value) -> requireNotNull(value) }

val releaseSigningConfigName = "release"

android {
    namespace = "com.example.thorshowdown"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.jaydenfont.thorshowdown"
        minSdk = 33
        targetSdk = 37
        versionCode = 3
        versionName = "0.1.0-alpha.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        releaseSigning?.let { settings ->
            create(releaseSigningConfigName) {
                storeFile = file(settings.getValue(ReleaseSigningEnv.KeystorePath))
                storePassword = settings.getValue(ReleaseSigningEnv.KeystorePassword)
                keyAlias = settings.getValue(ReleaseSigningEnv.KeyAlias)
                keyPassword = settings.getValue(ReleaseSigningEnv.KeyPassword)
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName(releaseSigningConfigName)
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    // The workflow (QA) tests live under src/e2e so review tools that sort files by path count them as tests
    // (#41); they still build and run as instrumented tests.
    sourceSets {
        getByName("androidTest") {
            kotlin.directories.add("src/e2e/kotlin")
            assets.directories.add("src/e2e/assets")
        }
    }
}

dependencies {
    implementation(project(":showdown-client"))
    implementation(project(":teams"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.webkit)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(testFixtures(project(":showdown-client")))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(testFixtures(project(":showdown-client")))
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// Unit tests read these from the source tree, so a change to them alone must run the tests again.
tasks.withType<Test>().configureEach {
    inputs
        .files("src/main/res/values/strings.xml", fileTree("src/main/assets/data"))
        .withPropertyName("filesReadByTests")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

/** Prints the app's versionName, so the release workflow can check that the tag matches it. */
tasks.register("printVersionName") {
    val versionName = requireNotNull(android.defaultConfig.versionName)
    doLast { println(versionName) }
}
