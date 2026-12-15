package com.example.library.database

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.mindrot.jbcrypt.BCrypt
import java.time.LocalDateTime

object DatabaseFactory {

    fun init(
        jdbcUrl: String = System.getenv("DATABASE_URL") ?: "jdbc:postgresql://localhost:5432/librarydb",
        user: String = System.getenv("DATABASE_USER") ?: "postgres",
        password: String = System.getenv("DATABASE_PASSWORD") ?: "secret",
        driverClassName: String = "org.postgresql.Driver",
        seedDefaultData: Boolean = true
    ) {
        val config = HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            this.driverClassName = driverClassName
            this.username = user
            this.password = password
            maximumPoolSize = 10
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        }

        val dataSource = HikariDataSource(config)
        Database.connect(dataSource)

        transaction {
            SchemaUtils.create(Users, Books, Members, Loans)
            if (seedDefaultData) {
                seedUsers()
                seedInitialCatalog()
            }
        }
    }

    private fun seedUsers() {
        if (Users.selectAll().count() > 0) return
        val now = LocalDateTime.now()
        Users.insert {
            it[username] = "admin"
            it[passwordHash] = BCrypt.hashpw("admin123", BCrypt.gensalt())
            it[role] = "ADMIN"
            it[createdAt] = now
        }
        Users.insert {
            it[username] = "librarian"
            it[passwordHash] = BCrypt.hashpw("lib123", BCrypt.gensalt())
            it[role] = "LIBRARIAN"
            it[createdAt] = now
        }
        Users.insert {
            it[username] = "member"
            it[passwordHash] = BCrypt.hashpw("member123", BCrypt.gensalt())
            it[role] = "MEMBER"
            it[createdAt] = now
        }
    }

    private fun seedInitialCatalog() {
        if (Books.selectAll().count() > 0) return
        val now = LocalDateTime.now()
        Books.insert {
            it[title] = "The Pragmatic Programmer"
            it[author] = "Andrew Hunt & David Thomas"
            it[isbn] = "978-0135957059"
            it[publishedYear] = 2019
            it[genre] = "Software Engineering"
            it[totalCopies] = 3
            it[availableCopies] = 3
            it[createdAt] = now
        }
        Books.insert {
            it[title] = "Kotlin in Action"
            it[author] = "Dmitry Jemerov & Svetlana Isakova"
            it[isbn] = "978-1617293290"
            it[publishedYear] = 2017
            it[genre] = "Programming"
            it[totalCopies] = 2
            it[availableCopies] = 2
            it[createdAt] = now
        }
        Members.insert {
            it[fullName] = "Chigozie Odoemena"
            it[email] = "member@library.example"
            it[membershipNumber] = "LIB-1001"
            it[active] = true
            it[joinedAt] = now
        }
    }

    fun isHealthy(): Boolean = try {
        transaction {
            exec("SELECT 1") != null
        }
    } catch (_: Exception) {
        false
    }
}
