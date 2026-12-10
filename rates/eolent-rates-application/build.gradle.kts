plugins { id("eolent.kotlin-library") }

description = "Eolent Rates module, application layer: loading, reading and the store ports."

dependencies {
    api(project(":rates:eolent-rates-domain"))
    api(project(":rates:eolent-rates-contracts"))
    api(libs.eolent.kernel)
}
