import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.sqlDelight)
    alias(libs.plugins.jetbrainsKotlinParcelize)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        // Must differ from androidApp's fi.tuska.beerclock so generated
        // R/BuildConfig classes cannot collide on the app classpath
        namespace = "fi.tuska.beerclock.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
            freeCompilerArgs.addAll(
                "-P",
                "plugin:org.jetbrains.kotlin.parcelize:additionalAnnotation=fi.tuska.beerclock.util.CommonParcelize"
            )
        }

        androidResources {
            enable = true
        }

        withHostTest {
            // Common code logs via android.util.Log; make it a no-op in JVM unit tests
            isReturnDefaultValues = true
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
            implementation(libs.cmp.material3)
            implementation(libs.cmp.ui)
            implementation(libs.cmp.components.resources)
            implementation(libs.cmp.ui.tooling.preview)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.navigation3.ui)
            implementation(libs.lifecycle.viewmodel.navigation3)
            implementation(libs.datetime)
            implementation(libs.koin.core)
            implementation(libs.koalaplot)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.cmp.ui.test)
        }

        androidMain {
            // Phone<->watch data-layer contract, shared with the wearOs module
            kotlin.srcDir("wear-api")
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

dependencies {
    // Puts ui-tooling on the Android runtime classpath for Studio previews of
    // shared composables (matches the KMP template)
    androidRuntimeClasspath(libs.cmp.ui.tooling)
}

// The host-test source set is created by withHostTest above; configure
// its dependencies outside kotlin.sourceSets so ordering is explicit
kotlin.sourceSets.named("androidHostTest") {
    dependencies {
        implementation(libs.sqldelight.jvm)
    }
}

// BUILD-11: keep the Xcode project's version numbers in sync with the version
// catalog. Run before an iOS release: ./gradlew :shared:syncIosVersions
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
