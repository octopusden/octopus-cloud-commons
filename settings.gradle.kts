rootProject.name = "octopus-cloud-commons"

pluginManagement {
    plugins {
        kotlin("jvm") version(extra["kotlin.version"] as String)
        id("org.octopusden.octopus.oc-template") version(extra["octopus-oc-template.version"] as String)
        id("io.github.gradle-nexus.publish-plugin") version("2.0.0") apply(false)
        id("io.gitlab.arturbosch.detekt") version(extra["detekt.version"] as String)
        id("org.jlleitschuh.gradle.ktlint") version(extra["ktlint.version"] as String)
        id("org.octopusden.octopus-quality") version(extra["octopus-quality.version"] as String)
        id("org.sonarqube") version(extra["sonarqube.version"] as String)
        kotlin("plugin.spring") version "1.9.22"
    }
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

include("octopus-security-common")
include("deferred-result")

project(":octopus-security-common").projectDir = file("./security-common")
