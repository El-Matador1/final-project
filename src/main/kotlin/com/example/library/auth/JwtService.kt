package com.example.library.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.example.library.models.User
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.*
import java.util.Date

object JwtService {
    val secret: String = System.getenv("JWT_SECRET") ?: "library-service-jwt-secret-change-in-prod"
    const val issuer = "library-management-service"
    const val audience = "library-api-users"
    const val realm = "Library Management API"
    const val expirationMs = 3_600_000L

    fun generateToken(user: User): String = JWT.create()
        .withIssuer(issuer)
        .withAudience(audience)
        .withClaim("userId", user.id)
        .withClaim("username", user.username)
        .withClaim("role", user.role)
        .withExpiresAt(Date(System.currentTimeMillis() + expirationMs))
        .sign(Algorithm.HMAC256(secret))
}

fun Application.configureJwt() {
    install(Authentication) {
        jwt("auth-jwt") {
            realm = JwtService.realm
            verifier(
                JWT.require(Algorithm.HMAC256(JwtService.secret))
                    .withIssuer(JwtService.issuer)
                    .withAudience(JwtService.audience)
                    .build()
            )
            validate { credential ->
                val username = credential.payload.getClaim("username").asString()
                val role = credential.payload.getClaim("role").asString()
                if (username.isNullOrBlank() || role.isNullOrBlank()) null else JWTPrincipal(credential.payload)
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Unauthorized,
                    mapOf("error" to "Authentication token is missing, invalid, or expired")
                )
            }
        }
    }
}
