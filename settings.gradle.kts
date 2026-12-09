pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "MurodAI"
include(":app")

// GGUF (llama.cpp) dvigateli — NDK bilan yig'iladi. gradle.properties: murod.llama=false bilan o'chiriladi.
val llamaEnabled = providers.gradleProperty("murod.llama").orNull?.toBoolean() ?: true
if (llamaEnabled) include(":llama")
