# Changelog

All notable changes to this repository. The format follows [Keep a Changelog](https://keepachangelog.com); versions follow [SemVer](https://semver.org).

## [Unreleased]

## 0.2.0-alpha.8

The first release of Rates for Kotlin, on the version line of eolent-kotlin `0.2.0-alpha.8` (hub ADR 0024); the .NET and React modules are at `0.2.0-alpha.9`, because the Kotlin kernel has no `0.2.0-alpha.9` release and the contract is the same. Built on the released kernel `0.2.0-alpha.8`.

- The Kotlin implementation of the Rates add-on module (hub `docs/prd/rates.md`): the rates of the Czech National Bank and the European Central Bank, loaded per tenant by scheduled jobs, the rate of a currency on a date, and the contract for other modules. PostgreSQL and MySQL.
- API: `GET /api/v1/exchange-rates` and `GET /api/v1/exchange-rates/on/{date}`, the same contract as the .NET module.
- Not in this version: corrections of an already published list are not picked up.

**Upgrade:** there is no earlier release on Maven Central, so a new installation adds `com.eolentislabs.eolent:eolent-rates:0.2.0-alpha.8`. For a build of this repository:

- Change the version of `eolent-rates` to `0.2.0-alpha.8` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.8` kernel.
