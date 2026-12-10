package com.eolentislabs.eolent.rates.api

import com.eolentislabs.eolent.kernel.security.Caller
import com.eolentislabs.eolent.kernel.security.PrincipalKind
import com.sun.net.httpserver.HttpServer
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.test.context.DynamicPropertyRegistry
import org.testcontainers.containers.JdbcDatabaseContainer
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.postgresql.PostgreSQLContainer
import java.net.InetSocketAddress
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/** The host of the tests: Boot with every Eolent auto-configuration on the classpath (the platform modules and Rates). */
@SpringBootConfiguration(proxyBeanMethods = false)
@EnableAutoConfiguration
open class RatesHost

/** The database of this run: -Peolent.db=postgres:18 (or mysql:9.7). */
object RatesDatabase {
    private val image: String = System.getProperty("eolent.db")?.takeIf { it.isNotBlank() } ?: "postgres:18"

    private val container: JdbcDatabaseContainer<*> by lazy {
        val db: JdbcDatabaseContainer<*> =
            when {
                image.startsWith("postgres:") -> PostgreSQLContainer(image)
                image.startsWith("mysql:") -> MySQLContainer(image)
                else -> error("Unknown database image $image")
            }
        db.also { it.start() }
    }

    fun register(registry: DynamicPropertyRegistry) {
        registry.add("spring.datasource.url") { container.jdbcUrl }
        registry.add("spring.datasource.username") { container.username }
        registry.add("spring.datasource.password") { container.password }
    }
}

/** A recorded response of a source (`src/test/resources/recorded`). */
fun recorded(path: String): String =
    checkNotNull(RatesHost::class.java.getResource("/recorded/$path")) { "No recorded file $path." }.readText()

/** What the fake source answers a request with. */
class Reply(
    val body: String,
    val status: Int = 200,
    val delayMillis: Long = 0,
)

/** Stands for the CNB and the ECB on loopback: no test calls a real service. */
object FakeSources {
    private val CNB_DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu")

    const val CNB_PATH =
        "/en/financial-markets/foreign-exchange-market/central-bank-exchange-rate-fixing/central-bank-exchange-rate-fixing/daily.txt"
    const val ECB_PATH = "/stats/eurofxref/eurofxref-daily.xml"

    /** Every request, as path and query. */
    val calls = CopyOnWriteArrayList<String>()

    /** The CNB's answer for the day asked for. */
    @Volatile var cnb: (LocalDate) -> Reply = { Reply("", NOT_FOUND) }

    @Volatile var ecb: () -> Reply = { Reply("", NOT_FOUND) }

    private val server: HttpServer =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool { Thread(it).apply { isDaemon = true } }
            createContext("/") { exchange ->
                val uri = exchange.requestURI
                calls += uri.path + (uri.query?.let { "?$it" } ?: "")
                val reply =
                    when (uri.path) {
                        "/cnb$CNB_PATH" -> cnb(LocalDate.parse(uri.query.removePrefix("date="), CNB_DATE))
                        "/ecb$ECB_PATH" -> ecb()
                        else -> Reply("", NOT_FOUND)
                    }
                Thread.sleep(reply.delayMillis)
                val bytes = reply.body.toByteArray()
                exchange.sendResponseHeaders(reply.status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

    val port: Int get() = server.address.port

    fun url(path: String): String = "http://127.0.0.1:$port/$path"

    private const val NOT_FOUND = 404
}

object Principals {
    val TENANT_A: UUID = UUID.fromString("6b1f0f7e-3b0e-4b8c-8f6f-1a2d6f7c9e10")
    val TENANT_B: UUID = UUID.fromString("6b1f0f7e-3b0e-4b8c-8f6f-1a2d6f7c9e11")
    private val ADMINISTRATOR_A: UUID = UUID.fromString("0192f000-0000-7000-8000-00000000000a")
    private val NOBODY_A: UUID = UUID.fromString("0192f000-0000-7000-8000-00000000000b")
    private val ADMINISTRATOR_B: UUID = UUID.fromString("0192f000-0000-7000-8000-00000000000c")

    val ADMIN = Caller(PrincipalKind.USER, ADMINISTRATOR_A, TENANT_A)
    val NOBODY = Caller(PrincipalKind.USER, NOBODY_A, TENANT_A)
    val ADMIN_B = Caller(PrincipalKind.USER, ADMINISTRATOR_B, TENANT_B)
}
