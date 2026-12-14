plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val liteRtEnabled = (findProperty("murod.litert") as String?)?.toBoolean() ?: true
val llamaEnabled = (findProperty("murod.llama") as String?)?.toBoolean() ?: true

android {
    namespace = "com.murodai.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.murodai.app"
        minSdk = 33
        targetSdk = 35
        versionCode = 11
        versionName = "1.1.0-buildx"
        ndk { abiFilters += listOf("arm64-v8a") }
        buildConfigField("boolean", "LITERT_ENABLED", liteRtEnabled.toString())
        buildConfigField("boolean", "LLAMA_ENABLED", llamaEnabled.toString())
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets["main"].java.srcDir(if (liteRtEnabled) "src/litert/kotlin" else "src/nolitert/kotlin")
    sourceSets["main"].java.srcDir(if (llamaEnabled) "src/llama/kotlin" else "src/nollama/kotlin")
    packaging {
        // llama.cpp backend'lari nativeLibraryDir'dan dlopen qilinadi: kutubxonalar ochiq holda o'rnatilishi kerak
        jniLibs { useLegacyPackaging = true }
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.image.labeling)
    if (liteRtEnabled) implementation(libs.litertlm.android)
    if (llamaEnabled) implementation(project(":llama"))
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
