package com.example.library.integration

import com.example.library.database.DatabaseFactory
import com.example.library.module
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import kotlin.test.*

class LibraryApiIntegrationTest {

    companion object {
        private var dbInitialized = false

        @JvmStatic
        @BeforeAll
        fun initTestDb() {
            if (!dbInitialized) {
                DatabaseFactory.init(
                    jdbcUrl = "jdbc:h2:mem:final_project_library;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                    user = "sa",
                    password = "",
                    driverClassName = "org.h2.Driver",
                    seedDefaultData = true
                )
                dbInitialized = true
            }
        }

        private fun ApplicationTestBuilder.setupApp() {
            application { module(initDatabase = false) }
        }

        private suspend fun ApplicationTestBuilder.loginAs(username: String, password: String): String {
            val response = client.post("/api/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"username":"$username","password":"$password"}""")
            }
            assertEquals(HttpStatusCode.OK, response.status, "Login failed for $username: ${response.bodyAsText()}")
            return Json.parseToJsonElement(response.bodyAsText())
                .jsonObject["token"]!!.jsonPrimitive.content
        }
    }

    @Test
    fun `1 - health check and prometheus metrics endpoints return 200 UP`() = testApplication {
        setupApp()

        val health = client.get("/health")
        assertEquals(HttpStatusCode.OK, health.status)
        val body = health.bodyAsText()
        assertTrue(body.contains(""""status":"UP""""))
        assertTrue(body.contains(""""database":"UP""""))

        val prometheus = client.get("/metrics")
        assertEquals(HttpStatusCode.OK, prometheus.status)
        assertTrue(prometheus.bodyAsText().contains("ktor_http_server_requests"))
    }

    @Test
    fun `2 - unauthenticated and invalid token requests are rejected with 401`() = testApplication {
        setupApp()

        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/books").status)
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.get("/api/books") { bearerAuth("not.a.real.jwt") }.status
        )
    }

    @Test
    fun `3 - register new user, login, and fetch current profile via auth me`() = testApplication {
        setupApp()

        val reg = client.post("/api/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"student_reader","password":"reading123"}""")
        }
        assertEquals(HttpStatusCode.Created, reg.status)
        val token = Json.parseToJsonElement(reg.bodyAsText())
            .jsonObject["token"]!!.jsonPrimitive.content

        val me = client.get("/api/auth/me") { bearerAuth(token) }
        assertEquals(HttpStatusCode.OK, me.status)
        assertTrue(me.bodyAsText().contains("student_reader"))
        assertTrue(me.bodyAsText().contains("MEMBER"))
    }

    @Test
    fun `4 - role-based authorization enforces MEMBER, LIBRARIAN, and ADMIN permissions`() = testApplication {
        setupApp()
        val memberToken = loginAs("member", "member123")
        val librarianToken = loginAs("librarian", "lib123")
        val adminToken = loginAs("admin", "admin123")

        // MEMBER cannot create books -> 403
        val memberCreate = client.post("/api/books") {
            bearerAuth(memberToken)
            contentType(ContentType.Application.Json)
            setBody("""{"title":"Unauthorized Book","author":"Anon","isbn":"978-0000000001","publishedYear":2024,"genre":"Tech","totalCopies":1}""")
        }
        assertEquals(HttpStatusCode.Forbidden, memberCreate.status)

        // LIBRARIAN can create books -> 201
        val libCreate = client.post("/api/books") {
            bearerAuth(librarianToken)
            contentType(ContentType.Application.Json)
            setBody("""{"title":"Designing Data-Intensive Applications","author":"Martin Kleppmann","isbn":"978-1449373320","publishedYear":2017,"genre":"Distributed Systems","totalCopies":2}""")
        }
        assertEquals(HttpStatusCode.Created, libCreate.status)
        val createdId = Json.parseToJsonElement(libCreate.bodyAsText()).jsonObject["id"]!!.jsonPrimitive.content

        // LIBRARIAN cannot delete books -> 403
        assertEquals(
            HttpStatusCode.Forbidden,
            client.delete("/api/books/$createdId") { bearerAuth(librarianToken) }.status
        )

        // ADMIN can delete books -> 204
        assertEquals(
            HttpStatusCode.NoContent,
            client.delete("/api/books/$createdId") { bearerAuth(adminToken) }.status
        )
    }

    @Test
    fun `5 - book validation and duplicate ISBN checks return 400 and 409`() = testApplication {
        setupApp()
        val adminToken = loginAs("admin", "admin123")

        val invalid = client.post("/api/books") {
            bearerAuth(adminToken)
            contentType(ContentType.Application.Json)
            setBody("""{"title":"","author":"","isbn":"","publishedYear":1000,"genre":"","totalCopies":0}""")
        }
        assertEquals(HttpStatusCode.BadRequest, invalid.status)
        assertTrue(invalid.bodyAsText().contains("publishedYear"))

        val duplicate = client.post("/api/books") {
            bearerAuth(adminToken)
            contentType(ContentType.Application.Json)
            setBody("""{"title":"Dup","author":"Author","isbn":"978-0135957059","publishedYear":2020,"genre":"Tech","totalCopies":1}""")
        }
        assertEquals(HttpStatusCode.Conflict, duplicate.status)
    }

    @Test
    fun `6 - book caching records hits on GET books and resets on write`() = testApplication {
        setupApp()
        val memberToken = loginAs("member", "member123")
        val adminToken = loginAs("admin", "admin123")

        // First call misses cache, second call hits cache
        assertEquals(HttpStatusCode.OK, client.get("/api/books/1") { bearerAuth(memberToken) }.status)
        assertEquals(HttpStatusCode.OK, client.get("/api/books/1") { bearerAuth(memberToken) }.status)

        val stats = client.get("/metrics/cache")
        assertEquals(HttpStatusCode.OK, stats.status)
        assertTrue(stats.bodyAsText().contains(""""hitCount":1"""), "Expected hitCount >= 1, got: ${stats.bodyAsText()}")

        // Updating the book invalidates cache
        val update = client.put("/api/books/1") {
            bearerAuth(adminToken)
            contentType(ContentType.Application.Json)
            setBody("""{"title":"The Pragmatic Programmer (20th Anniversary)","author":"Hunt & Thomas","isbn":"978-0135957059","publishedYear":2019,"genre":"Software Engineering","totalCopies":3}""")
        }
        assertEquals(HttpStatusCode.OK, update.status)

        val afterUpdate = client.get("/api/books/1") { bearerAuth(memberToken) }
        assertTrue(afterUpdate.bodyAsText().contains("20th Anniversary"))
    }

    @Test
    fun `7 - member creation, lookup, and duplicate prevention work`() = testApplication {
        setupApp()
        val librarianToken = loginAs("librarian", "lib123")

        val created = client.post("/api/members") {
            bearerAuth(librarianToken)
            contentType(ContentType.Application.Json)
            setBody("""{"fullName":"Alan Turing","email":"alan@library.org","membershipNumber":"LIB-2002"}""")
        }
        assertEquals(HttpStatusCode.Created, created.status)

        val dup = client.post("/api/members") {
            bearerAuth(librarianToken)
            contentType(ContentType.Application.Json)
            setBody("""{"fullName":"Alan Clone","email":"alan@library.org","membershipNumber":"LIB-2003"}""")
        }
        assertEquals(HttpStatusCode.Conflict, dup.status)

        val badEmail = client.post("/api/members") {
            bearerAuth(librarianToken)
            contentType(ContentType.Application.Json)
            setBody("""{"fullName":"Bad Email","email":"invalid","membershipNumber":"LIB-2004"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, badEmail.status)
    }

    @Test
    fun `8 - full loan borrow and return lifecycle updates book availability atomically`() = testApplication {
        setupApp()
        val librarianToken = loginAs("librarian", "lib123")
        val memberToken = loginAs("member", "member123")

        // Create single-copy book
        val bookRes = client.post("/api/books") {
            bearerAuth(librarianToken)
            contentType(ContentType.Application.Json)
            setBody("""{"title":"Single Copy Book","author":"Author X","isbn":"978-1111111111","publishedYear":2023,"genre":"Testing","totalCopies":1}""")
        }
        assertEquals(HttpStatusCode.Created, bookRes.status)
        val bookId = Json.parseToJsonElement(bookRes.bodyAsText()).jsonObject["id"]!!.jsonPrimitive.content

        // Borrow the only copy
        val borrowRes = client.post("/api/loans") {
            bearerAuth(librarianToken)
            contentType(ContentType.Application.Json)
            setBody("""{"bookId":$bookId,"memberId":1,"loanDays":14}""")
        }
        assertEquals(HttpStatusCode.Created, borrowRes.status)
        val loanId = Json.parseToJsonElement(borrowRes.bodyAsText()).jsonObject["id"]!!.jsonPrimitive.content

        // Book availableCopies should now be 0
        val bookAfterBorrow = client.get("/api/books/$bookId") { bearerAuth(memberToken) }
        assertTrue(bookAfterBorrow.bodyAsText().contains(""""availableCopies":0"""))

        // Second borrow must fail with 400 (no copies left)
        val secondBorrow = client.post("/api/loans") {
            bearerAuth(librarianToken)
            contentType(ContentType.Application.Json)
            setBody("""{"bookId":$bookId,"memberId":1,"loanDays":7}""")
        }
        assertEquals(HttpStatusCode.BadRequest, secondBorrow.status)

        // Return the book
        val returnRes = client.patch("/api/loans/$loanId/return") { bearerAuth(librarianToken) }
        assertEquals(HttpStatusCode.OK, returnRes.status)
        assertTrue(returnRes.bodyAsText().contains(""""status":"RETURNED""""))

        // Book availableCopies restored to 1
        val bookAfterReturn = client.get("/api/books/$bookId") { bearerAuth(memberToken) }
        assertTrue(bookAfterReturn.bodyAsText().contains(""""availableCopies":1"""))

        // Double-return returns 400
        val doubleReturn = client.patch("/api/loans/$loanId/return") { bearerAuth(librarianToken) }
        assertEquals(HttpStatusCode.BadRequest, doubleReturn.status)
    }

    @Test
    fun `9 - global StatusPages error handler returns structured JSON for 404 and 400`() = testApplication {
        setupApp()
        val memberToken = loginAs("member", "member123")

        val notFound = client.get("/api/does-not-exist")
        assertEquals(HttpStatusCode.NotFound, notFound.status)
        assertTrue(notFound.bodyAsText().contains("Resource not found"))

        val badId = client.get("/api/books/not-a-number") { bearerAuth(memberToken) }
        assertEquals(HttpStatusCode.BadRequest, badId.status)
        assertTrue(badId.bodyAsText().contains("Invalid book ID"))
    }
}
