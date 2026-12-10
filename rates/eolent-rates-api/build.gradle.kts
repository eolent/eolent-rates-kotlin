plugins { id("eolent.kotlin-library") }

description = "Eolent Rates module, HTTP API: the operations, the load jobs, the module's manifest and messages."

dependencies {
    api(project(":rates:eolent-rates-infrastructure"))
    api(libs.eolent.kernel.web)
    compileOnly("jakarta.servlet:jakarta.servlet-api")
}
