package com.example.library.routes

import com.example.library.models.*
import com.example.library.services.BookService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

private const val ROLE_ADMIN = "ADMIN"
private const val ROLE_LIBRARIAN = "LIBRARIAN"

fun Route.bookRoutes(bookService: BookService) {
    route("/api/books") {
        authenticate("auth-jwt") {
            get {
                val genre = call.request.queryParameters["genre"]
                val author = call.request.queryParameters["author"]
                val availableOnly = call.request.queryParameters["available"]?.toBoolean() ?: false
                when (val result = bookService.getAllBooks(genre, author, availableOnly)) {
                    is ServiceResult.Success -> call.respond(result.data)
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to list books"))
                }
            }

            get("/{id}") {
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid book ID")
                when (val result = bookService.getBook(id)) {
                    is ServiceResult.Success -> call.respond(result.data)
                    is ServiceResult.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to retrieve book"))
                }
            }

            post {
                val role = call.principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
                if (role != ROLE_ADMIN && role != ROLE_LIBRARIAN) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("Librarian or Admin role required"))
                    return@post
                }
                val request = call.receive<CreateBookRequest>()
                when (val result = bookService.createBook(request)) {
                    is ServiceResult.Success -> call.respond(HttpStatusCode.Created, result.data)
                    is ServiceResult.ValidationFailure -> call.respond(
                        HttpStatusCode.BadRequest,
                        ValidationErrorResponse(result.errors)
                    )
                    is ServiceResult.Conflict -> call.respond(HttpStatusCode.Conflict, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to create book"))
                }
            }

            put("/{id}") {
                val role = call.principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
                if (role != ROLE_ADMIN && role != ROLE_LIBRARIAN) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("Librarian or Admin role required"))
                    return@put
                }
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid book ID")
                val request = call.receive<UpdateBookRequest>()
                when (val result = bookService.updateBook(id, request)) {
                    is ServiceResult.Success -> call.respond(result.data)
                    is ServiceResult.ValidationFailure -> call.respond(
                        HttpStatusCode.BadRequest,
                        ValidationErrorResponse(result.errors)
                    )
                    is ServiceResult.Conflict -> call.respond(HttpStatusCode.Conflict, ErrorResponse(result.message))
                    is ServiceResult.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to update book"))
                }
            }

            delete("/{id}") {
                val role = call.principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
                if (role != ROLE_ADMIN) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("Admin access required to delete books"))
                    return@delete
                }
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid book ID")
                when (val result = bookService.deleteBook(id)) {
                    is ServiceResult.Success -> call.respond(HttpStatusCode.NoContent)
                    is ServiceResult.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to delete book"))
                }
            }
        }
    }
}
