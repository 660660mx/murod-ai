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
        versionName = "1.0.0"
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
}

/** Google'ning qo'l modeli build paytida yuklanadi va nazorat yig'indisi bilan tekshiriladi. */
val handModel = layout.projectDirectory.file("src/main/assets/hand_landmarker.task").asFile
val downloadHandModel = tasks.register("downloadHandModel") {
    val target = handModel
    val expected = "fbc2a30080c3c557093b5ddfc334698132eb341044ccee322ccf8bcf3607cde1"
    val sources = listOf(
        "https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task",
        "https://huggingface.co/litert-community/MediaPipe-HandLandmarker-Full/resolve/main/hand_landmarker.task",
    )
    outputs.file(target)
    doLast {
        fun hash(b: ByteArray) =
            MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
        if (target.exists() && hash(target.readBytes()) == expected) return@doLast
        target.parentFile.mkdirs()
        for (url in sources) {
            val bytes = runCatching { URI(url).toURL().openStream().use { it.readBytes() } }.getOrNull()
            if (bytes != null && hash(bytes) == expected) {
                target.writeBytes(bytes)
                return@doLast
            }
            logger.warn("Model mos kelmadi yoki yuklanmadi: $url")
        }
        throw GradleException("Qo'l modeli yuklanmadi (hand_landmarker.task)")
    }
}
tasks.named("preBuild") { dependsOn(downloadHandModel) }
