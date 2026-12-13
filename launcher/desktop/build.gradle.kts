import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

val nephalemVersion = rootProject.extra["nephalemVersion"] as String

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// Interface Compose compartilhada com o Android (mesmo código-fonte).
sourceSets["main"].kotlin.srcDir("../ui/src/main/kotlin")

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.swing)
}

// Versão do app gerada a partir do Gradle.
val generateVersion = tasks.register("generateVersion") {
    val out = layout.buildDirectory.dir("generated/version")
    val v = nephalemVersion
    inputs.property("version", v)
    outputs.dir(out)
    doLast {
        val f = out.get().file("io/github/ald3b4r4n/nephalem/desktop/BuildInfo.kt").asFile
        f.parentFile.mkdirs()
        f.writeText("package io.github.ald3b4r4n.nephalem.desktop\n\nobject BuildInfo {\n    const val VERSION = \"$v\"\n}\n")
    }
}
sourceSets["main"].kotlin.srcDir(generateVersion)

compose.desktop {
    application {
        mainClass = "io.github.ald3b4r4n.nephalem.desktop.MainKt"
        jvmArgs += listOf("-Xms64m", "-Xmx512m", "-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8")

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Nephalem"
            packageVersion = nephalemVersion
            // Só ASCII: o jpackage grava a descrição no .exe sem UTF-8.
            description = "Nephalem - DevilutionX launcher"
            vendor = "A&R Software Development"
            copyright = "Copyright 2026 Antonio Rafael. Sustainable Use License."
            licenseFile.set(rootProject.file("../LICENSE.md"))
            modules("java.naming", "jdk.unsupported", "java.net.http", "java.prefs", "java.management", "jdk.crypto.ec")
            // O motor do jogo (devilutionx.exe, DLLs e devilutionx.mpq) é copiado aqui por scripts/build.ps1.
            appResourcesRootDir.set(project.layout.projectDirectory.dir("game-resources"))

            windows {
                iconFile.set(rootProject.file("art/nephalem.ico"))
                menuGroup = "Nephalem"
                menu = true
                shortcut = true
                dirChooser = true
                perUserInstall = true
                // Fixo para que novas versões atualizem a instalação existente.
                upgradeUuid = "b6a3f0d2-5c4e-4f71-9e2a-7d1c8b4e2a90"
            }
        }
    }
}
