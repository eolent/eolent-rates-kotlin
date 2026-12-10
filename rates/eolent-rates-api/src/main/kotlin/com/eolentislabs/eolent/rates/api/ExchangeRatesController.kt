package com.eolentislabs.eolent.rates.api

import com.eolentislabs.eolent.kernel.errors.NotFoundException
import com.eolentislabs.eolent.kernel.errors.PlatformErrors
import com.eolentislabs.eolent.kernel.errors.ProblemLocation
import com.eolentislabs.eolent.kernel.errors.ValidationException
import com.eolentislabs.eolent.kernel.errors.ValidationItem
import com.eolentislabs.eolent.rates.application.RateFilter
import com.eolentislabs.eolent.rates.application.RatePosition
import com.eolentislabs.eolent.rates.application.RateReader
import com.eolentislabs.eolent.rates.domain.ExchangeRate
import com.eolentislabs.eolent.rates.domain.Source
import com.eolentislabs.eolent.web.api.EolentList
import com.eolentislabs.eolent.web.api.ListCursors
import com.eolentislabs.eolent.web.api.ListFilter
import com.eolentislabs.eolent.web.api.ListPage
import com.eolentislabs.eolent.web.api.ListRequest
import com.eolentislabs.eolent.web.api.page
import com.eolentislabs.eolent.web.security.EolentOperation
import io.swagger.v3.oas.annotations.Parameter
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/** A published exchange rate, as the API shows it. */
public data class ExchangeRateResponse(
    val id: UUID,
    /** The publication date of the list. */
    val date: LocalDate,
    /** `cnb` or `ecb`. */
    val source: String,
    val currency: String,
    /** The number of units the rate is for. */
    val amount: Int,
    /** `cnb`: CZK per `amount` units of the currency. `ecb`: units of the currency per 1 EUR. */
    val rate: BigDecimal,
    val createdAt: Instant,
    val updatedAt: Instant,
)

private fun show(rate: ExchangeRate) =
    ExchangeRateResponse(
        rate.id,
        rate.date,
        rate.source.id,
        rate.currency,
        rate.amount,
        rate.rate.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it },
        rate.createdAt,
        rate.updatedAt,
    )

private val CURRENCY = Regex("[A-Za-z]{3}")

private fun invalid(parameter: String) = ValidationItem(PlatformErrors.Items.INVALID, ProblemLocation.Parameter(parameter))

private fun refuse(parameter: String): Nothing = throw ValidationException(listOf(invalid(parameter)))

private fun date(text: String): LocalDate? =
    text.takeIf { it.length == DATE_LENGTH }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private const val DATE_LENGTH = 10

/** The operations of the manifest (`ratesExchangeRates*`). */
@RestController
public class ExchangeRatesController(
    private val rates: RateReader,
    private val cursors: ListCursors,
) {
    @GetMapping("/api/v1/exchange-rates")
    @EolentOperation("ratesExchangeRatesList")
    @EolentList(
        filters = [ListFilter("date"), ListFilter("source"), ListFilter("currency")],
        sortable = ["date"],
        defaultSort = "-date",
    )
    public fun list(request: ListRequest): ListPage<ExchangeRateResponse> {
        val filter = filter(request)
        val ascending = !request.sort.single().descending
        val found = rates.list(filter, ascending, position(request), request.limit + 1)
        val total = if (request.includeTotal) rates.count(filter) else null
        return cursors.page(
            found.take(request.limit).map(::show),
            request,
            found.size > request.limit,
            { listOf(it.date.toString(), it.source, it.currency) },
            total,
        )
    }

    @GetMapping("/api/v1/exchange-rates/on/{date}")
    @EolentOperation("ratesExchangeRatesOnDate")
    public fun onDate(
        @PathVariable("date") day: String,
        // Optional to Spring, so that a missing one is reported with the other problems; required to a client.
        @Parameter(required = true)
        @RequestParam(required = false) currency: String?,
        @RequestParam(required = false) source: String?,
    ): ExchangeRateResponse {
        val problems = mutableListOf<ValidationItem>()
        val on = date(day)
        if (on == null) problems += invalid("date")
        val code = currency?.takeIf { CURRENCY.matches(it) }?.uppercase(Locale.ROOT)
        if (code == null) problems += required(currency, "currency")
        val from = source?.let { Source.fromId(it) }
        if (source != null && from == null) problems += invalid("source")
        if (on == null || code == null || problems.isNotEmpty()) throw ValidationException(problems)
        return show(rates.last(code, on, from) ?: throw NotFoundException())
    }

    private fun required(
        value: String?,
        parameter: String,
    ) = if (value.isNullOrEmpty()) {
        ValidationItem(PlatformErrors.Items.REQUIRED, ProblemLocation.Parameter(parameter))
    } else {
        invalid(parameter)
    }

    private fun filter(request: ListRequest): RateFilter {
        fun values(name: String) = request.equal[name]?.map { it.toString() }.orEmpty()
        val dates = values("date").map { date(it) ?: refuse("filter[date]") }
        val sources = values("source").map { Source.fromId(it)?.id ?: refuse("filter[source]") }
        val currencies = values("currency").map { if (CURRENCY.matches(it)) it.uppercase(Locale.ROOT) else refuse("filter[currency]") }
        return RateFilter(dates.toSet(), sources.toSet(), currencies.toSet())
    }

    private fun position(request: ListRequest): RatePosition? {
        val values = request.after.takeIf { it.isNotEmpty() } ?: return null
        val on = values.takeIf { it.size == POSITION }?.let { date(it[0]) }
        return on?.let { RatePosition(it, values[1], values[2]) } ?: refuse("cursor")
    }

    private companion object {
        const val POSITION = 3
    }
}
