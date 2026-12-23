import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.net.URI
import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Not in git (T-015): the real site address lives only on the developer's machine.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use(::load)
}

android {
    namespace = "dev.phoneagent.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.phoneagent.app"
        minSdk = 30
        targetSdk = 35
        versionCode = 32
        versionName = "1.0.30"
        // Neo5 and current phones are arm64; other ABIs would only add native OCR libraries.
        ndk { abiFilters += "arm64-v8a" }
        buildConfigField("String", "SITE_URL", "\"${localProperties.getProperty("SITE_URL", "")}\"")
    }

    // Official task packs ship as assets straight from the repo's packs/ folder.
    sourceSets["main"].assets.srcDir("../packs")

    // IShell: the background mode's shell server (ShellServer) and the app talk over it; buildConfig
    // carries SITE_URL in from local.properties (T-015, never committed).
    buildFeatures { aidl = true; buildConfig = true }

    // BouncyCastle's jars (Kadb) each carry these manifests.
    packaging { resources.excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF" }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation(kotlin("test"))
    implementation(project(":core"))
    implementation("androidx.core:core:1.7.0") // NotificationCompat.setSilent for the task badge.
    // Same version as core's compileOnly desktop runtime: core's OCR code is built against that API.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    // OCR recognition (LiteRtModels, GPU or CPU); onnxruntime above runs detection. Without Play's
    // AI-pack delivery (WorkManager, boot receivers): the models are plain assets.
    implementation("com.google.ai.edge.litert:litert:2.3.0") { exclude(group = "com.google.android.play") }
    implementation("com.google.ai.edge.litert:litert-gpu:2.3.0") { exclude(group = "com.google.android.play") }
    // Background mode's launcher talks to this phone's own adbd over wireless debugging (AdbLauncher).
    // Without Kadb's SPAKE2 dependency (GPL-3.0, JitPack only): core.adb.Spake2 stands in for it
    // (com.flyfish233.crypto.spake2.Spake2Context). 1.3.0: later versions need compileSdk 36–37.
    implementation("com.flyfishxu:kadb-android:1.3.0") { exclude(group = "com.github.Flyfish233", module = "spake2-java") }
    // Kadb.pair is a suspend function; Kadb brings this at runtime already.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }

// PP-OCRv6 small (Apache-2.0) from PaddlePaddle's Hugging Face repos, pinned to a revision and
// checked by SHA-256, so the 31 MB of weights stay out of git. dict.txt is committed next to them.
val ocrModels = mapOf(
    "det.onnx" to Triple("PP-OCRv6_small_det_onnx", "28fe5895c24fd108c19eb3e8479f4ab385fbfc62", "d73e0058b7a8086bbd57f3d10b8bcd4ff95363f67e06e2762b5e814fe9c9410e"),
    "rec.onnx" to Triple("PP-OCRv6_small_rec_onnx", "b8f84f0b80c529de40b4fbb3544b84fa7233a513", "5435fd747c9e0efe15a96d0b378d5bd157e9492ed8fd80edf08f30d02fa24634"),
)

// The app recognizes with LiteRT conversions of rec.onnx (tools/probe/ocr_litert_assets.sh), so the
// original only ships in the debug build, for the test page; core's tests read it from there too.
fun ocrModelFile(name: String) = layout.projectDirectory.file("src/${if (name == "rec.onnx") "debug" else "main"}/assets/ocr/$name").asFile

val fetchOcrModels by tasks.registering {
    outputs.files(ocrModels.keys.map(::ocrModelFile))
    doLast {
        fun sha256(file: File) = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        ocrModels.forEach { (name, model) ->
            val (repo, revision, hash) = model
            val file = ocrModelFile(name)
            if (file.isFile && sha256(file) == hash) return@forEach
            URI("https://huggingface.co/PaddlePaddle/$repo/resolve/$revision/inference.onnx").toURL()
                .openStream().use { input -> file.outputStream().use { input.copyTo(it) } }
            if (sha256(file) != hash) {
                file.delete()
                throw GradleException("$name from $repo@$revision failed its SHA-256 check")
            }
        }
    }
}
tasks.named("preBuild") { dependsOn(fetchOcrModels) }

// Not in git and not made by Gradle (it needs Python with onnx2tf): without them OCR cannot run.
val checkLiteRtModels by tasks.registering {
    val dir = layout.projectDirectory.dir("src/main/assets/ocr/litert").asFile
    doLast {
        val missing = listOf(320, 640, 960, 1280).map { "rec$it.tflite" }.filterNot { File(dir, it).isFile }
        if (missing.isNotEmpty()) throw GradleException("Missing $missing in $dir: run tools/probe/ocr_litert_assets.sh (see app/CLAUDE.md)")
    }
}
tasks.named("preBuild") { dependsOn(checkLiteRtModels) }
