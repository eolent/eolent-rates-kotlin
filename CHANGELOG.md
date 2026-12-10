# Changelog

All notable changes to this repository. The format follows [Keep a Changelog](https://keepachangelog.com); versions follow [SemVer](https://semver.org).

## [Unreleased]

- The Kotlin implementation of the Rates add-on module (hub `docs/prd/rates.md`): the rates of the Czech National Bank and the European Central Bank, loaded per tenant by scheduled jobs, the rate of a currency on a date, and the contract for other modules. PostgreSQL and MySQL. Nothing is released yet.
- API: `GET /api/v1/exchange-rates` and `GET /api/v1/exchange-rates/on/{date}`, the same contract as the .NET module.
- Not in this version: corrections of an already published list are not picked up.
