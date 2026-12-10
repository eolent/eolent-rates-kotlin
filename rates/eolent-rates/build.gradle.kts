plugins { id("eolent.kotlin-library") }

description =
    "Eolent Rates module: exchange rates of the Czech National Bank and the European Central Bank. The artifact an application installs."

dependencies {
    api(project(":rates:eolent-rates-api"))
    // What runs the load jobs and stores the module's settings.
    api(libs.eolent.jobs)
    api(libs.eolent.settings)
}
