// Server ilova bilan bitta koddan yig'iladi: core/net. Alohida kutubxona yo'q.
plugins { id("org.jetbrains.kotlin.jvm") version "2.2.20"; application }
repositories { mavenCentral() }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
sourceSets["main"].kotlin.srcDir("../core/src/main/kotlin/uz/m1/core/net")
application { mainClass.set("uz.m1.core.net.Server"); applicationDefaultJvmArgs = listOf("-Xmx300m", "-XX:+UseSerialGC") }
