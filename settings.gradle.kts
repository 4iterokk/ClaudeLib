plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "trellis"

include("trellis-api", "trellis-core", "trellis-example")
