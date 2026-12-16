# eolent-rates-kotlin

The **Rates** add-on module of [Eolent](https://github.com/eolent/eolent) for Kotlin and Spring Boot, on PostgreSQL and MySQL: the exchange rates the Czech National Bank and the European Central Bank publish, loaded by scheduled jobs, and the rate of a currency on a date.

It implements the hub's specification (PRD `docs/prd/rates.md`, ERD `docs/erd/rates.md`, [ADR 0013](https://github.com/eolent/eolent/blob/main/docs/adr/0013-add-on-modules.md)), next to [eolent-rates-dotnet](https://github.com/eolent/eolent-rates-dotnet) and eolent-rates-react.

It builds on the released artifacts of [eolent-kotlin](https://github.com/eolent/eolent-kotlin) (Maven Central, group `com.eolentislabs.eolent`); the kernel is not here.

## Use

Add `com.eolentislabs.eolent:eolent-rates` to a Spring Boot application of Eolent with its data layer (PostgreSQL or MySQL) and the tenants and identity modules. It brings the jobs and settings modules, which run the loads and hold the settings.

| | |
|---|---|
| Operations | `GET /api/v1/exchange-rates` (`filter[date]`, `filter[source]`, `filter[currency]`, newest first); `GET /api/v1/exchange-rates/on/{date}?currency=EUR&source=cnb` (the last rate published on or before the day; without `source`, the first of the tenant's sources) |
| Contracts | `ExchangeRates.onDate(date, currency, source)` in `eolent-rates-contracts` |
| Permissions | `Rates.Rates.Read`, `Rates.Jobs.Run` |
| Jobs | `Rates.Cnb.Load` (15:00 Prague, Czech working days), `Rates.Ecb.Load` (16:30 Berlin, TARGET days), both per tenant, 8 attempts |
| Settings | `Rates.Sources` (tenant, `cnb` by default; `cnb,ecb`), `Rates.Cnb.BaseAddress`, `Rates.Ecb.BaseAddress` (deployment) |
| Properties | `eolent.rates.attempt-timeout` (10 s) |

The rates are the sources' own: show the source with them ("Source: the CNB"; "Source: European Central Bank; rates are for information, not for transactions").

## Limits

- A load reads the day's list only: no history is filled in.
- A correction a source makes to an already published list is not picked up (PRD section 8): the file of a day is fetched once and kept, and no rate is entered or corrected by hand.
- An unknown id in `Rates.Sources` is refused by the load (the run fails and names it), not when the setting is written, because the kernel has no check of a setting's value: after changing it, look at the next run on the jobs screen. Until it is fixed, a rate on a date asked without `source` is not found.
- The files kept in `rates_fetched_files` are not pruned yet: the table grows by a few kilobytes per source and publication day. The rates are copied into the tenants' tables, so an operator may delete old rows.
- "Fetched once" holds within one application instance; instances that fetch at the same moment make one call each.

## Status

Alpha, in development. Nothing is released or published yet.

## Build

JDK 25 and Docker (the database tests start PostgreSQL and MySQL with Testcontainers).

```bash
./gradlew build                     # compile (warnings are errors), ktlint, detekt, tests on PostgreSQL 18
./gradlew test -Peolent.db=mysql:9.7
# For a maintainer, never in CI: the real sources still answer files the module reads.
./gradlew :rates:eolent-rates-api:test -Peolent.live=true --tests '*LiveSourcesTest'
```

The CNB check was last run by hand on 2026-12-15 against the real CNB: the list for that day (30 rows, EUR for 1 unit) was fetched and read by `CnbRateSource`. It covers fetching and reading a list only, not the scheduled job, the database or the API; the ECB source was not run that day, and CI never runs any of it. Run it again when a bank changes its file.

Licence: Apache-2.0.
