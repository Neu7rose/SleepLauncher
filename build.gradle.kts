plugins {
    application
    java
    id("org.openjfx.javafxplugin") version "0.1.0"
    id("com.github.spotbugs") version "6.5.11"
    checkstyle
}

group = "dev.sleep"
version = file("src/main/java/dev/sleep/BuildInfo.java").readText().substringAfter("VERSION = \"").substringBefore("\"")

repositories { mavenCentral() }

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
}

javafx {
    version = "21.0.8"
    modules("javafx.controls", "javafx.graphics")
}

dependencies {
    implementation("com.fasterxml.jackson.core:jackson-databind:2.21.5")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.21.5")
    implementation("net.java.dev.jna:jna:5.19.1")
    implementation("net.java.dev.jna:jna-platform:5.19.1")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter-api")
    testImplementation("org.junit.jupiter:junit-jupiter-params")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass.set("dev.sleep.Desktop")
    applicationDefaultJvmArgs = listOf(
        "-Xms32m",
        "-Xmx384m",
        "-XX:+UseSerialGC"
    )
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }

checkstyle {
    toolVersion = "10.21.4"
    isIgnoreFailures = true
}

spotbugs {
    ignoreFailures = true
}
