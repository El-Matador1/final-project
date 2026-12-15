package com.example.library.routes

import com.example.library.models.*
import com.example.library.services.AuthService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.authRoutes(authService: AuthService) {
    route("/api/auth") {
        post("/register") {
            val request = call.receive<RegisterRequest>()
            when (val result = authService.register(request)) {
                is ServiceResult.Success -> call.respond(HttpStatusCode.Created, result.data)
                is ServiceResult.ValidationFailure -> call.respond(
                    HttpStatusCode.BadRequest,
                    ValidationErrorResponse(result.errors)
                )
                is ServiceResult.Conflict -> call.respond(HttpStatusCode.Conflict, ErrorResponse(result.message))
                else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Registration failed"))
            }
        }

        post("/login") {
            val request = call.receive<LoginRequest>()
            when (val result = authService.login(request)) {
                is ServiceResult.Success -> call.respond(result.data)
                is ServiceResult.Unauthorized -> call.respond(HttpStatusCode.Unauthorized, ErrorResponse(result.message))
                else -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Login failed"))
            }
        }

        authenticate("auth-jwt") {
            get("/me") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.payload?.getClaim("userId")?.asInt() ?: 0
                val username = principal?.payload?.getClaim("username")?.asString() ?: ""
                val role = principal?.payload?.getClaim("role")?.asString() ?: ""
                call.respond(User(userId, username, role))
            }
        }
    }
}
