pluginManagement { includeBuild("build-logic") }

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        // The nightly build against the kernel's main: the kernel built from a checkout, published to a folder
        // (-Peolent.repository=<folder>); only a project that names the folder looks there.
        providers.gradleProperty("eolent.repository").orNull?.let { maven { url = uri(it) } }
    }
}

rootProject.name = "eolent-rates-kotlin"

include(":rates:eolent-rates-domain")
include(":rates:eolent-rates-contracts")
include(":rates:eolent-rates-application")
include(":rates:eolent-rates-infrastructure")
include(":rates:eolent-rates-api")
include(":rates:eolent-rates")
