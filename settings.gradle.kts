plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "claudelib"

include("claudelib-api", "claudelib-core", "claudelib-example")
