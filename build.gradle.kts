plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}

// Yerel geliştirmede Node.js/Yarn'ı internetten indirmek yerine makinedekini kullan: ./gradlew -PyerelNode ...
if (hasProperty("yerelNode")) {
    plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootPlugin> {
        extensions.getByType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootExtension>().download = false
    }
    plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
        extensions.getByType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension>().download = false
    }
}
