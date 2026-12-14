import java.io.InputStream
import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing material lives in keystore.properties, which is git-ignored: the keystore and
// its passwords never enter the repository. CI writes the same file from repository secrets.
// Without it the release build is simply unsigned, so a fresh clone still compiles.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.diy.paymenttracker"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.diy.paymenttracker"
        minSdk = 26
        targetSdk = 36
        // Release tags drive the version: CI passes -PversionName/-PversionCode from the tag so
        // every Obtainium update carries a higher versionCode. Local builds keep the fallback.
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = (findProperty("versionName") as String?) ?: "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources.excludes += setOf(
            "META-INF/AL2.0",
            "META-INF/LGPL2.1",
            "META-INF/LICENSE.md",
            "META-INF/LICENSE-notice.md",
        )
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Robolectric reads its android-all runtime from `~/.m2`, and this machine's home directory
// contains a space, which Robolectric mis-encodes as %20. Stage the runtime in the project's
// own (space-free) build directory and point Robolectric at it.
val robolectricRuntimeVersion = "15-robolectric-14663667-2-i7"
val robolectricRuntimeDir = rootProject.layout.buildDirectory.dir("robolectric-dependencies")

val prepareRobolectricRuntime by tasks.registering {
    val targetDir = robolectricRuntimeDir
    val version = robolectricRuntimeVersion
    outputs.dir(targetDir)
    doLast {
        val directory = targetDir.get().asFile
        directory.mkdirs()
        val jarName = "android-all-instrumented-$version.jar"
        val target = File(directory, jarName)
        if (target.exists()) return@doLast
        val cached = File(
            System.getProperty("user.home"),
            ".m2/repository/org/robolectric/android-all-instrumented/$version/$jarName",
        )
        if (cached.exists()) {
            cached.copyTo(target, overwrite = true)
        } else {
            val url = URI(
                "https://repo1.maven.org/maven2/org/robolectric/android-all-instrumented/$version/$jarName",
            ).toURL()
            url.openStream().use { input: InputStream ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(prepareRobolectricRuntime)
    systemProperty("robolectric.dependency.dir", robolectricRuntimeDir.get().asFile.absolutePath)
    systemProperty("robolectric.offline", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
