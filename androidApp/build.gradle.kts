import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

android {
    // Same namespace/applicationId as wearOs on purpose (Wear companion must
    // share the package name); the shared module uses its own namespace
    namespace = "fi.tuska.beerclock"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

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
    buildFeatures {
        compose = true
    }
    androidResources {
        generateLocaleConfig = true
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.core)
    implementation(libs.koin.android)
    implementation(libs.cmp.ui.tooling.preview)
    debugImplementation(libs.cmp.ui.tooling)

    androidTestImplementation(libs.kotlin.test)
    // AGP's built-in Kotlin does no test-framework variant selection; the
    // kotlin.test.Test typealias needs the junit artifact explicitly
    androidTestImplementation(libs.kotlin.testJunit)
    androidTestImplementation(libs.sqldelight.runtime)
    androidTestImplementation(libs.sqldelight.android)
    androidTestImplementation(libs.requery)
    androidTestImplementation(libs.koin.core)
    androidTestImplementation(libs.voyager)
    androidTestImplementation(libs.datetime)
    androidTestImplementation(libs.cmp.ui.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
}
