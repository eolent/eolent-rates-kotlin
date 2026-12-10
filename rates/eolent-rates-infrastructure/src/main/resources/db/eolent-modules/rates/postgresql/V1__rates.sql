-- The tables of the Rates module (hub docs/erd/rates.md). No foreign key between them or to another module.
-- rates_exchange_rate is tenant data; rates_fetched_files holds the public files as published, with no tenant.
create table rates_exchange_rate (
    id uuid not null primary key,
    tenant_id uuid not null,
    date date not null,
    source varchar(20) not null,
    currency varchar(3) not null,
    amount int not null,
    rate decimal(18, 6) not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    -- The natural key a load upserts by (L3).
    constraint uq_rates_exchange_rate unique (tenant_id, date, source, currency),
    constraint ck_rates_exchange_rate_source check (source in ('cnb', 'ecb')),
    constraint ck_rates_exchange_rate_amount check (amount > 0),
    constraint ck_rates_exchange_rate_rate check (rate > 0)
);
-- "The last rate on or before a date" (Q2).
create index ix_rates_exchange_rate_last on rates_exchange_rate (tenant_id, source, currency, date);

create table rates_fetched_files (
    source varchar(20) not null,
    requested_date date not null,
    body text not null,
    fetched_at timestamp(6) with time zone not null,
    primary key (source, requested_date)
);
