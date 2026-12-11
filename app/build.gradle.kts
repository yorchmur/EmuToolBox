import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.time.Year
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.aboutlibraries.android)
}

/**
 * Output of a git command run at configuration time, or null when git is missing, this is not a
 * repository, or the command fails. Runs through `providers.exec` so the configuration cache tracks it.
 */
fun gitOutput(vararg args: String): String? = runCatching {
    val result = providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }
    if (result.result.get().exitValue == 0) result.standardOutput.asText.get().trim() else null
}.getOrNull()

/** Year of the newest commit, shown on About as the year of last update; the build year if git can't say. */
val lastUpdateYear: Int = gitOutput("log", "-1", "--format=%cd", "--date=format:%Y")
    ?.takeIf { it.matches(Regex("\\d{4}")) }?.toInt()
    ?: Year.now().value

/** Short SHA of the commit the APK is built from, shown on About; "unknown" if git can't say. */
val gitCommit: String = gitOutput("rev-parse", "--short=7", "HEAD")
    ?.takeIf { it.matches(Regex("[0-9a-f]{7}")) }
    ?: "unknown"

/** Copies the repository's LICENSE into a generated res folder as `raw/emutoolbox_license.txt`. */
abstract class CopyLicenseTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val licenseFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val raw = outputDir.get().dir("raw").asFile
        raw.deleteRecursively()
        raw.mkdirs()
        licenseFile.get().asFile.copyTo(raw.resolve("emutoolbox_license.txt"), overwrite = true)
    }
}

/**
 * Release signing comes from the gitignored local.properties (`release.*` keys) or, failing that, from
 * the `RELEASE_*` environment variables. Without either, release builds are left unsigned.
 */
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

val releaseSigning: Map<String, String>? = run {
    fun value(key: String, env: String) = localProperties.getProperty("release.$key") ?: System.getenv(env)
    val values = mapOf(
        "storeFile" to value("storeFile", "RELEASE_STORE_FILE"),
        "storePassword" to value("storePassword", "RELEASE_STORE_PASSWORD"),
        "keyAlias" to value("keyAlias", "RELEASE_KEY_ALIAS"),
        "keyPassword" to value("keyPassword", "RELEASE_KEY_PASSWORD"),
    )
    if (values.values.all { !it.isNullOrBlank() }) values.mapValues { it.value!! } else null
}

/**
 * Client ID of the GitHub OAuth App used for device-flow sign-in (public, not a secret). Read from
 * local.properties, the `GITHUB_CLIENT_ID` environment variable or gradle.properties, in that order.
 * Blank disables sign-in.
 */
val githubClientId: String = run {
    val value = (
        localProperties.getProperty("github.clientId")
            ?: System.getenv("GITHUB_CLIENT_ID")
            ?: providers.gradleProperty("github.clientId").orNull
            ?: ""
        ).trim()
    require(value.matches(Regex("[A-Za-z0-9._-]*"))) { "github.clientId may contain only letters, digits, '.', '_' and '-'" }
    value
}

android {
    namespace = "com.emutoolbox"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.emutoolbox"
        minSdk = 29
        targetSdk = 37
        versionCode = 32
        versionName = "0.2.10"

        testInstrumentationRunner = "com.emutoolbox.HiltTestRunner"

        buildConfigField("String", "GITHUB_CLIENT_ID", "\"$githubClientId\"")
        buildConfigField("int", "LAST_UPDATE_YEAR", "$lastUpdateYear")
        buildConfigField("String", "GIT_COMMIT", "\"$gitCommit\"")
    }

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = file(releaseSigning.getValue("storeFile"))
                storePassword = releaseSigning.getValue("storePassword")
                keyAlias = releaseSigning.getValue("keyAlias")
                keyPassword = releaseSigning.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    // MigrationTestHelper reads the exported schemas from the test APK's assets.
    sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*.md")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// EmuToolBox's own GPL-3.0 text, read by the Licences screen. Copied from the root LICENSE so it can't drift.
androidComponents {
    onVariants { variant ->
        val copyLicense = tasks.register<CopyLicenseTask>("copy${variant.name.replaceFirstChar { it.uppercase() }}License") {
            licenseFile.set(rootProject.layout.projectDirectory.file("LICENSE"))
        }
        variant.sources.res?.addGeneratedSourceDirectory(copyLicense, CopyLicenseTask::outputDir)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.aboutlibraries.core)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.espresso.intents)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.turbine)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
