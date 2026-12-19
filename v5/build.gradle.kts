import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 3D M1 v5: noldan yozilgan yangi ilova. Eski ilova (uz.m1.browser) bilan yonma-yon o'rnatiladi.
android {
    namespace = "uz.m1.v5"
    compileSdk = 36

    defaultConfig {
        applicationId = "uz.m1.v5"
        minSdk = 28
        targetSdk = 36
        versionCode = (System.getenv("BUILD_NUMBER") ?: "1").toInt()
        versionName = "5.0.0-m1"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        // Sinov APK ham tez ishlashi kerak: Kotlin kodi optimallashtiriladi, lekin nomlar saqlanadi.
        getByName("debug") { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources { noCompress += "task" }
    lint { abortOnError = false }
    packaging { jniLibs { useLegacyPackaging = false } }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":v5kernel"))
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.activity:activity-ktx:1.12.4")
    implementation("androidx.camera:camera-core:1.5.3")
    implementation("androidx.camera:camera-camera2:1.5.3")
    implementation("androidx.camera:camera-lifecycle:1.5.3")
    implementation("androidx.camera:camera-view:1.5.3")
    implementation("com.google.mediapipe:tasks-vision:1.4.0")
    // Oflayn o'zbekcha nutq (Vosk, Apache 2.0). Model ilovada bir marta yuklab olinadi.
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    implementation("com.alphacephei:vosk-android:0.3.75@aar")
    // Yaqindagi o'yinchilar (Bluetooth/Wi-Fi) va QR.
    implementation("com.google.android.gms:play-services-nearby:19.3.0")
    // Nearby eski fragment versiyasini olib keladi; ruxsat so'rash oynasi uchun yangisi kerak.
    implementation("androidx.fragment:fragment:1.8.9")
    implementation("com.google.zxing:core:3.5.3")
    // Konter kamera: haqiqiy yurish (6 erkinlik darajasi). Qo'llamaydigan telefonda sensor rejimi ishlaydi.
    implementation("com.google.ar:core:1.58.0")
}

/** Google MediaPipe modellari (Apache 2.0) build paytida yuklanadi va SHA-256 bilan tekshiriladi. */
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
    Model("pose_landmarker_lite.task", "59929e1d1ee95287735ddd833b19cf4ac46d29bc7afddbbf6753c459690d574a", listOf(
        "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task",
    )),
    Model("pose_landmarker_full.task", "5134a3aad27a58b93da0088d431f366da362b44e3ccfbe3462b3827a839011b1", listOf(
        "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_full/float16/1/pose_landmarker_full.task",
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
