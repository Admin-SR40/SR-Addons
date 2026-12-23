plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
    kotlin("jvm") version "2.5.0"
    id("org.jlleitschuh.gradle.ktlint") version "15.0.1"
}

group = "com.sraddons"
version = "1.7.6"

repositories {
    mavenCentral()
    maven("https://maven.isxander.dev/releases/") {
        name = "Xander Maven"
    }
    maven("https://maven.terraformersmc.com/")
}

dependencies {
    minecraft("com.mojang:minecraft:26.2")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc:fabric-language-kotlin:1.14.4+kotlin.2.5.0")
    implementation("net.fabricmc.fabric-api:fabric-api:0.161.2+26.2")

    // YACL - Yet Another Config Lib
    implementation("dev.isxander:yet-another-config-lib:3.9.12+26.2-fabric")

    // ModMenu
    compileOnly("com.terraformersmc:modmenu:20.0.5")

    testImplementation(kotlin("test"))
}

loom {
    runConfigs.named("client") {
    }
}

tasks {
    processResources {
        val modVersion = project.version.toString()
        inputs.property("version", modVersion)
        filesMatching("fabric.mod.json") {
            expand(mapOf("version" to modVersion))
        }
    }

    compileKotlin {
        compilerOptions {
            jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25
            // Keep the build honest: no warning is allowed to slip through.
            allWarningsAsErrors = true
            freeCompilerArgs.addAll(
                "-Wextra",
                // Catch silently dropped return values (e.g. a command result nobody checks).
                "-Xreturn-value-checker=check",
            )
        }
    }

    compileTestKotlin {
        compilerOptions {
            jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25
            allWarningsAsErrors = true
            freeCompilerArgs.addAll(
                "-Wextra",
                "-Xreturn-value-checker=check",
            )
        }
    }

    compileJava {
        sourceCompatibility = "25"
        targetCompatibility = "25"
        options.encoding = "UTF-8"
    }

    test {
        useJUnitPlatform()
    }
}

ktlint {
    version.set("2.0.0")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}
