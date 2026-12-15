package com.example.library.unit

import com.example.library.cache.BookCache
import com.example.library.models.*
import com.example.library.repositories.BookRepository
import com.example.library.repositories.LoanRepository
import com.example.library.repositories.MemberRepository
import com.example.library.services.LoanService
import io.mockk.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import kotlin.test.*

class LoanServiceUnitTest {

    private lateinit var loanRepository: LoanRepository
    private lateinit var bookRepository: BookRepository
    private lateinit var memberRepository: MemberRepository
    private lateinit var bookCache: BookCache
    private lateinit var loanService: LoanService

    @BeforeEach
    fun setUp() {
        loanRepository = mockk()
        bookRepository = mockk()
        memberRepository = mockk()
        bookCache = BookCache()
        loanService = LoanService(loanRepository, bookRepository, memberRepository, bookCache)
    }

    private fun activeMember() = Member(1, "Grace Hopper", "grace@library.org", "MEM-1", active = true)
    private fun availableBook(copies: Int = 2) = Book(1, "Kotlin in Action", "Jemerov", "978-1617293290", 2017, "Programming", copies, copies)

    @Test
    fun `borrowBook creates loan and invalidates book cache`() {
        bookCache.putAllBooks(listOf(availableBook()))
        val req = CreateLoanRequest(bookId = 1, memberId = 1, loanDays = 14)
        val expectedLoan = Loan(10, 1, 1, LocalDateTime.now(), LocalDateTime.now().plusDays(14), null, "ACTIVE")

        every { memberRepository.findById(1) } returns activeMember()
        every { bookRepository.findById(1) } returns availableBook(2)
        every { loanRepository.createLoanAtomically(req) } returns expectedLoan

        val result = loanService.borrowBook(req)

        assertIs<ServiceResult.Success<Loan>>(result)
        assertEquals("ACTIVE", result.data.status)
        assertNull(bookCache.getAllBooks())
    }

    @Test
    fun `borrowBook rejects inactive member`() {
        val req = CreateLoanRequest(bookId = 1, memberId = 1)
        every { memberRepository.findById(1) } returns activeMember().copy(active = false)

        val result = loanService.borrowBook(req)

        assertIs<ServiceResult.ValidationFailure>(result)
        assertEquals("memberId", result.errors[0].field)
        verify(exactly = 0) { loanRepository.createLoanAtomically(any()) }
    }

    @Test
    fun `borrowBook rejects when no copies available`() {
        val req = CreateLoanRequest(bookId = 1, memberId = 1)
        every { memberRepository.findById(1) } returns activeMember()
        every { bookRepository.findById(1) } returns availableBook(copies = 0)

        val result = loanService.borrowBook(req)

        assertIs<ServiceResult.ValidationFailure>(result)
        assertEquals("bookId", result.errors[0].field)
    }

    @Test
    fun `borrowBook validates loanDays bounds`() {
        val req = CreateLoanRequest(bookId = 1, memberId = 1, loanDays = 120)

        val result = loanService.borrowBook(req)

        assertIs<ServiceResult.ValidationFailure>(result)
        assertEquals("loanDays", result.errors[0].field)
    }

    @Test
    fun `returnBook marks loan returned and rejects double return`() {
        val activeLoan = Loan(10, 1, 1, LocalDateTime.now(), LocalDateTime.now().plusDays(14), null, "ACTIVE")
        val returnedLoan = activeLoan.copy(status = "RETURNED", returnedAt = LocalDateTime.now())

        every { loanRepository.findById(10) } returns activeLoan
        every { loanRepository.returnLoanAtomically(10) } returns returnedLoan

        val result = loanService.returnBook(10)
        assertIs<ServiceResult.Success<Loan>>(result)
        assertEquals("RETURNED", result.data.status)

        // Second attempt sees already returned loan
        every { loanRepository.findById(10) } returns returnedLoan
        assertIs<ServiceResult.ValidationFailure>(loanService.returnBook(10))
    }
}
