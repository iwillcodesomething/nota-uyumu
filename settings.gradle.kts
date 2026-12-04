pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    // Kotlin/JS, Node.js ve Yarn dağıtımlarını kök projeye kendi deposu olarak ekler; bu yüzden
    // FAIL_ON_PROJECT_REPOS kullanılmıyor (Gradle varsayılanı: proje depoları öncelikli).
    repositories {
        // HIZ TALİMATI 2: Robolectric SDK jar'ları (≈ 200 MB) Maven Central'ın Google Cloud yansısından; Central sık
        // 429 veriyor. Yalnız org.robolectric grubu; içerik Central'la birebir (resmî yansı).
        maven("https://maven-central.storage-download.googleapis.com/maven2/") {
            content { includeGroup("org.robolectric") }
        }
        google()
        mavenCentral()
    }
}
rootProject.name = "NotaUyumu"
include(":core", ":app")
