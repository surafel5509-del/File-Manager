pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.android.build.api.dsl.ApplicationPlugin") {
                useModule("com.android.tools.build:gradle:8.2.0")
            }
        }
    }
    dependencyResolutionManagement {
        repositories {
            google()
            mavenCentral()
        }
    }
}

rootProject.name = "NovaFileManager"

include(":app")
