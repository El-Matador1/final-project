package com.example.library.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object LocalDateTimeSerializer : KSerializer<LocalDateTime> {
    private val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalDateTime) {
        encoder.encodeString(value.format(formatter))
    }

    override fun deserialize(decoder: Decoder): LocalDateTime {
        return LocalDateTime.parse(decoder.decodeString(), formatter)
    }
}

@Serializable
data class ValidationError(val field: String, val message: String)

sealed class ServiceResult<out T> {
    data class Success<T>(val data: T) : ServiceResult<T>()
    data class ValidationFailure(val errors: List<ValidationError>) : ServiceResult<Nothing>()
    data class NotFound(val message: String) : ServiceResult<Nothing>()
    data class Conflict(val message: String) : ServiceResult<Nothing>()
    data class Unauthorized(val message: String) : ServiceResult<Nothing>()
}

// --- Users & Auth ---
@Serializable
data class User(
    val id: Int,
    val username: String,
    val role: String,
    @Serializable(with = LocalDateTimeSerializer::class)
    val createdAt: LocalDateTime = LocalDateTime.now()
)

data class UserRecord(
    val id: Int,
    val username: String,
    val passwordHash: String,
    val role: String,
    val createdAt: LocalDateTime = LocalDateTime.now()
) {
    fun toPublicUser(): User = User(id, username, role, createdAt)
}

@Serializable
data class RegisterRequest(val username: String, val password: String)

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class AuthResponse(val token: String, val user: User)

// --- Books ---
@Serializable
data class Book(
    val id: Int,
    val title: String,
    val author: String,
    val isbn: String,
    val publishedYear: Int,
    val genre: String,
    val totalCopies: Int,
    val availableCopies: Int,
    @Serializable(with = LocalDateTimeSerializer::class)
    val createdAt: LocalDateTime = LocalDateTime.now()
)

@Serializable
data class CreateBookRequest(
    val title: String,
    val author: String,
    val isbn: String,
    val publishedYear: Int,
    val genre: String,
    val totalCopies: Int = 1
)

@Serializable
data class UpdateBookRequest(
    val title: String,
    val author: String,
    val isbn: String,
    val publishedYear: Int,
    val genre: String,
    val totalCopies: Int
)

// --- Members ---
@Serializable
data class Member(
    val id: Int,
    val fullName: String,
    val email: String,
    val membershipNumber: String,
    val active: Boolean = true,
    @Serializable(with = LocalDateTimeSerializer::class)
    val joinedAt: LocalDateTime = LocalDateTime.now()
)

@Serializable
data class CreateMemberRequest(
    val fullName: String,
    val email: String,
    val membershipNumber: String
)

// --- Loans ---
@Serializable
data class Loan(
    val id: Int,
    val bookId: Int,
    val memberId: Int,
    @Serializable(with = LocalDateTimeSerializer::class)
    val borrowedAt: LocalDateTime,
    @Serializable(with = LocalDateTimeSerializer::class)
    val dueAt: LocalDateTime,
    @Serializable(with = LocalDateTimeSerializer::class)
    val returnedAt: LocalDateTime? = null,
    val status: String
)

@Serializable
data class CreateLoanRequest(
    val bookId: Int,
    val memberId: Int,
    val loanDays: Int = 14
)

// --- Operational Responses ---
@Serializable
data class ErrorResponse(val error: String, val timestamp: Long = System.currentTimeMillis())

@Serializable
data class ValidationErrorResponse(
    val errors: List<ValidationError>,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class HealthResponse(
    val service: String,
    val status: String,
    val database: String,
    val cachedBooks: Long,
    val timestamp: Long
)

@Serializable
data class CacheStatsResponse(
    val hitCount: Long,
    val missCount: Long,
    val hitRate: Double,
    val cachedByIdSize: Long,
    val listCacheSize: Long
)
