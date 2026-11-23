plugins {
    java
    application
}

group = "ro.ubb.map"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.postgresql:postgresql:42.7.7")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

application {
    mainClass.set("ro.ubb.map.app.Main")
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

tasks.named("check") {
    dependsOn(lab3Regression, lab4Regression, lab5Regression, lab6Regression)
}

// Optional real PostgreSQL integration check; requires local config.properties.
labCheck("lab5DatabaseTest", "Lab5DatabaseTests")

// Requires local PostgreSQL; intentionally not run by the default build.
labCheck("lab6DatabaseTest", "Lab6DatabaseTests")

// Allow interactive input when running the console through Gradle.
tasks.named<JavaExec>("run") {
    standardInput = System.`in`
}
