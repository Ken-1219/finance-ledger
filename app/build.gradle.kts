import org.gradle.api.tasks.PathSensitivity
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.dependency.analysis)
}

// Empty when local.properties is missing (CI/CD builds)
val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties().apply {
    localPropertiesFile.takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.pennywiseai.tracker"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    defaultConfig {
        applicationId = "io.github.ken1219.ledger"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Single build (former F-Droid flavor): no Play libraries, everything unlocked.
        buildConfigField("boolean", "IS_FDROID_BUILD", "true")
        // ponytail: arm64 only (current phones); add x86_64 back to run on an emulator.
        ndk { abiFilters += "arm64-v8a" }

        // RSA public key from local.properties (empty for CI/CD builds)
        val rsaPublicKey = localProperties.getProperty("RSA_PUBLIC_KEY", "")
        buildConfigField("String", "RSA_PUBLIC_KEY", "\"$rsaPublicKey\"")
        // Cloudflare Worker that frees a license key's activation so it
        // can move to a new phone. Empty = "Move to this device" hidden.
        val licenseMoveUrl = localProperties.getProperty("LICENSE_MOVE_URL", "")
        buildConfigField("String", "LICENSE_MOVE_URL", "\"$licenseMoveUrl\"")
    }

    signingConfigs {
        if (localPropertiesFile.exists()) {
            create("release") {
                val keystorePath = localProperties.getProperty("RELEASE_STORE_FILE", "")
                if (keystorePath.isNotEmpty()) {
                    storeFile = file(keystorePath)
                    storePassword = localProperties.getProperty("RELEASE_STORE_PASSWORD", "")
                    keyAlias = localProperties.getProperty("RELEASE_KEY_ALIAS", "")
                    keyPassword = localProperties.getProperty("RELEASE_KEY_PASSWORD", "")
                }
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // en-XA / ar-XB pseudo-locales: untranslated (hardcoded) text stands
            // out as plain English, and RTL layout bugs show up without a translation.
            isPseudoLocalesEnabled = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            // Use release signing only if a keystore is configured in local.properties
            signingConfigs.findByName("release")?.takeIf { it.storeFile != null }?.let { signingConfig = it }

            // Include debug symbols for native crashes
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
    }
    // Lists every values-<lang>/ folder as a supported locale, so Android 13+
    // shows Ledger under System settings → App languages.
    androidResources {
        generateLocaleConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        resources {
            excludes += setOf(
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md",
                "META-INF/NOTICE.md",
                // BouncyCastle (via PDFBox) data files for post-quantum ciphers and X.509 path
                // review. R8 strips every class that reads them, so they were 4 MB of dead APK.
                "org/bouncycastle/**",
            )
        }
    }

    testOptions {
        unitTests {
            // Allow JVM unit tests to exercise code that touches android.util.Log
            // and other Android framework stubs without Robolectric.
            isReturnDefaultValues = true
        }
    }
    lint {
        // New errors fail the build; existing debt lives in the baseline.
        // Refresh it with ./gradlew :app:updateLintBaselineDebug.
        abortOnError = true
        baseline = file("lint-baseline.xml")
        checkReleaseBuilds = false
        // Version-bump nags go stale as releases ship, and for the root gradle/
        // files they record machine-specific paths in the baseline.
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable")
        // Crowdin fills translations after merge, so new strings ship untranslated.
        warning += "MissingTranslation"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // M3 Expressive (motionScheme, button shapes, LoadingIndicator, emphasized
        // type) is still @Experimental; the whole app is built on it.
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose_compiler_config.conf"))
    // Opt-in stability/skippability reports (docs/performance.md):
    // ./gradlew :app:compileReleaseKotlin -PcomposeReports=true
    if (providers.gradleProperty("composeReports").isPresent) {
        reportsDestination = layout.buildDirectory.dir("compose-reports")
        metricsDestination = layout.buildDirectory.dir("compose-metrics")
    }
}

// Coverage, advisory: only with -Pcoverage, so the normal build stays uninstrumented.
// ./gradlew -Pcoverage :app:koverXmlReportDebug. See docs/architecture.md.
// A bare -Pcoverage or -Pcoverage=true turns it on; -Pcoverage=false leaves it off.
if (providers.gradleProperty("coverage").map { it.isEmpty() || it.toBoolean() }.getOrElse(false)) {
    apply(plugin = "org.jetbrains.kotlinx.kover")
}

// Configure Room schema export
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Copy changelog from fastlane to generated assets for What's New dialog
val generatedAssetsDir = layout.buildDirectory.dir("generated/assets/changelog")

tasks.register<Copy>("copyChangelog") {
    val versionCode = android.defaultConfig.versionCode
    val changelogDir = rootProject.file("fastlane/metadata/android/en-US/changelogs")
    val changelogFile = file("$changelogDir/$versionCode.txt")
    val defaultFile = file("$changelogDir/default.txt")

    from(if (changelogFile.exists()) changelogFile else defaultFile)
    into(generatedAssetsDir)
    rename { "whats_new.txt" }
}

android.sourceSets["main"].assets.directories.add(generatedAssetsDir.get().asFile.path)

// named { } filters by name alone, so unlike matching { } it doesn't realize every task.
tasks.named { it.startsWith("merge") && it.contains("Assets") }.configureEach {
    dependsOn("copyChangelog")
}

// Dependency Analysis (buildHealth) reads the asset sources too.
tasks.named { it.startsWith("explodeAssetSource") }.configureEach {
    dependsOn("copyChangelog")
}

// Lint tasks also need to depend on copyChangelog since they analyze generated assets
tasks.named { it.contains("lint") || it.contains("Lint") }.configureEach {
    dependsOn("copyChangelog")
}

dependencies {
    // Local modules
    implementation(project(":parser-core"))
    implementation(project(":shared"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:exchangerates"))
    implementation(project(":feature:learnedcategories"))

    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    // Material Icons Extended
    implementation(libs.androidx.compose.material.icons.extended)

    // Splash Screen API
    implementation(libs.androidx.core.splashscreen)

    // Lifecycle and ViewModel
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Navigation
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    // Kotlin Serialization
    implementation(libs.kotlinx.serialization.json)


    // DataStore
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)

    // Biometric Authentication
    implementation(libs.androidx.biometric)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.sqlcipher.android) // SQLCipherDriver: encrypted database
    ksp(libs.androidx.room.compiler)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)

    // Hilt WorkManager integration
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)


    // LiteRT-LM >= 0.14 calls SendChannel.close$default as an interface static; only
    // coroutines >= 1.11.0 provides it (see the litertlm note in libs.versions.toml, #599).
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.androidx.room.testing)
    // A real SQLite for DAO queries on the JVM (MerchantSuggestionsTest); test-only, so the APK stays free of it.
    testImplementation(libs.androidx.sqlite.bundled.jvm)
    // Architecture guardrails (ArchitectureTest): parses app sources, test-only.
    testImplementation(libs.konsist)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    debugImplementation(libs.leakcanary.android)

    // Coil for image loading
    implementation(libs.coil.compose)
    // On-device QR for split-bill UPI requests (#346): pure-Java encoder, no Play services, no network.
    implementation(libs.zxing.core)

    // Haze blur effects
    implementation(libs.haze)
    implementation(libs.haze.blur)

    // Compose Charts
    implementation(libs.compose.charts)

    // OpenCSV for CSV export
    implementation(libs.opencsv)

    // PDFBox Android for PDF statement parsing
    implementation(libs.pdfbox.android)


    testImplementation(kotlin("test"))
}

android.sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")
// androidx.test asks for concurrent-futures 1.2.0, but AGP holds test classpaths to
// the app's runtime version (1.1.0, via Glance), so no androidTest resolves without
// this. Test-only: the app stays on 1.1.0.
// ponytail: hard-coded versions, drop this once Glance moves the app to 1.2.0.
configurations.matching { "AndroidTest" in it.name }.configureEach {
    resolutionStrategy.force(
        "androidx.concurrent:concurrent-futures:1.3.0",
        "androidx.concurrent:concurrent-futures-ktx:1.3.0",
    )
}
// StringPlaceholderParityTest reads res/ straight off disk, which Gradle can't
// infer. Without this the test task stays UP-TO-DATE when only translations
// change — i.e. for exactly the pull requests it exists to check.
tasks.withType<Test>().configureEach {
    inputs.dir(layout.projectDirectory.dir("src/main/res"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("androidResourcesForParityTest")
    // Both tests also read the feature modules (feature/*/src).
    inputs.files(rootProject.fileTree("feature") { include("*/src/**/res/**/*.xml", "*/src/*/java/**/*.kt", "*/src/*/kotlin/**/*.kt") })
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("featureSourcesForArchitectureAndParityTests")
    // Same for ArchitectureTest, which parses the Kotlin sources' imports. An
    // import edit doesn't always change the bytecode (swap one import line for
    // another), and then the compiled classes alone wouldn't re-run the test.
    inputs.files(fileTree("src") { include("*/java/**/*.kt", "*/kotlin/**/*.kt") })
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("kotlinSourcesForArchitectureTest")
    // PackageEdgeRatchetTest also reads core/* and its allowlist.
    inputs.files(rootProject.fileTree("core") { include("*/src/main/**/*.kt") })
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("coreSourcesForPackageEdgeRatchet")
    inputs.file(rootProject.layout.projectDirectory.file("config/architecture/package-edges.txt"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("packageEdgeAllowlist")
}
