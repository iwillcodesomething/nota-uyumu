import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.notauyumu.studio"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.notauyumu.studio"
        minSdk = 26
        targetSdk = 35
        // Sürüm adı/kodu: yerelde sabit 300 / "3.0.0". CI her yapıda -PsurumAdi (KAYNAK_ETIKETI'nin "v"siz hâli: 4.N ya da
        // 5.0.0-deneme.N) ve -PsurumKodu (1000 + github.run_number; 300'den büyük, her koşuda artar) verir:
        // önizleme kurulu sürümün üstüne kurulur (aynı imza), sorun raporu doğru sürümü yazar (SurumTest).
        versionCode = 300
        versionName = "3.0.0"
        (findProperty("surumKodu") as String?)?.takeIf { it.isNotBlank() }?.let { k ->
            val kod = k.trim().toIntOrNull() ?: error("surumKodu tamsayı olmalı: $k")
            require(kod > 300) { "surumKodu ($kod) kurulu 300'ün üstünde olmalı" }
            versionCode = kod
        }
        (findProperty("surumAdi") as String?)?.trim()?.removePrefix("v")?.takeIf { it.isNotEmpty() }?.let { versionName = it }
        // Yalnızca telefon işlemcileri (ONNX Runtime yerel kitaplıkları APK boyutunu büyütür)
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            // Emülatör testleri için (-Pemulator)
            if (project.hasProperty("emulator")) abiFilters += "x86_64"
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // GOREV-7 B1: Lisanslar ekranındaki AGPL kaynak kodu bağlantısı bu sürümün git etiketine gider (CI KAYNAK_ETIKETI)
        resValue("string", "kaynak_etiketi", System.getenv("KAYNAK_ETIKETI") ?: "main")
    }

    // İmza bilgileri ortam değişkenlerinden okunur (CI gizli anahtarları). Yoksa release imzasız üretilir.
    val ksFile = System.getenv("NU_KEYSTORE_FILE")
    signingConfigs {
        if (ksFile != null && file(ksFile).exists()) {
            create("release") {
                storeFile = file(ksFile)
                storePassword = System.getenv("NU_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NU_KEY_ALIAS")
                keyPassword = System.getenv("NU_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // Emülatörde release (R8) duman testi için hata ayıklama anahtarıyla imzala
            if (project.hasProperty("emulator") && signingConfigs.findByName("release") == null) signingConfig = signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true; buildConfig = true }

    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    // Ekran görüntüleri (Robolectric + Roborazzi): ./gradlew :app:testDebugUnitTest --tests '*EkranGoruntuleri*'
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // CI günlüğünde assert iletisi ve yığın görünsün (rapor artefakt değil)
            all { it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL; events("failed") } }
        }
    }
    androidResources { noCompress += "onnx" }
    // Erişilebilirlik ve metin denetimleri (android-ux, UYUM-GOREVI §3): uyarı değil hata.
    lint {
        error += setOf(
            "ContentDescription", "ClickableViewAccessibility", "KeyboardInaccessibleWidget", "LabelFor",
            "GetContentDescriptionOverride", "HardcodedText", "SetTextI18n",
        )
        // Türkçede sayıdan sonra ad tekil kalır ("3 ölçü"); çoğul kaynağı gerekmez
        disable += "PluralsCandidate"
        abortOnError = true
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // Görev 7 §6.4: tablet yerleşimi (WindowSizeClass)
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // EK2 E4: Dinle'nin kilit ekranı ve bildirim denetimleri (MediaSessionService); ağır işler süreç ölse de sürer (WorkManager)
    implementation("androidx.media3:media3-session:1.4.1")
    // Görev 7 §5.1 (K-083): porte WebView varlıkları çevrimdışı (WebViewAssetLoader)
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.40.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.40.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test.ext:junit:1.2.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    // Görev 6 D3: ilk sese dokunuş sayımı (IlkSesTest)
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.10.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}

// HIZ TALİMATI 2 (ağ katmanı): Robolectric'in Android SDK jar'ları test sırasında Robolectric'in kendi indiricisiyle
// (yeniden denemesiz, Maven Central 429'a açık) değil, Gradle bağımlılığı olarak çözülür: Gradle'ın yeniden denemesi
// (gradle.properties) ve önbelleği kullanılır; testler robolectric.offline ile yalnız bu klasörden okur. Test sayısı
// ve şartları değişmez. Testler @Config(sdk = [34]) ya da varsayılan targetSdk 35 kullanır.
// Aynı modülün iki sürümü tek yapılandırmada çakışır (Gradle yalnız yenisini seçer); her SDK ayrı yapılandırmada.
val robolectricSdk34: Configuration by configurations.creating { isTransitive = false }
val robolectricSdk35: Configuration by configurations.creating { isTransitive = false }
dependencies {
    robolectricSdk34("org.robolectric:android-all-instrumented:14-robolectric-10818077-i7")
    robolectricSdk35("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
}
val robolectricSdkDizin = layout.buildDirectory.dir("robolectric-sdk")
val robolectricSdkHazirla by tasks.registering(Sync::class) {
    from(robolectricSdk34, robolectricSdk35)
    into(robolectricSdkDizin)
}

tasks.withType<Test>().configureEach {
    dependsOn(robolectricSdkHazirla)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", robolectricSdkDizin.get().asFile.absolutePath)
    systemProperty("roborazzi.test.record", "true")
    // Ekran görüntülerinin yazılacağı klasör (docs/ekranlar/<etiket>)
    systemProperty("ekran.dizin", rootProject.file("docs/ekranlar/" + (project.findProperty("ekranEtiket") ?: "son")).absolutePath)
    maxHeapSize = "3g"
}
