# eolent-rates-kotlin

The **Rates** add-on module of [Eolent](https://github.com/eolent/eolent) for Kotlin and Spring Boot, on PostgreSQL and MySQL: the exchange rates the Czech National Bank and the European Central Bank publish, loaded by scheduled jobs, and the rate of a currency on a date.

It implements the hub's specification (PRD `docs/prd/rates.md`, ERD `docs/erd/rates.md`, [ADR 0013](https://github.com/eolent/eolent/blob/main/docs/adr/0013-add-on-modules.md)), next to [eolent-rates-dotnet](https://github.com/eolent/eolent-rates-dotnet) and eolent-rates-react.

It builds on the released artifacts of [eolent-kotlin](https://github.com/eolent/eolent-kotlin) (Maven Central, group `com.eolentislabs.eolent`); the kernel is not here.

## Status

Alpha, in development. Nothing is released or published yet.

## Build

JDK 25 and Docker (the database tests start PostgreSQL and MySQL with Testcontainers).

```bash
./gradlew build                     # compile (warnings are errors), ktlint, detekt, tests on PostgreSQL 18
./gradlew test -Peolent.db=mysql:9.7
```

Licence: Apache-2.0.
