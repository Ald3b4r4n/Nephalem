import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val nephalemVersion = rootProject.extra["nephalemVersion"] as String
// 1.2.3 -> 10203
val nephalemVersionCode = nephalemVersion.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    .let { (it.getOrElse(0) { 0 } * 10000) + (it.getOrElse(1) { 0 } * 100) + it.getOrElse(2) { 0 } }

// Assinatura: keystore.properties na raiz do launcher (fora do Git) ou variáveis de ambiente.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.isFile) keystorePropsFile.inputStream().use { load(it) }
}
val envKeystore = System.getenv("NEPHALEM_KEYSTORE_PATH")

// O motor (CMake) grava aqui os assets que vão dentro do APK (devilutionx.mpq desempacotado).
val engineAssets = layout.buildDirectory.dir("generated/engine-assets").get().asFile

// Traduções do jogo (.gmo): o CMake do NDK não acha o gettext do host sozinho, e sem ele o
// jogo no Android fica só em inglês. Usa NEPHALEM_GETTEXT_BIN ou o gettext do MSYS2.
val gettextBin = listOfNotNull(System.getenv("NEPHALEM_GETTEXT_BIN"), "C:/msys64/ucrt64/bin", "/usr/bin", "/usr/local/bin")
    .map(::File)
    .firstOrNull { File(it, "msgfmt").isFile || File(it, "msgfmt.exe").isFile }
val gettextArgs = gettextBin?.let { dir ->
    val ext = if (File(dir, "msgfmt.exe").isFile) ".exe" else ""
    listOf(
        "-DGETTEXT_MSGFMT_EXECUTABLE=${File(dir, "msgfmt$ext").absolutePath.replace('\\', '/')}",
        "-DGETTEXT_MSGMERGE_EXECUTABLE=${File(dir, "msgmerge$ext").absolutePath.replace('\\', '/')}",
    )
} ?: error("gettext (msgfmt) não encontrado: instale-o ou defina NEPHALEM_GETTEXT_BIN")

android {
    // O namespace precisa ser o do motor: o código JNI procura as classes em org.diasurgical.devilutionx.
    namespace = "org.diasurgical.devilutionx"
    compileSdk {
        version = release(37)
    }
    ndkVersion = "30.0.16248370"

    defaultConfig {
        applicationId = "io.github.ald3b4r4n.nephalem"
        minSdk = 26
        targetSdk = 37
        versionCode = nephalemVersionCode
        versionName = nephalemVersion
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DANDROID_STL=c++_static",
                    "-DNEPHALEM_ANDROID_ASSETS_DIR=${engineAssets.absolutePath.replace('\\', '/')}",
                ) + gettextArgs
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("../../CMakeLists.txt")
            version = "3.31.6"
        }
    }

    androidResources {
        localeFilters += listOf("pt-rBR")
        // Os MPQs/arquivos do motor são lidos via AssetManager: não comprimir.
        noCompress += listOf("mpq", "pcx", "clx", "trn", "pal", "wav")
    }

    sourceSets {
        getByName("main") {
            // Interface Compose compartilhada com o desktop (mesmo código-fonte).
            kotlin.directories.add("../ui/src/main/kotlin")
            assets.directories.add(engineAssets.absolutePath)
        }
    }

    signingConfigs {
        if (keystorePropsFile.isFile) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        } else if (!envKeystore.isNullOrBlank()) {
            create("release") {
                storeFile = file(envKeystore)
                storePassword = System.getenv("NEPHALEM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NEPHALEM_KEY_ALIAS")
                keyPassword = System.getenv("NEPHALEM_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".dev"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

base {
    archivesName.set("Nephalem-$nephalemVersion")
}

// Os assets do motor só existem depois da compilação nativa.
afterEvaluate {
    listOf("Debug", "Release").forEach { variant ->
        tasks.findByName("merge${variant}Assets")?.dependsOn("externalNativeBuild$variant")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core)
    implementation(libs.kotlinx.coroutines.android)
}
