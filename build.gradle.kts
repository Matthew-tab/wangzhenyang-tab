plugins {
    kotlin("jvm") version "2.1.21"
    application
    jacoco
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
}

group = "com.wangzhenyang"
version = "1.0.0"

repositories { mavenCentral() }

kotlin { jvmToolchain(17) }

dependencies {
    implementation("info.picocli:picocli:4.7.6")
    implementation("org.xerial:sqlite-jdbc:3.47.2.0")
    runtimeOnly("org.slf4j:slf4j-nop:2.0.16")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

application { mainClass.set("com.wangzhenyang.expenses.MainKt") }

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
    testLogging { events("failed", "skipped") }
}

jacoco { toolVersion = "0.8.12" }
tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports { xml.required.set(true); html.required.set(true) }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("config/detekt.yml"))
}

dependencyLocking { lockAllConfigurations() }
