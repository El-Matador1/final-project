package com.example.library.unit

import com.example.library.models.*
import com.example.library.repositories.UserRepository
import com.example.library.services.AuthService
import io.mockk.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mindrot.jbcrypt.BCrypt
import kotlin.test.*

class AuthServiceUnitTest {

    private lateinit var userRepository: UserRepository
    private lateinit var authService: AuthService

    @BeforeEach
    fun setUp() {
        userRepository = mockk()
        authService = AuthService(userRepository)
    }

    @Test
    fun `register hashes password and returns JWT token`() {
        val req = RegisterRequest("newuser", "secret123")
        every { userRepository.findByUsername("newuser") } returns null
        every { userRepository.create("newuser", any(), "MEMBER") } answers {
            UserRecord(10, "newuser", secondArg(), "MEMBER")
        }

        val result = authService.register(req)

        assertIs<ServiceResult.Success<AuthResponse>>(result)
        assertEquals("newuser", result.data.user.username)
        assertTrue(result.data.token.isNotBlank())
    }

    @Test
    fun `register rejects short password and duplicate username`() {
        val shortPw = authService.register(RegisterRequest("validuser", "123"))
        assertIs<ServiceResult.ValidationFailure>(shortPw)

        every { userRepository.findByUsername("admin") } returns UserRecord(1, "admin", "hash", "ADMIN")
        val duplicate = authService.register(RegisterRequest("admin", "password123"))
        assertIs<ServiceResult.Conflict>(duplicate)
    }

    @Test
    fun `login validates bcrypt password and rejects wrong credentials`() {
        val hash = BCrypt.hashpw("correct123", BCrypt.gensalt())
        every { userRepository.findByUsername("alice") } returns UserRecord(2, "alice", hash, "MEMBER")

        assertIs<ServiceResult.Unauthorized>(authService.login(LoginRequest("alice", "wrong")))
        val ok = authService.login(LoginRequest("alice", "correct123"))
        assertIs<ServiceResult.Success<AuthResponse>>(ok)
        assertTrue(ok.data.token.isNotBlank())
    }
}
