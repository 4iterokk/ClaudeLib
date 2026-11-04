plugins {
    `java-library`
}

dependencies {
    compileOnly(project(":claudelib-api"))
    compileOnly("io.papermc.paper:paper-api:${rootProject.extra["paperVersion"]}")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
    processResources {
        val props = mapOf("version" to project.version)
        inputs.properties(props)
        filesMatching("plugin.yml") { expand(props) }
    }

    test {
        // The snippet test reads docs/ and example sources relative to the repo root.
        systemProperty("claudelib.root", rootProject.projectDir.absolutePath)
        inputs.dir(rootProject.file("docs"))
        inputs.dir(file("src/main/java"))
    }
}
