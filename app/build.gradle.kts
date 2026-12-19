import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "uz.m1.browser"
    compileSdk = 36

    defaultConfig {
        applicationId = "uz.m1.browser"
        minSdk = 28
        targetSdk = 36
        versionCode = (System.getenv("BUILD_NUMBER") ?: "1").toInt()
        versionName = "4.4.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // Kalit doimiy: yangi APK eskisining ustiga o'rnatiladi, ma'lumotlar o'chmaydi.
    // Faqat sinov uchun; do'konga chiqarishda alohida maxfiy kalit kerak.
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources { noCompress += "task" }
    lint { abortOnError = false }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":core"))
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.activity:activity-ktx:1.12.4")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.camera:camera-core:1.5.3")
    implementation("androidx.camera:camera-camera2:1.5.3")
    implementation("androidx.camera:camera-lifecycle:1.5.3")
    implementation("androidx.camera:camera-view:1.5.3")
    implementation("com.google.mediapipe:tasks-vision:1.4.0")
    implementation("com.google.ar:core:1.58.0")
    implementation("com.google.android.gms:play-services-nearby:19.3.0")
    implementation("com.google.zxing:core:3.5.3")
}

/** Google MediaPipe modellari build paytida yuklanadi va nazorat yig'indisi bilan tekshiriladi. */
class Model(val file: String, val sha: String, val urls: List<String>)
val models = listOf(
    Model("hand_landmarker.task", "fbc2a30080c3c557093b5ddfc334698132eb341044ccee322ccf8bcf3607cde1", listOf(
        "https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task",
        "https://huggingface.co/litert-community/MediaPipe-HandLandmarker-Full/resolve/main/hand_landmarker.task",
    )),
    Model("face_landmarker.task", "64184e229b263107bc2b804c6625db1341ff2bb731874b0bcc2fe6544e0bc9ff", listOf(
        "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task",
        "https://huggingface.co/litert-community/MediaPipe-FaceLandmarker/resolve/cfb66f449dc5cb9f8dada3d52174d4cdae1c9ef1/face_landmarker.task",
    )),
)
val assetDir = layout.projectDirectory.dir("src/main/assets").asFile
val downloadModels = tasks.register("downloadModels") {
    val dir = assetDir
    val wanted = models
    outputs.files(wanted.map { File(dir, it.file) })
    doLast {
        fun hash(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
        dir.mkdirs()
        for (m in wanted) {
            val target = File(dir, m.file)
            if (target.exists() && hash(target.readBytes()) == m.sha) continue
            var done = false
            for (url in m.urls) {
                val bytes = runCatching { URI(url).toURL().openStream().use { it.readBytes() } }.getOrNull()
                if (bytes != null && hash(bytes) == m.sha) { target.writeBytes(bytes); done = true; break }
                logger.warn("Model mos kelmadi yoki yuklanmadi: $url")
            }
            if (!done) throw GradleException("Model yuklanmadi: ${m.file}")
        }
    }
}
tasks.named("preBuild") { dependsOn(downloadModels) }
