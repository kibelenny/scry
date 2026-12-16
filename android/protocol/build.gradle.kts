import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The Android TV Remote protocol v2 in plain Kotlin: no Android dependencies, so it runs and is
// tested on the JVM (and from the command line, see the `cli` task) as well as in the app.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(21)
    compilerOptions { jvmTarget = JvmTarget.JVM_17 }
}

// A development tool, never shipped: pairs with and drives a TV from this computer.
val cli by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

dependencies {
    testImplementation(kotlin("test-junit"))
}

tasks.register<JavaExec>("cli") {
    description = "Runs the protocol CLI: ./gradlew :protocol:cli --args='help'"
    classpath = cli.runtimeClasspath
    mainClass = "com.kibelenny.scry.atv.cli.CliKt"
    standardInput = System.`in`
}
