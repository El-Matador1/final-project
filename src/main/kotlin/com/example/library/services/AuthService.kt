package com.example.library.services

import com.example.library.auth.JwtService
import com.example.library.models.*
import com.example.library.repositories.UserRepository
import org.mindrot.jbcrypt.BCrypt

class AuthService(private val userRepository: UserRepository) {

    fun register(request: RegisterRequest): ServiceResult<AuthResponse> {
        val errors = mutableListOf<ValidationError>()
        val trimmed = request.username.trim()
        if (trimmed.length < 3) {
            errors.add(ValidationError("username", "Username must be at least 3 characters"))
        }
        if (trimmed.length > 50) {
            errors.add(ValidationError("username", "Username cannot exceed 50 characters"))
        }
        if (request.password.length < 6) {
            errors.add(ValidationError("password", "Password must be at least 6 characters"))
        }
        if (errors.isNotEmpty()) {
            return ServiceResult.ValidationFailure(errors)
        }

        if (userRepository.findByUsername(trimmed) != null) {
            return ServiceResult.Conflict("Username '${trimmed}' is already registered")
        }

        val hash = BCrypt.hashpw(request.password, BCrypt.gensalt())
        val created = userRepository.create(trimmed, hash, "MEMBER")
        val publicUser = created.toPublicUser()
        val token = JwtService.generateToken(publicUser)
        return ServiceResult.Success(AuthResponse(token, publicUser))
    }

    fun login(request: LoginRequest): ServiceResult<AuthResponse> {
        val record = userRepository.findByUsername(request.username)
            ?: return ServiceResult.Unauthorized("Invalid username or password")

        if (!BCrypt.checkpw(request.password, record.passwordHash)) {
            return ServiceResult.Unauthorized("Invalid username or password")
        }

        val publicUser = record.toPublicUser()
        val token = JwtService.generateToken(publicUser)
        return ServiceResult.Success(AuthResponse(token, publicUser))
    }
}
