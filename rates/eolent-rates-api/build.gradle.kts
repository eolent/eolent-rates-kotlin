plugins { id("eolent.kotlin-library") }

description = "Eolent Rates module, HTTP API: the operations, the load jobs, the module's manifest and messages."

dependencies {
    api(project(":rates:eolent-rates-infrastructure"))
    api(libs.eolent.kernel.web)
    api(libs.eolent.kernel.jobs)
    compileOnly("jakarta.servlet:jakarta.servlet-api")
}

dependencies {
    testImplementation(libs.eolent.kernel.data.postgresql)
    testImplementation(libs.eolent.kernel.data.mysql)
    testImplementation(libs.eolent.tenants)
    testImplementation(libs.eolent.identity)
    testImplementation(libs.eolent.audit)
    testImplementation(libs.eolent.localization)
    testImplementation(libs.eolent.jobs)
    testImplementation(libs.eolent.settings)
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc")
    testImplementation("org.springframework.boot:spring-boot-starter-jdbc")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-resttestclient")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-mysql")
    // GPLv2 with the Universal FOSS Exception: test scope only (hub ADR 0014, decision 5).
    testRuntimeOnly("com.mysql:mysql-connector-j")
}

tasks.test {
    // One database per run, like the kernel's data contracts: -Peolent.db=postgres:18 (or mysql:9.7, ...).
    systemProperty("eolent.db", providers.gradleProperty("eolent.db").getOrElse("postgres:18"))
    // The check against the real sources, for a maintainer only: -Peolent.live=true. CI never sets it.
    systemProperty("eolent.live", providers.gradleProperty("eolent.live").getOrElse("false"))
}
