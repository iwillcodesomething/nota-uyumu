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
        versionCode = 300
        versionName = "3.0.0"
        // G7 §4.5: yalnız 64 bit ARM (S25+ ve 2019 sonrası bütün orta sınıf Android telefonlar arm64-v8a). 32 bit
        // armeabi-v7a çıkarıldı: ONNX Runtime'ın 32 bit kitaplığı 13 MB tutuyordu. Dağıtım tek APK'dır.
        // Emülatör (x86_64) için ayrı derleme: -Pemulator (CI cihaz-testi.yml; dağıtılmaz).
        ndk {
            abiFilters += listOf("arm64-v8a")
            if (project.hasProperty("emulator")) abiFilters += "x86_64"
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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

    buildFeatures { compose = true }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // G7 Ek 1 §3: ONNX Runtime kitaplığı APK'da sıkıştırılır (17,6 → ≈ 6,3 MB indirme); kurulumda bir kez açılır.
        jniLibs.useLegacyPackaging = true
    }
    // Ekran görüntüleri (Robolectric + Roborazzi): ./gradlew :app:testDebugUnitTest --tests '*EkranGoruntuleri*'
    testOptions { unitTests { isIncludeAndroidResources = true } }
    // G7 Ek 1 §3: modeller APK'da sıkıştırılır (önce noCompress). Uygulama onları ilk kullanımda zaten filesDir'e
    // çıkarıyordu (ONNX Runtime dosya yolu ister), APK içinden bellek eşlemesi kullanılmıyordu: sıkıştırma yalnız ilk
    // çıkarmayı biraz yavaşlatır (açma), çalışma belleğini ve açılışı etkilemez. Karar: KARARLAR.md K-034.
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
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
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

tasks.withType<Test>().configureEach {
    systemProperty("roborazzi.test.record", "true")
    // Ekran görüntülerinin yazılacağı klasör (docs/ekranlar/<etiket>)
    systemProperty("ekran.dizin", rootProject.file("docs/ekranlar/" + (project.findProperty("ekranEtiket") ?: "son")).absolutePath)
    maxHeapSize = "3g"
}
