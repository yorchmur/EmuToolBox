import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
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
        versionCode = 25
        versionName = "0.2.3"

        testInstrumentationRunner = "com.emutoolbox.HiltTestRunner"

        buildConfigField("String", "GITHUB_CLIENT_ID", "\"$githubClientId\"")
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
