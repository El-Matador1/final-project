package com.example.library

import com.example.library.auth.configureJwt
import com.example.library.cache.BookCache
import com.example.library.database.DatabaseFactory
import com.example.library.plugins.*
import com.example.library.repositories.*
import com.example.library.routes.*
import com.example.library.services.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*

class AppDependencies(
    val userRepository: UserRepository = PostgresUserRepository(),
    val bookRepository: BookRepository = PostgresBookRepository(),
    val memberRepository: MemberRepository = PostgresMemberRepository(),
    val loanRepository: LoanRepository = PostgresLoanRepository(),
    val bookCache: BookCache = BookCache()
) {
    val authService: AuthService = AuthService(userRepository)
    val bookService: BookService = BookService(bookRepository, bookCache)
    val memberService: MemberService = MemberService(memberRepository)
    val loanService: LoanService = LoanService(loanRepository, bookRepository, memberRepository, bookCache)
}

fun Application.module(
    deps: AppDependencies = AppDependencies(),
    initDatabase: Boolean = true
) {
    if (initDatabase) {
        DatabaseFactory.init()
    }

    val prometheusRegistry = configureMetrics()
    configureLogging()
    configureErrorHandling()
    configureJwt()
    install(ContentNegotiation) {
        json()
    }

    routing {
        healthAndMetricsRoutes(deps.bookCache, prometheusRegistry)
        authRoutes(deps.authService)
        bookRoutes(deps.bookService)
        memberRoutes(deps.memberService)
        loanRoutes(deps.loanService)
    }
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    embeddedServer(Netty, port = port, host = "0.0.0.0") {
        module()
    }.start(wait = true)
}
