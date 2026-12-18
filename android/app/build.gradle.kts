plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val coreDir = rootProject.file("../core")
val rustJniLibsDir = layout.buildDirectory.dir("rustJniLibs")
val uniffiBindingsDir = layout.buildDirectory.dir("generated/uniffi")

val abis = listOf("arm64-v8a", "x86_64")

val releaseKeystore = providers.gradleProperty("stonemark.release.storeFile").orNull?.let { file(it) }
val releasePassword = providers.gradleProperty("stonemark.release.password").orNull

val releaseCatalogUrl = providers.gradleProperty("stonemark.catalogUrl")
    .getOrElse("https://stonemark-maps.matteosmilz.workers.dev/catalog.json")

android {
    namespace = "io.github.matteosmilz.stonemark"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.matteosmilz.stonemark"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "CATALOG_URL", "\"\"")
        buildConfigField("boolean", "PERFORMANCE_TEST", "false")
        buildConfigField("boolean", "TEST_AREAS", "false")

        ndk {
            abiFilters += abis
        }
    }

    signingConfigs {
        val keystore = releaseKeystore
        val password = releasePassword
        if (keystore != null && password != null) {
            create("release") {
                storeFile = keystore
                storePassword = password
                keyAlias = "stonemark"
                keyPassword = password
            }
        }
    }

    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            buildConfigField("String", "CATALOG_URL", "\"http://localhost:8080/catalog.json\"")
            buildConfigField("boolean", "TEST_AREAS", "true")
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            buildConfigField("String", "CATALOG_URL", "\"$releaseCatalogUrl\"")
            optimization {
                enable = true
            }
        }
        create("profile") {
            initWith(getByName("debug"))
            isDebuggable = false
            matchingFallbacks += "debug"
            buildConfigField("boolean", "PERFORMANCE_TEST", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }

    ndkVersion = "30.0.16248370"

    sourceSets {
        named("main") {
            kotlin.directories.add(uniffiBindingsDir.get().asFile.absolutePath)
            jniLibs.directories.add(rustJniLibsDir.get().asFile.absolutePath)
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.jna) {
        artifact { type = "aar" }
    }
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.maplibre.android)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
}

val cargoBuild = tasks.register<Exec>("cargoBuild") {
    group = "rust"
    description = "Compila il core Rust per le architetture Android"
    workingDir(coreDir)
    environment(
        "ANDROID_NDK_HOME",
        androidComponents.sdkComponents.ndkDirectory.get().asFile.absolutePath,
    )
    commandLine(
        listOf("cargo", "ndk") +
            abis.flatMap { listOf("-t", it) } +
            listOf("-o", rustJniLibsDir.get().asFile.absolutePath, "build", "--release", "-p", "stonemark-ffi"),
    )
}

val cargoBuildHost = tasks.register<Exec>("cargoBuildHost") {
    group = "rust"
    description = "Compila il core Rust per il PC, solo per leggerne i metadati UniFFI"
    workingDir(coreDir)
    commandLine("cargo", "build", "-p", "stonemark-ffi", "--features", "cli")
}

val generateUniffiBindings = tasks.register<Exec>("generateUniffiBindings") {
    group = "rust"
    description = "Genera il codice Kotlin per chiamare il core Rust"
    dependsOn(cargoBuildHost)
    workingDir(coreDir)
    commandLine(
        "cargo", "run", "-p", "stonemark-ffi", "--features", "cli", "--bin", "uniffi-bindgen", "--",
        "generate", "--language", "kotlin", "--no-format",
        "--out-dir", uniffiBindingsDir.get().asFile.absolutePath,
        File(coreDir, "target/debug/libstonemark_ffi.so").absolutePath,
    )
}

tasks.named("preBuild") {
    dependsOn(cargoBuild, generateUniffiBindings)
}

val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    group = "verification"
    description = "Controlla che la chiave di firma del rilascio sia configurata"
    val keystorePath = releaseKeystore?.absolutePath
    val hasPassword = releasePassword != null
    doLast {
        if (keystorePath == null || !hasPassword) {
            throw GradleException(
                "Firma del rilascio non configurata: servono stonemark.release.storeFile " +
                    "e stonemark.release.password in ~/.gradle/gradle.properties",
            )
        }
        if (!File(keystorePath).isFile) {
            throw GradleException("Chiave di firma non trovata: $keystorePath")
        }
    }
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn(checkReleaseSigning)
}
