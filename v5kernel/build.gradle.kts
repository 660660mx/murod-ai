import org.gradle.api.tasks.testing.logging.TestExceptionFormat

// v5 kuzatuv yadrosi: Android'siz toza Kotlin, shuning uchun har mantiq JVM'da sinaladi.
plugins { id("org.jetbrains.kotlin.jvm") }

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies { testImplementation("junit:junit:4.13.2") }

tasks.test {
    testLogging { events("failed"); exceptionFormat = TestExceptionFormat.FULL }
}
