# Changelog

All notable changes to this repository. The format follows [Keep a Changelog](https://keepachangelog.com); versions follow [SemVer](https://semver.org).

## [Unreleased]

## 0.2.0-alpha.20

On the shared version line with eolent-kotlin, eolent-dotnet and eolent-react `0.2.0-alpha.20` (hub ADR 0024). Built on the released kernel `0.2.0-alpha.20`. The module is unchanged: no change in its code, API or manifest beyond the version.

- Kernel `0.2.0-alpha.20`.
- The copies of the .NET module's manifest and OpenAPI description (`dotnet-ref.txt`) are at the eolent-rates-dotnet `0.2.0-alpha.20` release commit; `hub-ref.txt` is the hub commit that the kernel `0.2.0-alpha.20` release pinned.

**Upgrade:** change the version of `eolent-rates` to `0.2.0-alpha.20` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.20` kernel.

## 0.2.0-alpha.19

On the shared version line with eolent-kotlin, eolent-dotnet and eolent-react `0.2.0-alpha.19` (hub ADR 0024). Built on the released kernel `0.2.0-alpha.19`. The module is unchanged: no change in its code, API or manifest beyond the version.

- Kernel `0.2.0-alpha.19`.
- The copies of the .NET module's manifest and OpenAPI description (`dotnet-ref.txt`) are at the eolent-rates-dotnet `0.2.0-alpha.19` release commit; `hub-ref.txt` is the hub's `main` commit at the time of this release.

**Upgrade:** change the version of `eolent-rates` to `0.2.0-alpha.19` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.19` kernel.

## 0.2.0-alpha.18

On the shared version line with eolent-kotlin, eolent-dotnet and eolent-react `0.2.0-alpha.18` (hub ADR 0024). Built on the released kernel `0.2.0-alpha.18`. The module is unchanged: no change in its code, API or manifest beyond the version.

- Kernel `0.2.0-alpha.18`.
- The copies of the .NET module's manifest and OpenAPI description (`dotnet-ref.txt`) are at the eolent-rates-dotnet `0.2.0-alpha.18` release commit; `hub-ref.txt` is the hub commit of the kernel's `0.2.0-alpha.18` line.

**Upgrade:** change the version of `eolent-rates` to `0.2.0-alpha.18` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.18` kernel.

## 0.2.0-alpha.17

On the shared version line with eolent-kotlin, eolent-dotnet and eolent-react `0.2.0-alpha.17` (hub ADR 0024). Built on the released kernel `0.2.0-alpha.17`. The module is unchanged: no change in its code, API or manifest beyond the version.

- Kernel `0.2.0-alpha.17`.
- The copies of the .NET module's manifest and OpenAPI description (`dotnet-ref.txt`) are at the eolent-rates-dotnet `0.2.0-alpha.17` release commit; `hub-ref.txt` is the hub commit of the kernel's `0.2.0-alpha.17`.

**Upgrade:** change the version of `eolent-rates` to `0.2.0-alpha.17` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.17` kernel.

## 0.2.0-alpha.15

On the shared version line with eolent-kotlin, eolent-dotnet and eolent-react `0.2.0-alpha.15` (hub ADR 0024). Built on the released kernel `0.2.0-alpha.15`. The module is unchanged: no change in its code, API or manifest beyond the version.

- Kernel `0.2.0-alpha.15`.
- The copies of the .NET module's manifest and OpenAPI description (`dotnet-ref.txt`) are at eolent-rates-dotnet `0.2.0-alpha.15`; `hub-ref.txt` is the hub commit of the kernel's `0.2.0-alpha.15`.

**Upgrade:** change the version of `eolent-rates` to `0.2.0-alpha.15` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.15` kernel.

## 0.2.0-alpha.14

On the shared version line with eolent-kotlin, eolent-dotnet and eolent-react `0.2.0-alpha.14` (hub ADR 0024). Built on the released kernel `0.2.0-alpha.14`. The module is unchanged: no change in its code, API or manifest beyond the version.

- Kernel `0.2.0-alpha.14`.
- The copies of the .NET module's manifest and OpenAPI description (`dotnet-ref.txt`) are at eolent-rates-dotnet `0.2.0-alpha.14`; `hub-ref.txt` is the hub commit of the kernel's `0.2.0-alpha.14`.

**Upgrade:** change the version of `eolent-rates` to `0.2.0-alpha.14` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.14` kernel.

## 0.2.0-alpha.13

The first release of Rates for Kotlin on Maven Central, on the shared version line with eolent-kotlin, eolent-dotnet and eolent-react `0.2.0-alpha.13` (hub ADR 0024). Built on the released kernel `0.2.0-alpha.13`. `0.2.0-alpha.9` was never published; this release replaces it.

- The Kotlin implementation of the Rates add-on module (hub `docs/prd/rates.md`): the rates of the Czech National Bank and the European Central Bank, loaded per tenant by scheduled jobs, the rate of a currency on a date, and the contract for other modules. PostgreSQL and MySQL.
- API: `GET /api/v1/exchange-rates` and `GET /api/v1/exchange-rates/on/{date}`, the same contract as the .NET module (checked against eolent-rates-dotnet at the commit in `dotnet-ref.txt`).
- Kernel `0.2.0-alpha.13`: the tests build `JobTargets` with `builtInTenantId` (the kernel removed `fixedTenantId`, hub plan `remove-fixed-tenant`). No change in the module's own code.
- Not in this version: corrections of an already published list are not picked up.

**Upgrade:** there is no earlier release on Maven Central, so a new installation adds `com.eolentislabs.eolent:eolent-rates:0.2.0-alpha.13`. For a build of this repository:

- Change the version of `eolent-rates` to `0.2.0-alpha.13` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.13` kernel.

## 0.2.0-alpha.9

The first release of Rates for Kotlin, on the shared version line with eolent-kotlin, eolent-dotnet and eolent-react `0.2.0-alpha.9` (hub ADR 0024). Built on the released kernel `0.2.0-alpha.9`.

- The Kotlin implementation of the Rates add-on module (hub `docs/prd/rates.md`): the rates of the Czech National Bank and the European Central Bank, loaded per tenant by scheduled jobs, the rate of a currency on a date, and the contract for other modules. PostgreSQL and MySQL.
- API: `GET /api/v1/exchange-rates` and `GET /api/v1/exchange-rates/on/{date}`, the same contract as the .NET module.
- Not in this version: corrections of an already published list are not picked up.

**Upgrade:** there is no earlier release on Maven Central, so a new installation adds `com.eolentislabs.eolent:eolent-rates:0.2.0-alpha.9`. For a build of this repository:

- Change the version of `eolent-rates` to `0.2.0-alpha.9` (the one version for all of Eolent, hub ADR 0024); it needs the `0.2.0-alpha.9` kernel.
