plugins {
    `java-library`
    id("com.gradleup.shadow")
    id("xyz.jpenilla.run-paper")
}

dependencies {
    api(project(":claudelib-api"))
    compileOnly("io.papermc.paper:paper-api:${rootProject.extra["paperVersion"]}")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") { isTransitive = false }
    compileOnly("com.github.retrooper:packetevents-spigot:2.14.0")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // MockBukkit does not ship paper-api; it targets the latest 1.21.x API.
    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.116.3")
    testImplementation("com.github.MilkBowl:VaultAPI:1.7.1") { isTransitive = false }
}

tasks {
    processResources {
        val props = mapOf("version" to project.version)
        inputs.properties(props)
        filesMatching("plugin.yml") { expand(props) }
    }

    shadowJar {
        archiveBaseName.set("ClaudeLib")
        archiveClassifier.set("")
    }

    jar {
        archiveClassifier.set("plain")
    }

    build {
        dependsOn(shadowJar)
    }

    runServer {
        minecraftVersion("1.21.4")
        jvmArgs("-Xms2G", "-Xmx2G", "-Dcom.mojang.eula.agree=true")
        pluginJars(project(":claudelib-example").tasks.named<Jar>("jar").flatMap { it.archiveFile })
    }
}

tasks.test {
    systemProperty("claudelib.root", rootProject.projectDir.absolutePath)
    inputs.file(rootProject.file("schema/menu.schema.json"))
    // MockBukkit reports unimplemented server methods as *skipped* tests; treat that as a failure.
    addTestListener(object : TestListener {
        override fun beforeSuite(suite: TestDescriptor) {}
        override fun beforeTest(testDescriptor: TestDescriptor) {}
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {}
        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent == null && result.skippedTestCount > 0) {
                throw GradleException("${result.skippedTestCount} test(s) were skipped; see the test report")
            }
        }
    })
}
