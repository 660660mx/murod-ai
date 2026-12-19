import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins { id("org.jetbrains.kotlin.jvm") }

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies { testImplementation("junit:junit:4.13.2") }

tasks.test {
    maxHeapSize = "2g"
    // Codemagic'da (-Pci): yiqilgan sinov APK yig'ishni to'xtatmaydi, lekin oxirida qisqa ro'yxat chiqadi.
    ignoreFailures = providers.gradleProperty("ci").isPresent
    testLogging { events("failed"); exceptionFormat = TestExceptionFormat.SHORT; showStackTraces = false; showCauses = false; showStandardStreams = false }
    val failed = mutableListOf<String>()
    afterTest(KotlinClosure2<TestDescriptor, TestResult, Unit>({ d, r ->
        if (r.resultType == TestResult.ResultType.FAILURE) failed += "${d.className?.substringAfterLast('.')} > ${d.name}: ${r.exception?.toString()?.take(300)}"
    }))
    afterSuite(KotlinClosure2<TestDescriptor, TestResult, Unit>({ d, r ->
        if (d.parent == null) { println("==== SINOVLAR: ${r.testCount} ta, o'tdi ${r.successfulTestCount}, yiqildi ${r.failedTestCount} ===="); failed.forEach { println("YIQILDI: $it") } }
    }))
}
