rootProject.name = "beerclock"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        // Only requery's sqlite-android comes from JitPack
        maven("https://jitpack.io") {
            mavenContent {
                includeGroup("com.github.requery")
            }
        }
    }
}

include(":androidApp")
include(":shared")
include(":wearOs")
