plugins {
    java
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
}

group = "ro.ubb.map"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.postgresql:postgresql:42.7.7")
}

// JavaFX 21 LTS supports JDK 17; Gradle selects native libraries for the OS.
javafx {
    version = "21.0.9"
    modules = listOf("javafx.controls", "javafx.fxml")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

application {
    mainModule.set("ro.ubb.map")
    mainClass.set("ro.ubb.map.app.StartApplication")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

// The existing lab tests use main() methods, not JUnit. Run them via Gradle.
// The default Gradle test task cannot discover them as JUnit tests.
tasks.named<Test>("test") {
    enabled = false
}

fun labCheck(taskName: String, testClass: String) = tasks.register<JavaExec>(taskName) {
    group = "verification"
    description = "Runs the $testClass main-based regression checks"
    dependsOn(tasks.named("testClasses"))
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("ro.ubb.map.tests.$testClass")
}

val lab3Regression = labCheck("lab3Regression", "Lab3Tests")
val lab4Regression = labCheck("lab4Regression", "Lab4Tests")
val lab5Regression = labCheck("lab5Regression", "Lab5Tests")
val lab6Regression = labCheck("lab6Regression", "Lab6Tests")
val lab7Regression = labCheck("lab7Regression", "Lab7Tests")

tasks.named("check") {
    dependsOn(lab3Regression, lab4Regression, lab5Regression, lab6Regression, lab7Regression)
}

// Optional real PostgreSQL integration check; requires local config.properties.
labCheck("lab5DatabaseTest", "Lab5DatabaseTests")

// Requires local PostgreSQL; intentionally not run by the default build.
labCheck("lab6DatabaseTest", "Lab6DatabaseTests")

// Requires a running PostgreSQL server and the Lab 7 SQL migration.
labCheck("lab7DatabaseTest", "Lab7DatabaseTests")

// Allow interactive input when running the console through Gradle.
tasks.named<JavaExec>("run") {
    standardInput = System.`in`
}

tasks.withType<Javadoc>().configureEach {
    (options as StandardJavadocDocletOptions).apply {
        addStringOption("-show-packages", "all")
        addStringOption("-show-module-contents", "all")
    }
}
