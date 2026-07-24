import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.sqlDelight)
    alias(libs.plugins.jetbrainsKotlinParcelize)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
            freeCompilerArgs.addAll(
                "-P",
                "plugin:org.jetbrains.kotlin.parcelize:additionalAnnotation=fi.tuska.beerclock.util.CommonParcelize"
            )
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlin.time.ExperimentalTime")
        }

        commonMain.dependencies {
            implementation(libs.cmp.runtime)
            implementation(libs.cmp.foundation)
            implementation(libs.cmp.material)
            implementation(libs.cmp.material3)
            implementation(libs.cmp.ui)
            implementation(libs.cmp.components.resources)
            implementation(libs.cmp.ui.tooling.preview)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.voyager)
            implementation(libs.datetime)
            implementation(libs.koin.core)
            implementation(libs.koalaplot)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.cmp.ui.test)
        }

        androidUnitTest.dependencies {
            implementation(libs.sqldelight.jvm)
        }

        androidInstrumentedTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.cmp.ui.test)
            implementation(libs.androidx.test.runner)
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.ui.test.junit4)
            implementation(libs.androidx.espresso.core)
        }

        androidMain {
            // Phone<->watch data-layer contract, shared with the wearOs module
            kotlin.srcDir("../shared/wear-api")
        }

        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.sqldelight.android)
            implementation(libs.koin.core)
            implementation(libs.koin.android)
            implementation(libs.requery)
            implementation(libs.play.services.wearable)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.kotlinx.coroutines.play.services)
        }

        iosMain.dependencies {
            implementation(libs.sqldelight.native)
            implementation(libs.koin.core)
        }
    }
}

android {
    namespace = "fi.tuska.beerclock"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    sourceSets["main"].manifest.srcFile("src/androidMain/AndroidManifest.xml")
    sourceSets["main"].res.srcDirs("src/androidMain/res")

    defaultConfig {
        applicationId = "fi.tuska.beerclock"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = libs.versions.app.version.code.get().toInt() * 10
        versionName = libs.versions.app.version.name.get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    bundle {
        language {
            enableSplit = false
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-DEBUG"
        }
        getByName("release") {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    androidResources {
        generateLocaleConfig = true
    }
    testOptions {
        // Common code logs via android.util.Log; make it a no-op in JVM unit tests
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    debugImplementation(libs.cmp.ui.tooling)
}

// BUILD-11: keep the Xcode project's version numbers in sync with the version
// catalog. Run before an iOS release: ./gradlew :composeApp:syncIosVersions
val syncIosVersions by tasks.registering {
    val versionName = libs.versions.app.version.name.get()
    val versionCode = libs.versions.app.version.code.get()
    val xcconfig = rootProject.file("iosApp/Configuration/Config.xcconfig")
    outputs.upToDateWhen { false }
    doLast {
        val updated = xcconfig.readText()
            .replace(Regex("MARKETING_VERSION=.*"), "MARKETING_VERSION=$versionName")
            .replace(Regex("CURRENT_PROJECT_VERSION=.*"), "CURRENT_PROJECT_VERSION=$versionCode")
        xcconfig.writeText(updated)
        println("Synced iOS versions: MARKETING_VERSION=$versionName, CURRENT_PROJECT_VERSION=$versionCode")
    }
}

sqldelight {
    databases {
        create("BeerDatabase") {
            packageName.set("fi.tuska.beerclock.database")
            dialect(libs.sqldelight.dialect)
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            verifyMigrations = true
        }
    }
}
