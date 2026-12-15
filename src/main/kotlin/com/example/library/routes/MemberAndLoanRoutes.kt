package com.example.library.routes

import com.example.library.models.*
import com.example.library.services.LoanService
import com.example.library.services.MemberService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

private const val ROLE_ADMIN = "ADMIN"
private const val ROLE_LIBRARIAN = "LIBRARIAN"

fun Route.memberRoutes(memberService: MemberService) {
    route("/api/members") {
        authenticate("auth-jwt") {
            get {
                when (val result = memberService.getAllMembers()) {
                    is ServiceResult.Success -> call.respond(result.data)
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to list members"))
                }
            }

            get("/{id}") {
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid member ID")
                when (val result = memberService.getMember(id)) {
                    is ServiceResult.Success -> call.respond(result.data)
                    is ServiceResult.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to fetch member"))
                }
            }

            post {
                val role = call.principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
                if (role != ROLE_ADMIN && role != ROLE_LIBRARIAN) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("Librarian or Admin role required"))
                    return@post
                }
                val request = call.receive<CreateMemberRequest>()
                when (val result = memberService.createMember(request)) {
                    is ServiceResult.Success -> call.respond(HttpStatusCode.Created, result.data)
                    is ServiceResult.ValidationFailure -> call.respond(
                        HttpStatusCode.BadRequest,
                        ValidationErrorResponse(result.errors)
                    )
                    is ServiceResult.Conflict -> call.respond(HttpStatusCode.Conflict, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to create member"))
                }
            }

            delete("/{id}") {
                val role = call.principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
                if (role != ROLE_ADMIN) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("Admin access required"))
                    return@delete
                }
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid member ID")
                when (val result = memberService.deleteMember(id)) {
                    is ServiceResult.Success -> call.respond(HttpStatusCode.NoContent)
                    is ServiceResult.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to delete member"))
                }
            }
        }
    }
}

fun Route.loanRoutes(loanService: LoanService) {
    route("/api/loans") {
        authenticate("auth-jwt") {
            get {
                val memberId = call.request.queryParameters["memberId"]?.toIntOrNull()
                val activeOnly = call.request.queryParameters["active"]?.toBoolean() ?: false
                when (val result = loanService.getAllLoans(memberId, activeOnly)) {
                    is ServiceResult.Success -> call.respond(result.data)
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to list loans"))
                }
            }

            get("/overdue") {
                when (val result = loanService.getOverdueLoans()) {
                    is ServiceResult.Success -> call.respond(result.data)
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to fetch overdue loans"))
                }
            }

            get("/{id}") {
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid loan ID")
                when (val result = loanService.getLoan(id)) {
                    is ServiceResult.Success -> call.respond(result.data)
                    is ServiceResult.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to fetch loan"))
                }
            }

            post {
                val role = call.principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
                if (role != ROLE_ADMIN && role != ROLE_LIBRARIAN) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("Librarian or Admin role required"))
                    return@post
                }
                val request = call.receive<CreateLoanRequest>()
                when (val result = loanService.borrowBook(request)) {
                    is ServiceResult.Success -> call.respond(HttpStatusCode.Created, result.data)
                    is ServiceResult.ValidationFailure -> call.respond(
                        HttpStatusCode.BadRequest,
                        ValidationErrorResponse(result.errors)
                    )
                    is ServiceResult.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to create loan"))
                }
            }

            patch("/{id}/return") {
                val role = call.principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
                if (role != ROLE_ADMIN && role != ROLE_LIBRARIAN) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("Librarian or Admin role required"))
                    return@patch
                }
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid loan ID")
                when (val result = loanService.returnBook(id)) {
                    is ServiceResult.Success -> call.respond(result.data)
                    is ServiceResult.ValidationFailure -> call.respond(
                        HttpStatusCode.BadRequest,
                        ValidationErrorResponse(result.errors)
                    )
                    is ServiceResult.NotFound -> call.respond(HttpStatusCode.NotFound, ErrorResponse(result.message))
                    else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Failed to return loan"))
                }
            }
        }
    }
}
