package com.eolentislabs.eolent.rates.infrastructure

import com.eolentislabs.eolent.rates.application.RateSource
import com.eolentislabs.eolent.rates.domain.CnbList
import com.eolentislabs.eolent.rates.domain.EcbList
import com.eolentislabs.eolent.rates.domain.MalformedListException
import com.eolentislabs.eolent.rates.domain.PublishedList
import com.eolentislabs.eolent.rates.domain.Source
import org.springframework.web.client.RestClient
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// The published files are a few kilobytes; a much larger answer is not one of them.
private const val MAX_FILE = 1_000_000

// Only a 2xx answer is the file: a redirect is not followed and its body is no list, and a 4xx fails the attempt too.
private fun RestClient.file(
    source: Source,
    uri: String,
    vararg variables: Any,
): String {
    val body =
        get()
            .uri(uri, *variables)
            .retrieve()
            .onStatus({ !it.is2xxSuccessful }) { _, response ->
                throw MalformedListException("The source ${source.id} answered ${response.statusCode.value()}.")
            }.body(ByteArray::class.java) ?: ByteArray(0)
    if (body.size > MAX_FILE) throw MalformedListException("The answer of ${source.id} is larger than $MAX_FILE bytes.")
    return body.toString(Charsets.UTF_8)
}

private const val CNB_PATH =
    "/en/financial-markets/foreign-exchange-market/central-bank-exchange-rate-fixing/central-bank-exchange-rate-fixing/daily.txt"

/** The Czech National Bank's list of a day: `daily.txt?date=DD.MM.YYYY` under the base address of the client. */
public class CnbRateSource(
    private val client: RestClient,
) : RateSource {
    override val source: Source = Source.CNB

    override fun fetch(date: LocalDate): String = client.file(source, "$CNB_PATH?date={date}", DATE.format(date))

    override fun parse(body: String): PublishedList = CnbList.parse(body)

    private companion object {
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    }
}

/** The European Central Bank's latest list: `eurofxref-daily.xml` under the base address of the client. */
public class EcbRateSource(
    private val client: RestClient,
) : RateSource {
    override val source: Source = Source.ECB

    override fun fetch(date: LocalDate): String = client.file(source, "/stats/eurofxref/eurofxref-daily.xml")

    override fun parse(body: String): PublishedList = EcbList.parse(body)
}
