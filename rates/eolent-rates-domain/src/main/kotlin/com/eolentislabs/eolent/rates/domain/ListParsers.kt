package com.eolentislabs.eolent.rates.domain

import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.StringReader
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** Reads the Czech National Bank's `daily.txt`: `08 Dec 2026 #235`, a header line, then one row per currency. */
public object CnbList {
    private val FIRST_LINE = Regex("""(\d{2} [A-Z][a-z]{2} \d{4}) #\d+""")
    private val DATE = DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private const val HEADER = "Country|Currency|Amount|Code|Rate"
    private const val FIELDS = 5

    public fun parse(body: String): PublishedList {
        val lines =
            body
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
        val first =
            lines.firstOrNull()?.let { FIRST_LINE.matchEntire(it) }
                ?: malformed("The first line is not a date and a sequence number.")
        val date =
            try {
                LocalDate.parse(first.groupValues[1], DATE)
            } catch (exception: DateTimeParseException) {
                malformed("Not a date: \"${first.groupValues[1]}\".", exception)
            }
        if (lines.getOrNull(1) != HEADER) malformed("The second line is not the header \"$HEADER\".")
        val rates =
            lines.drop(2).map { line ->
                val fields = line.split('|')
                if (fields.size != FIELDS) malformed("Not a rate row: \"$line\".")
                publishedRate(fields[3], fields[2], fields[4])
            }
        return publishedList(date, rates)
    }
}

/** Reads the European Central Bank's `eurofxref-daily.xml`: units of each currency per 1 EUR. */
public object EcbList {
    public fun parse(body: String): PublishedList {
        val cubes = cubes(body)
        val dated =
            cubes.filter { it.hasAttribute("time") }.singleOrNull()
                ?: malformed("The file does not name exactly one day.")
        val date =
            try {
                LocalDate.parse(dated.getAttribute("time"))
            } catch (exception: DateTimeParseException) {
                malformed("Not a date: \"${dated.getAttribute("time")}\".", exception)
            }
        val rates =
            cubes.filter { it.hasAttribute("currency") }.map { publishedRate(it.getAttribute("currency"), "1", it.getAttribute("rate")) }
        return publishedList(date, rates)
    }

    // No document type is accepted, so the file can name no entity and nothing outside itself.
    private fun cubes(body: String): List<Element> {
        val factory = DocumentBuilderFactory.newDefaultInstance()
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        factory.isNamespaceAware = true
        val builder = factory.newDocumentBuilder()
        // The default handler prints to the console before it throws.
        builder.setErrorHandler(DefaultHandler())
        val document =
            try {
                builder.parse(InputSource(StringReader(body)))
            } catch (exception: SAXException) {
                malformed("The file is not XML.", exception)
            }
        val nodes = document.getElementsByTagNameNS("*", "Cube")
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }
}
