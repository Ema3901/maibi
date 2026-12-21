import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Módulo "core": la lógica de Maibi en Kotlin puro, sin dependencias de Android.
// Así se prueba rápido en la computadora (sin emulador) y la app solo lo usa.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Java 11, igual que el módulo app que crea Android Studio (para que sean compatibles).
java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    testImplementation(libs.junit)
}
