import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

// Çekirdek iki hedefe derlenir (bkz. docs/KARARLAR.md K-005):
//  - jvm: Android uygulaması ve JVM testleri (OMR, Basic Pitch, hizalama yalnızca burada; ONNX gerekir)
//  - js:  web oynatıcı (nota modeli, perde bulma, puanlama, sentez, paket biçimi)
kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        testRuns["test"].executionTask.configure {
            // G7 §4.4: bellek ölçümünde yığın sınırı (ör. BELLEK_XMX=300m; OmrBellekOlcumTest)
            maxHeapSize = System.getenv("BELLEK_XMX") ?: "2g"
            testLogging {
                events("passed", "failed")
                showStandardStreams = true
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
    js(IR) {
        moduleName = "nota-uyumu-core"
        nodejs {
            testTask { useMocha { timeout = "60s" } }
        }
        binaries.library()
        generateTypeScriptDefinitions()
        useEsModules()
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        jvmMain.dependencies {
            // ONNX Runtime API'si: Android'de onnxruntime-android, JVM testlerinde onnxruntime sağlar.
            compileOnly("com.microsoft.onnxruntime:onnxruntime:1.20.0")
        }
        jvmTest.dependencies {
            implementation("com.microsoft.onnxruntime:onnxruntime:1.20.0")
            implementation("junit:junit:4.13.2")
        }
    }
}

/** Web oynatıcının kullandığı derlenmiş çekirdek (ES modülü + TypeScript tanımları) web/src/cekirdek'e kopyalanır. */
val webCekirdek by tasks.registering(Sync::class) {
    group = "build"
    description = "Kotlin/JS çekirdeğini web oynatıcıya kopyalar"
    dependsOn("jsProductionLibraryCompileSync")
    from(layout.buildDirectory.dir("compileSync/js/main/productionLibrary/kotlin"))
    into(rootProject.layout.projectDirectory.dir("web/src/cekirdek"))
    // Kotlin tanımları .d.ts adıyla üretir; TypeScript .mjs modülü için .d.mts arar.
    rename { if (it == "nota-uyumu-core.d.ts") "nota-uyumu-core.d.mts" else it }
    exclude("**/*.map")
}
