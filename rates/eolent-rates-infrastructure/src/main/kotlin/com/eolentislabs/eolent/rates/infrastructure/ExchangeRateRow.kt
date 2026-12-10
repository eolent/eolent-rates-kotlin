package com.eolentislabs.eolent.rates.infrastructure

import com.eolentislabs.eolent.data.TenantScopedEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// Tenant-scoped (Hibernate adds the tenant to every statement) and open, so that Hibernate can make lazy proxies.
@Entity
@Table(name = "rates_exchange_rate")
internal open class ExchangeRateRow(
    @field:Id open var id: UUID = UUID(0, 0),
    @field:Column(name = "date", nullable = false) open var date: LocalDate = LocalDate.EPOCH,
    @field:Column(nullable = false, length = 20) open var source: String = "",
    @field:Column(nullable = false, length = 3) open var currency: String = "",
    @field:Column(nullable = false) open var amount: Int = 1,
    @field:Column(nullable = false, precision = 18, scale = 6) open var rate: BigDecimal = BigDecimal.ONE,
    @field:Column(name = "created_at", nullable = false) open var createdAt: Instant = Instant.EPOCH,
    @field:Column(name = "updated_at", nullable = false) open var updatedAt: Instant = Instant.EPOCH,
) : TenantScopedEntity()
