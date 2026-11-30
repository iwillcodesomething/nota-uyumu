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
        google()
        mavenCentral()
    }
}
rootProject.name = "NotaUyumu"
include(":core", ":app")
