package com.example.library.plugins

import com.example.library.cache.BookCache
import com.example.library.database.DatabaseFactory
import com.example.library.models.HealthResponse
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.metrics.micrometer.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry

fun Application.configureMetrics(): PrometheusMeterRegistry {
    val prometheusRegistry = PrometheusMeterRegistry(PrometheusConfig.DEFAULT)
    install(MicrometerMetrics) {
        registry = prometheusRegistry
    }
    return prometheusRegistry
}

fun Route.healthAndMetricsRoutes(
    bookCache: BookCache,
    prometheusRegistry: PrometheusMeterRegistry
) {
    get("/") {
        call.respond(
            mapOf(
                "service" to "Library Management & Book Lending Microservice",
                "version" to "1.0.0",
                "endpoints" to "/health, /metrics, /metrics/cache, /api/auth, /api/books, /api/members, /api/loans"
            )
        )
    }

    get("/health") {
        val dbUp = DatabaseFactory.isHealthy()
        val status = if (dbUp) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable
        call.respond(
            status,
            HealthResponse(
                service = "library-service",
                status = if (dbUp) "UP" else "DOWN",
                database = if (dbUp) "UP" else "DOWN",
                cachedBooks = bookCache.getStats().cachedByIdSize,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    get("/metrics/cache") {
        call.respond(bookCache.getStats())
    }

    get("/metrics") {
        call.respondText(
            prometheusRegistry.scrape(),
            ContentType.parse("text/plain; version=0.0.4; charset=utf-8")
        )
    }
}
