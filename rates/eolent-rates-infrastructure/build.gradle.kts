plugins { id("eolent.kotlin-library") }

description = "Eolent Rates module, infrastructure: the tables (PostgreSQL and MySQL), the stores and the clients of the sources."

dependencies {
    api(project(":rates:eolent-rates-application"))
    api(libs.eolent.kernel.data)
    api(libs.eolent.kernel.http)
}
