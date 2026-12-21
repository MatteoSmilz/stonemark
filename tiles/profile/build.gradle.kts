plugins {
    kotlin("jvm") version "2.2.10"
    application
    id("com.diffplug.spotless") version "8.6.0"
}

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint().setEditorConfigPath("$rootDir/../../.editorconfig")
    }
    kotlinGradle {
        target("*.kts")
        ktlint().setEditorConfigPath("$rootDir/../../.editorconfig")
    }
}

repositories {
    mavenCentral()
    maven("https://repo.osgeo.org/repository/release/")
}

val planetilerVersion = "0.10.2"

dependencies {
    implementation("com.onthegomap.planetiler:planetiler-core:$planetilerVersion")
    testImplementation("com.onthegomap.planetiler:planetiler-core:$planetilerVersion:tests")
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "io.github.matteosmilz.stonemark.tiles.MainKt"
}

tasks.test {
    useJUnitPlatform()
}
