// Motor del importador de catálogos: Kotlin puro, sin Android.
// Recibe texto con coordenadas e imágenes de página y devuelve productos
// detectados con su recorte de foto. Se prueba con los catálogos reales.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:domain"))

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.truth)
    // Solo en pruebas: lee los PDF reales en la computadora (en el teléfono se usa pdfbox-android).
    testImplementation(libs.pdfbox)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "2g"
    // Carpeta con los catálogos reales (si existen, se ejecutan las pruebas golden).
    systemProperty("catalogs.dir", file("testdata").absolutePath)
    systemProperty("review.dir", layout.buildDirectory.dir("photo-review").get().asFile.absolutePath)
}
